package com.example.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.billing.PaywallVariant
import com.example.billing.RemoteConfigManager
import com.example.core.CalorieCalculator
import com.example.data.repository.ZevrikRepository
import com.example.domain.model.ActivityLevel
import com.example.domain.model.AppLanguage
import com.example.domain.model.DietType
import com.example.domain.model.UserGoal
import com.example.domain.model.UserProfile
import com.example.workers.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val goal: UserGoal = UserGoal.MAINTAIN,
    val dietType: DietType = DietType.VEG,
    val ageInput: String = "",
    val heightInput: String = "",
    val weightInput: String = "",
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val showOptionalStats: Boolean = false,
    val estimatedCalories: Int = 2000,
    val isSaving: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: ZevrikRepository,
    private val reminderScheduler: ReminderScheduler,
    private val analyticsTracker: AnalyticsTracker,
    private val remoteConfigManager: RemoteConfigManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val existing = repository.getUserProfileOnce()
            if (existing == null) {
                analyticsTracker.trackOnboardingStarted()
            } else {
                _uiState.update {
                    it.copy(
                        goal = existing.goal,
                        dietType = existing.dietType,
                        ageInput = existing.age?.toString().orEmpty(),
                        heightInput = existing.heightCm?.toString().orEmpty(),
                        weightInput = existing.weightKg?.toString().orEmpty(),
                        activityLevel = existing.activityLevel,
                        estimatedCalories = existing.dailyCalorieGoal
                    )
                }
            }
        }
    }

    fun selectGoal(goal: UserGoal) {
        _uiState.update { state ->
            val updated = state.copy(goal = goal)
            updated.copy(estimatedCalories = computeEstimate(updated))
        }
    }

    fun selectDiet(dietType: DietType) {
        _uiState.update { it.copy(dietType = dietType) }
    }

    fun toggleOptionalStats() {
        _uiState.update { it.copy(showOptionalStats = !it.showOptionalStats) }
    }

    fun updateAge(value: String) {
        val filtered = value.filter { it.isDigit() }.take(2)
        _uiState.update { state ->
            val updated = state.copy(ageInput = filtered)
            updated.copy(estimatedCalories = computeEstimate(updated))
        }
    }

    fun updateHeight(value: String) {
        val filtered = value.filter { it.isDigit() }.take(3)
        _uiState.update { state ->
            val updated = state.copy(heightInput = filtered)
            updated.copy(estimatedCalories = computeEstimate(updated))
        }
    }

    fun updateWeight(value: String) {
        val filtered = value.filter { it.isDigit() }.take(3)
        _uiState.update { state ->
            val updated = state.copy(weightInput = filtered)
            updated.copy(estimatedCalories = computeEstimate(updated))
        }
    }

    fun selectActivity(level: ActivityLevel) {
        _uiState.update { state ->
            val updated = state.copy(activityLevel = level)
            updated.copy(estimatedCalories = computeEstimate(updated))
        }
    }

    fun toggleLanguage(current: AppLanguage) {
        viewModelScope.launch {
            val next = if (current == AppLanguage.HINGLISH) {
                AppLanguage.ENGLISH
            } else {
                AppLanguage.HINGLISH
            }
            repository.setLanguage(next)
        }
    }

    fun completeOnboarding(skipOptionalStats: Boolean, onDone: (showPaywallAfterOnboarding: Boolean) -> Unit) {
        val state = _uiState.value
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true) }

        val age = if (skipOptionalStats) null else state.ageInput.toIntOrNull()
        val height = if (skipOptionalStats) null else state.heightInput.toIntOrNull()
        val weight = if (skipOptionalStats) null else state.weightInput.toIntOrNull()

        val dailyGoal = CalorieCalculator.estimateDailyCalorieTarget(
            goal = state.goal,
            age = age,
            heightCm = height,
            weightKg = weight,
            activityLevel = state.activityLevel
        )

        viewModelScope.launch {
            repository.saveUserProfile(
                UserProfile(
                    goal = state.goal,
                    dietType = state.dietType,
                    age = age,
                    heightCm = height,
                    weightKg = weight,
                    activityLevel = state.activityLevel,
                    dailyCalorieGoal = dailyGoal,
                    onboardingCompleted = true
                )
            )
            analyticsTracker.trackSignUp(
                goal = state.goal.key,
                dietType = state.dietType.key,
                skippedStats = skipOptionalStats
            )
            reminderScheduler.scheduleAll()
            val showPaywall = remoteConfigManager.config.value.paywallVariant == PaywallVariant.B_AFTER_ONBOARDING
            _uiState.update { it.copy(isSaving = false) }
            onDone(showPaywall)
        }
    }

    private fun computeEstimate(state: OnboardingUiState): Int =
        CalorieCalculator.estimateDailyCalorieTarget(
            goal = state.goal,
            age = state.ageInput.toIntOrNull(),
            heightCm = state.heightInput.toIntOrNull(),
            weightKg = state.weightInput.toIntOrNull(),
            activityLevel = state.activityLevel
        )
}
