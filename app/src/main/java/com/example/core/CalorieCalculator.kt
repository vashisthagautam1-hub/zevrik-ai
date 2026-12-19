package com.example.core

import com.example.domain.model.ActivityLevel
import com.example.domain.model.UserGoal
import kotlin.math.roundToInt

object CalorieCalculator {

    /**
     * Estimates a general daily energy reference range midpoint in kcal from optional onboarding inputs.
     * Uses Mifflin-St Jeor neutral baseline (averaged constant) with safe floor & ceiling.
     * Estimates only, not medical advice.
     */
    fun estimateDailyCalorieTarget(
        goal: UserGoal,
        age: Int?,
        heightCm: Int?,
        weightKg: Int?,
        activityLevel: ActivityLevel
    ): Int {
        val safeWeight = (weightKg ?: 65).coerceIn(35, 180)
        val safeHeight = (heightCm ?: 168).coerceIn(120, 220)
        val safeAge = (age ?: 26).coerceIn(14, 90)

        // Neutral midpoint BMR estimate (avoids gender assumption in quick onboarding)
        val bmr = (10.0 * safeWeight) + (6.25 * safeHeight) - (5.0 * safeAge) - 78.0
        val tdee = bmr * activityLevel.multiplier

        val adjusted = when (goal) {
            UserGoal.LOSE -> tdee - 300.0
            UserGoal.GAIN -> tdee + 300.0
            UserGoal.MAINTAIN -> tdee
            UserGoal.JUST_FOR_FUN -> tdee
        }

        // Round to nearest 50 and enforce healthy floor/ceiling
        val rounded = ((adjusted / 50.0).roundToInt() * 50)
        return rounded.coerceIn(1400, 3600)
    }
}
