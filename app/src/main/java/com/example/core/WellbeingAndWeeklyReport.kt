package com.example.core

import com.example.data.local.MealEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

data class DailyMacroPoint(
    val date: LocalDate,
    val dayLabel: String,
    val proteinG: Int,
    val fibreG: Int,
    val mealCount: Int
)

data class WeeklyReport(
    val mealCount: Int,
    val averageFoodScore: Int,
    val bestMeal: MealEntryEntity?,
    val worstMeal: MealEntryEntity?,
    val worstMealKindRoast: String?,
    val dailyPoints: List<DailyMacroPoint>,
    val averageProteinG: Int,
    val averageFibreG: Int
)

object WeeklyReportCalculator {

    fun build(
        meals: List<MealEntryEntity>,
        isHinglish: Boolean,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WeeklyReport {
        val startDate = today.minusDays(6)
        val weekMeals = meals.filter { entry ->
            val date = Instant.ofEpochMilli(entry.timestamp).atZone(zoneId).toLocalDate()
            !date.isBefore(startDate) && !date.isAfter(today)
        }

        val byDate = weekMeals.groupBy { entry ->
            Instant.ofEpochMilli(entry.timestamp).atZone(zoneId).toLocalDate()
        }

        val dailyPoints = (0..6).map { offset ->
            val d = startDate.plusDays(offset.toLong())
            val dayList = byDate[d].orEmpty()
            DailyMacroPoint(
                date = d,
                dayLabel = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                proteinG = dayList.sumOf { it.protein },
                fibreG = dayList.sumOf { it.fibre },
                mealCount = dayList.size
            )
        }

        val avgScore = if (weekMeals.isEmpty()) {
            0
        } else {
            weekMeals.map { it.score }.average().roundToInt()
        }

        val bestMeal = weekMeals.maxByOrNull { it.score }
        val worstMeal = if (weekMeals.size >= 2) weekMeals.minByOrNull { it.score } else null

        val kindRoast = worstMeal?.let { meal ->
            val base = meal.roast.ifBlank {
                if (isHinglish) "Thoda heavy ho gaya tha, par koi baat nahi!"
                else "That one was a little indulgent, and that's totally okay!"
            }
            if (isHinglish) {
                "$base Agli plate mein thoda dahi ya salad balance kar dega."
            } else {
                "$base Next plate, a side of curd or salad balances it right out."
            }
        }

        val activeDays = dailyPoints.filter { it.mealCount > 0 }
        val avgProtein = if (activeDays.isEmpty()) 0 else activeDays.map { it.proteinG }.average().roundToInt()
        val avgFibre = if (activeDays.isEmpty()) 0 else activeDays.map { it.fibreG }.average().roundToInt()

        return WeeklyReport(
            mealCount = weekMeals.size,
            averageFoodScore = avgScore,
            bestMeal = bestMeal,
            worstMeal = worstMeal,
            worstMealKindRoast = kindRoast,
            dailyPoints = dailyPoints,
            averageProteinG = avgProtein,
            averageFibreG = avgFibre
        )
    }
}
