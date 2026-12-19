package com.example

import com.example.core.StreakCalculator
import com.example.data.local.MealEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StreakCalculatorTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    private fun mealOn(date: LocalDate, hour: Int = 13, score: Int = 70): MealEntryEntity {
        val ts = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return MealEntryEntity(
            timestamp = ts,
            imageUri = null,
            dishesJson = "[]",
            caloriesMin = 400,
            caloriesMax = 550,
            protein = 18,
            fibre = 6,
            score = score,
            roast = "Test roast"
        )
    }

    @Test
    fun `single meal per day does not count toward streak`() {
        val today = LocalDate.of(2026, 12, 18)
        val meals = listOf(
            mealOn(today.minusDays(1), hour = 13),
            mealOn(today, hour = 13)
        )

        val summary = StreakCalculator.computeStreak(meals, today = today, zoneId = zone)
        assertEquals(0, summary.currentStreak)
        assertEquals(1, summary.todayMealCount)
    }

    @Test
    fun `two or more meals per day counts and unlocks 3-day badge`() {
        val today = LocalDate.of(2026, 12, 18)
        val meals = listOf(
            mealOn(today.minusDays(2), 9),
            mealOn(today.minusDays(2), 20),
            mealOn(today.minusDays(1), 9),
            mealOn(today.minusDays(1), 20),
            mealOn(today, 9),
            mealOn(today, 14)
        )

        val summary = StreakCalculator.computeStreak(meals, today = today, zoneId = zone)
        assertEquals(3, summary.currentStreak)
        assertTrue(summary.unlockedBadges.any { it.days == 3 })
        assertEquals(7, summary.nextBadge?.days)
    }

    @Test
    fun `weekly streak freeze preserves streak across one missed day`() {
        val today = LocalDate.of(2026, 12, 18) // Friday
        val meals = listOf(
            // Monday: 2 meals
            mealOn(today.minusDays(4), 9),
            mealOn(today.minusDays(4), 20),
            // Tuesday: 2 meals
            mealOn(today.minusDays(3), 9),
            mealOn(today.minusDays(3), 20),
            // Wednesday: missed (should use 1 weekly freeze!)
            // Thursday: 2 meals
            mealOn(today.minusDays(1), 9),
            mealOn(today.minusDays(1), 20),
            // Friday (today): 2 meals
            mealOn(today, 9),
            mealOn(today, 20)
        )

        val summary = StreakCalculator.computeStreak(meals, today = today, zoneId = zone)
        assertEquals(4, summary.currentStreak)
        assertEquals(0, summary.freezesRemainingThisWeek)
        assertTrue(summary.usedFreezeDates.contains(today.minusDays(2)))
    }
}
