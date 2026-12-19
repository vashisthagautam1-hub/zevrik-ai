package com.example

import com.example.core.WeeklyReportCalculator
import com.example.core.WellbeingGuardrail
import com.example.data.local.MealEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WellbeingAndWeeklyTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    private fun meal(
        date: LocalDate,
        hour: Int,
        calMin: Int,
        calMax: Int,
        protein: Int,
        fibre: Int,
        score: Int
    ): MealEntryEntity {
        val ts = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return MealEntryEntity(
            timestamp = ts,
            imageUri = null,
            dishesJson = "[]",
            caloriesMin = calMin,
            caloriesMax = calMax,
            protein = protein,
            fibre = fibre,
            score = score,
            roast = "Test roast"
        )
    }

    @Test
    fun `wellbeing guardrail triggers on repeated very low calorie days and softens roasts`() {
        val today = LocalDate.of(2026, 12, 18)
        val meals = listOf(
            meal(today.minusDays(1), 9, 250, 300, 8, 3, 60),
            meal(today.minusDays(1), 20, 300, 350, 10, 3, 62),
            meal(today, 9, 200, 260, 6, 2, 58),
            meal(today, 20, 250, 300, 8, 2, 60)
        )

        val status = WellbeingGuardrail.evaluate(
            meals = meals,
            dailyCalorieGoal = 2000,
            today = today,
            zoneId = zone
        )

        assertTrue(status.shouldShowSupportBanner)
        assertTrue(status.softenRoasts)
        assertTrue(status.isExtremeLowDayToday)

        val softened = WellbeingGuardrail.softenRoastIfNeeded(
            roast = "Chai aur biscuit hi khaya kya?",
            soften = status.softenRoasts,
            isHinglish = true
        )
        assertTrue(softened.contains("khayal", ignoreCase = true))
    }

    @Test
    fun `wellbeing guardrail stays quiet for normal calorie intake`() {
        val today = LocalDate.of(2026, 12, 18)
        val meals = listOf(
            meal(today, 9, 450, 550, 18, 6, 78),
            meal(today, 13, 650, 780, 26, 8, 82)
        )

        val status = WellbeingGuardrail.evaluate(
            meals = meals,
            dailyCalorieGoal = 2000,
            today = today,
            zoneId = zone
        )

        assertFalse(status.shouldShowSupportBanner)
        assertFalse(status.softenRoasts)
    }

    @Test
    fun `weekly report computes average score, best meal, worst meal with kind roast, and 7 day points`() {
        val today = LocalDate.of(2026, 12, 18)
        val meals = listOf(
            meal(today.minusDays(2), 13, 500, 650, 25, 9, 86),
            meal(today, 20, 800, 1000, 14, 2, 42)
        )

        val report = WeeklyReportCalculator.build(
            meals = meals,
            isHinglish = true,
            today = today,
            zoneId = zone
        )

        assertEquals(2, report.mealCount)
        assertEquals(64, report.averageFoodScore)
        assertEquals(86, report.bestMeal?.score)
        assertEquals(42, report.worstMeal?.score)
        assertNotNull(report.worstMealKindRoast)
        assertEquals(7, report.dailyPoints.size)
    }
}
