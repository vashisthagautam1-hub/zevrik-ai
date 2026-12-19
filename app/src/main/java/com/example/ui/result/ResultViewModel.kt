package com.example.ui.result

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.billing.SubscriptionAccessSnapshot
import com.example.billing.SubscriptionCoordinator
import com.example.core.FoodScoreCalculator
import com.example.core.ReferralPolicy
import com.example.core.RoastShareHelper
import com.example.core.ShareOutcome
import com.example.core.ShareTarget
import com.example.data.repository.ActiveScanPayload
import com.example.data.repository.PendingScanStore
import com.example.data.repository.ZevrikRepository
import com.example.domain.model.RoastIntensity
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ResultViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pendingScanStore: PendingScanStore,
    private val repository: ZevrikRepository,
    subscriptionCoordinator: SubscriptionCoordinator,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    val activeScan: StateFlow<ActiveScanPayload?> = pendingScanStore.activeScan

    val roastIntensity: StateFlow<RoastIntensity> = repository.roastIntensityFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoastIntensity.MILD)

    val inviteLink: StateFlow<String> = repository.referralStateFlow
        .map { it.myInviteLink }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ReferralPolicy.buildInviteLink("ZEV-PLAY")
        )

    val accessSnapshot: StateFlow<SubscriptionAccessSnapshot> = subscriptionCoordinator.accessFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionAccessSnapshot())

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _shareFeedback = MutableSharedFlow<ShareOutcome>()
    val shareFeedback: SharedFlow<ShareOutcome> = _shareFeedback.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureInviteCode()
        }
    }

    fun markFirstScanPaywallShown() {
        viewModelScope.launch {
            repository.markFirstScanPaywallShown()
        }
    }

    fun updateDish(
        index: Int,
        newName: String,
        newPortion: String,
        portionMultiplier: Double
    ) {
        val current = activeScan.value?.analysis ?: return
        if (index !in current.dishes.indices) return

        val updatedDishes = current.dishes.mapIndexed { idx, dish ->
            if (idx == index) {
                val scaled = FoodScoreCalculator.scaleDishByFactor(
                    dish = dish,
                    newPortionText = newPortion.trim().ifBlank { dish.portion },
                    factor = portionMultiplier
                )
                scaled.copy(name = newName.trim().ifBlank { dish.name })
            } else {
                dish
            }
        }

        val recalculated = FoodScoreCalculator.recalculateMeal(current, updatedDishes)
        pendingScanStore.updateAnalysis(recalculated)
        analyticsTracker.trackDishEdited(recalculated.foodScore)
    }

    fun saveMeal() {
        val payload = activeScan.value ?: return
        if (payload.isSaved || _isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                repository.saveMeal(payload.analysis, payload.tempPhotoFile)
                pendingScanStore.markSaved()
                val midKcal = (payload.analysis.totalCaloriesMin + payload.analysis.totalCaloriesMax) / 2
                analyticsTracker.trackMealSaved(payload.analysis.foodScore, midKcal)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun shareRoastBitmap(bitmap: Bitmap?, target: ShareTarget) {
        val analysis = activeScan.value?.analysis ?: return
        if (_isSharing.value) return
        _isSharing.value = true
        viewModelScope.launch {
            try {
                val link = inviteLink.value
                val outcome = if (bitmap != null) {
                    RoastShareHelper.shareRoastBitmap(
                        context = context,
                        bitmap = bitmap,
                        analysis = analysis,
                        inviteLink = link,
                        target = target
                    )
                } else {
                    RoastShareHelper.shareRoastCard(context, analysis, link)
                    ShareOutcome.LAUNCHED
                }
                analyticsTracker.trackRoastShared(
                    target = target.name,
                    score = analysis.foodScore,
                    roastIntensity = roastIntensity.value.promptValue
                )
                _shareFeedback.emit(outcome)
            } finally {
                _isSharing.value = false
            }
        }
    }

    fun onLeaveWithoutSaving() {
        pendingScanStore.discardTempPhotoIfUnsaved()
    }
}
