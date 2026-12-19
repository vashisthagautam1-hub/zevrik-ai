package com.example.core

import com.example.data.local.MealEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class WellbeingStatus(
    val shouldShowSupportBanner: Boolean,
    val softenRoasts: Boolean,
    val isExtremeLowDayToday: Boolean
)

object WellbeingGuardrail {

    private const val EXTREME_LOW_DAILY_KCAL = 950

    /**
     * Never celebrate extreme low-calorie days.
     * If a full logged day (2+ meals) or multiple recent days show very low energy intake,
     * surface a supportive, non-judgmental message and soften roasts.
     */
    fun evaluate(
        meals: List<MealEntryEntity>,
        dailyCalorieGoal: Int,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WellbeingStatus {
        val recentCutoff = today.minusDays(6)
        val byDate = meals
            .map { entry ->
                val date = Instant.ofEpochMilli(entry.timestamp).atZone(zoneId).toLocalDate()
                date to entry
            }
            .filter { (date, _) -> !date.isBefore(recentCutoff) && !date.isAfter(today) }
            .groupBy({ it.first }, { it.second })

        val lowThreshold = maxOf(EXTREME_LOW_DAILY_KCAL, (dailyCalorieGoal * 0.5).toInt())

        val lowDaysCount = byDate.count { (date, dayMeals) ->
            val midTotal = dayMeals.sumOf { (it.caloriesMin + it.caloriesMax) / 2 }
            // Either 2+ meals logged with very low total, or a past completed day under threshold
            val isPastDay = date.isBefore(today)
            (dayMeals.size >= 2 || isPastDay) && midTotal in 1 until lowThreshold
        }

        val todayMeals = byDate[today].orEmpty()
        val todayMid = todayMeals.sumOf { (it.caloriesMin + it.caloriesMax) / 2 }
        val isExtremeLowToday = todayMeals.size >= 2 && todayMid in 1 until lowThreshold

        val supportNeeded = lowDaysCount >= 2 || isExtremeLowToday
        return WellbeingStatus(
            shouldShowSupportBanner = supportNeeded,
            softenRoasts = supportNeeded,
            isExtremeLowDayToday = isExtremeLowToday
        )
    }

    /**
     * Softens a roast line if a wellbeing guardrail is active or a score is very low.
     */
    fun softenRoastIfNeeded(roast: String, soften: Boolean, isHinglish: Boolean): String {
        if (!soften) return roast
        val gentleSuffix = if (isHinglish) {
            " Apna khayal rakho — thoda aur nourishing khana bhi zaroori hai!"
        } else {
            " Take care of yourself — steady, nourishing meals matter!"
        }
        return if (roast.contains("khayal", ignoreCase = true) ||
            roast.contains("take care", ignoreCase = true)
        ) {
            roast
        } else {
            "$roast$gentleSuffix"
        }
    }
}
