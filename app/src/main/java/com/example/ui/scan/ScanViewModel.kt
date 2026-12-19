package com.example.ui.scan

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.billing.SubscriptionAccessSnapshot
import com.example.billing.SubscriptionCoordinator
import com.example.core.ImageCompressor
import com.example.core.WellbeingGuardrail
import com.example.data.ai.FoodAnalyzer
import com.example.data.ai.FoodScanResult
import com.example.data.ai.ScanFailureType
import com.example.data.repository.PendingScanStore
import com.example.data.repository.ZevrikRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.DietType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface ScanUiState {
    data object Ready : ScanUiState
    data class Scanning(val previewBitmap: Bitmap? = null) : ScanUiState
    data class Error(
        val type: ScanFailureType,
        val previewBitmap: Bitmap? = null,
        val canRetrySamePhoto: Boolean = false
    ) : ScanUiState
}

@HiltViewModel
class ScanViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val foodAnalyzer: FoodAnalyzer,
    private val repository: ZevrikRepository,
    private val pendingScanStore: PendingScanStore,
    private val subscriptionCoordinator: SubscriptionCoordinator,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow<ScanUiState>(ScanUiState.Ready)
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    val dailyCalorieGoal: StateFlow<Int> = repository.userProfileFlow
        .map { it?.dailyCalorieGoal ?: 2000 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 2000)

    val accessSnapshot: StateFlow<SubscriptionAccessSnapshot> = subscriptionCoordinator.accessFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionAccessSnapshot())

    private var lastCapturedUri: Uri? = null
    private var lastTempFile: File? = null

    fun processImageUri(
        uri: Uri,
        onLimitReached: () -> Unit,
        onSuccessNavigateToResult: () -> Unit
    ) {
        viewModelScope.launch {
            val access = subscriptionCoordinator.accessFlow.first()
            if (!access.canStartScan) {
                onLimitReached()
                return@launch
            }
            lastCapturedUri = uri
            val source = if (uri.scheme == "file") "camera" else "gallery"
            analyticsTracker.trackScanStarted(source = source, isFreeTier = !access.isPremium)
            runAnalysisForUri(uri, access.isPremium, onSuccessNavigateToResult)
        }
    }

    fun retryLastScan(onLimitReached: () -> Unit, onSuccessNavigateToResult: () -> Unit) {
        val uri = lastCapturedUri
        if (uri != null) {
            processImageUri(uri, onLimitReached, onSuccessNavigateToResult)
        } else {
            resetToReady()
        }
    }

    fun resetToReady() {
        ImageCompressor.deleteTempFile(lastTempFile)
        lastTempFile = null
        _uiState.value = ScanUiState.Ready
    }

    private suspend fun runAnalysisForUri(
        uri: Uri,
        isPremium: Boolean,
        onSuccessNavigateToResult: () -> Unit
    ) {
        _uiState.value = ScanUiState.Scanning()
        var tempFile: File? = null
        var previewBitmap: Bitmap? = null
        try {
            val compressed = ImageCompressor.compressUri(context, uri)
            tempFile = compressed.tempFile
            previewBitmap = compressed.bitmap
            lastTempFile = tempFile

            _uiState.value = ScanUiState.Scanning(previewBitmap = previewBitmap)

            val profile = repository.getUserProfileOnce()
            val diet = profile?.dietType ?: DietType.VEG
            val dailyGoal = profile?.dailyCalorieGoal ?: 2000
            val intensity = repository.roastIntensityFlow.first()
            val allMeals = repository.savedMealsFlow.first()
            val wellbeing = WellbeingGuardrail.evaluate(allMeals, dailyGoal)

            when (
                val result = foodAnalyzer.analyzeMeal(
                    bitmap = compressed.bitmap,
                    roastIntensity = intensity,
                    dietType = diet,
                    softenRoast = wellbeing.softenRoasts
                )
            ) {
                is FoodScanResult.Success -> {
                    val isHinglish = repository.languageFlow.first() == AppLanguage.HINGLISH
                    val safeAnalysis = result.analysis.copy(
                        roast = WellbeingGuardrail.softenRoastIfNeeded(
                            roast = result.analysis.roast,
                            soften = wellbeing.softenRoasts || result.analysis.foodScore < 30,
                            isHinglish = isHinglish
                        )
                    )
                    pendingScanStore.setScan(
                        analysis = safeAnalysis,
                        tempPhotoFile = tempFile
                    )
                    repository.recordCompletedScanQuota()
                    repository.recordSuccessfulScanForReferral()
                    analyticsTracker.trackScanCompleted(
                        score = safeAnalysis.foodScore,
                        roastIntensity = intensity.promptValue,
                        isFreeTier = !isPremium,
                        dishesCount = safeAnalysis.dishes.size,
                        confidence = safeAnalysis.confidence
                    )
                    lastTempFile = null
                    _uiState.value = ScanUiState.Ready
                    onSuccessNavigateToResult()
                }
                is FoodScanResult.Failure -> {
                    analyticsTracker.trackScanFailed(result.type.name)
                    _uiState.value = ScanUiState.Error(
                        type = result.type,
                        previewBitmap = previewBitmap,
                        canRetrySamePhoto = result.type != ScanFailureType.NOT_FOOD
                    )
                }
            }
        } catch (_: Exception) {
            ImageCompressor.deleteTempFile(tempFile)
            analyticsTracker.trackScanFailed(ScanFailureType.AI_ERROR.name)
            _uiState.value = ScanUiState.Error(
                type = ScanFailureType.AI_ERROR,
                previewBitmap = previewBitmap,
                canRetrySamePhoto = false
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        ImageCompressor.deleteTempFile(lastTempFile)
    }
}
