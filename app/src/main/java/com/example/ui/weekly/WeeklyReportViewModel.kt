package com.example.ui.weekly

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.billing.SubscriptionCoordinator
import com.example.core.RoastShareHelper
import com.example.core.StreakBadge
import com.example.core.StreakCalculator
import com.example.core.StreakSummary
import com.example.core.WeeklyReport
import com.example.core.WeeklyReportCalculator
import com.example.data.repository.ZevrikRepository
import com.example.domain.model.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WeeklyUiState(
    val report: WeeklyReport = WeeklyReportCalculator.build(emptyList(), isHinglish = true),
    val streakSummary: StreakSummary = StreakCalculator.computeStreak(emptyList()),
    val isHinglish: Boolean = true,
    val isPremium: Boolean = false
)

@HiltViewModel
class WeeklyReportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ZevrikRepository,
    subscriptionCoordinator: SubscriptionCoordinator,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    val uiState: StateFlow<WeeklyUiState> = combine(
        repository.savedMealsFlow,
        repository.languageFlow,
        subscriptionCoordinator.accessFlow
    ) { meals, language, access ->
        val isHinglish = language == AppLanguage.HINGLISH
        WeeklyUiState(
            report = WeeklyReportCalculator.build(meals, isHinglish = isHinglish),
            streakSummary = StreakCalculator.computeStreak(meals),
            isHinglish = isHinglish,
            isPremium = access.isPremium
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WeeklyUiState()
    )

    fun shareWeeklyReport() {
        val current = uiState.value
        viewModelScope.launch {
            RoastShareHelper.shareWeeklyReportCard(
                context = context,
                report = current.report,
                isHinglish = current.isHinglish
            )
        }
    }

    fun shareBadge(badge: StreakBadge) {
        val current = uiState.value
        viewModelScope.launch {
            RoastShareHelper.shareStreakBadgeCard(
                context = context,
                badge = badge,
                currentStreak = current.streakSummary.currentStreak,
                isHinglish = current.isHinglish
            )
        }
    }

    fun exportHistoryCsv() {
        viewModelScope.launch {
            runCatching {
                val csvFile = repository.exportMealHistoryCsv()
                analyticsTracker.trackHistoryExported(uiState.value.report.mealCount)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    csvFile
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Zevrik AI Meal History")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, "Export Meal History").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
    }
}
