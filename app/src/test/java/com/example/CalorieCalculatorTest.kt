package com.example

import com.example.core.CalorieCalculator
import com.example.domain.model.ActivityLevel
import com.example.domain.model.UserGoal
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieCalculatorTest {

    @Test
    fun `skippable fields produce sensible default calorie estimate`() {
        val estimate = CalorieCalculator.estimateDailyCalorieTarget(
            goal = UserGoal.MAINTAIN,
            age = null,
            heightCm = null,
            weightKg = null,
            activityLevel = ActivityLevel.MODERATE
        )
        assertTrue("Expected default estimate between 1800 and 2600, got $estimate", estimate in 1800..2600)
    }

    @Test
    fun `gain goal estimates higher than lose goal for same inputs`() {
        val lose = CalorieCalculator.estimateDailyCalorieTarget(
            goal = UserGoal.LOSE,
            age = 25,
            heightCm = 172,
            weightKg = 70,
            activityLevel = ActivityLevel.MODERATE
        )
        val gain = CalorieCalculator.estimateDailyCalorieTarget(
            goal = UserGoal.GAIN,
            age = 25,
            heightCm = 172,
            weightKg = 70,
            activityLevel = ActivityLevel.MODERATE
        )
        assertTrue("Gain ($gain) should exceed lose ($lose)", gain > lose)
    }
}
