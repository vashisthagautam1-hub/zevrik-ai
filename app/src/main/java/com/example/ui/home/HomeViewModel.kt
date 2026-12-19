package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.StreakCalculator
import com.example.core.StreakSummary
import com.example.core.WellbeingGuardrail
import com.example.core.WellbeingStatus
import com.example.data.local.MealEntryEntity
import com.example.data.repository.ZevrikRepository
import com.example.workers.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.roundToInt

data class TodayMealItem(
    val entity: MealEntryEntity,
    val dishTitles: List<String>
)

data class HomeUiState(
    val dailyCalorieGoal: Int = 2000,
    val todayCaloriesMin: Int = 0,
    val todayCaloriesMax: Int = 0,
    val todayProteinG: Int = 0,
    val todayFibreG: Int = 0,
    val averageFoodScore: Int = 0,
    val todaysMeals: List<TodayMealItem> = emptyList(),
    val streakSummary: StreakSummary = StreakSummary(
        currentStreak = 0,
        longestStreak = 0,
        todayMealCount = 0,
        freezesRemainingThisWeek = 1,
        usedFreezeDates = emptySet(),
        unlockedBadges = emptyList(),
        nextBadge = StreakCalculator.ALL_BADGES.first()
    ),
    val wellbeingStatus: WellbeingStatus = WellbeingStatus(
        shouldShowSupportBanner = false,
        softenRoasts = false,
        isExtremeLowDayToday = false
    ),
    val remindersEnabled: Boolean = true
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ZevrikRepository,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.userProfileFlow,
        repository.savedMealsFlow,
        repository.remindersEnabledFlow
    ) { profile, allMeals, remindersEnabled ->
        val goal = profile?.dailyCalorieGoal ?: 2000
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()

        val todaysEntities = allMeals.filter { entry ->
            Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDate() == today
        }

        val todayItems = todaysEntities.map { entity ->
            val dishes = repository.decodeDishes(entity.dishesJson).map { it.name }
            TodayMealItem(entity = entity, dishTitles = dishes)
        }

        val avgScore = if (todaysEntities.isNotEmpty()) {
            todaysEntities.map { it.score }.average().roundToInt()
        } else if (allMeals.isNotEmpty()) {
            allMeals.take(10).map { it.score }.average().roundToInt()
        } else {
            0
        }

        val streakSummary = StreakCalculator.computeStreak(allMeals, today, zone)
        val wellbeing = WellbeingGuardrail.evaluate(allMeals, goal, today, zone)

        HomeUiState(
            dailyCalorieGoal = goal,
            todayCaloriesMin = todaysEntities.sumOf { it.caloriesMin },
            todayCaloriesMax = todaysEntities.sumOf { it.caloriesMax },
            todayProteinG = todaysEntities.sumOf { it.protein },
            todayFibreG = todaysEntities.sumOf { it.fibre },
            averageFoodScore = avgScore,
            todaysMeals = todayItems,
            streakSummary = streakSummary,
            wellbeingStatus = wellbeing,
            remindersEnabled = remindersEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun ensureRemindersScheduled() {
        reminderScheduler.scheduleAll()
    }

    fun deleteMeal(entity: MealEntryEntity) {
        viewModelScope.launch {
            repository.deleteMeal(entity)
        }
    }
}
