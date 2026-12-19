package com.example.domain.model

import kotlinx.serialization.Serializable

enum class UserGoal(val key: String) {
    LOSE("lose"),
    GAIN("gain"),
    MAINTAIN("maintain"),
    JUST_FOR_FUN("bas_mazak")
}

enum class DietType(val key: String) {
    VEG("veg"),
    EGG("egg"),
    NON_VEG("non_veg"),
    JAIN("jain")
}

enum class ActivityLevel(val key: String, val multiplier: Double) {
    CHILL("chill", 1.25),
    MODERATE("moderate", 1.45),
    ACTIVE("active", 1.65),
    ATHLETE("athlete", 1.85)
}

enum class RoastIntensity(val promptValue: String) {
    MILD("mild"),
    MEDIUM("medium"),
    DESI_AUNTY("desi_aunty"),
    SAVAGE("savage")
}

enum class AppLanguage {
    HINGLISH,
    ENGLISH
}

data class UserProfile(
    val goal: UserGoal = UserGoal.MAINTAIN,
    val dietType: DietType = DietType.VEG,
    val age: Int? = null,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val dailyCalorieGoal: Int = 2000,
    val onboardingCompleted: Boolean = false
)

@Serializable
data class DishItem(
    val name: String,
    val portion: String,
    val caloriesMin: Int,
    val caloriesMax: Int,
    val proteinG: Int,
    val fibreG: Int,
    val carbsG: Int,
    val fatG: Int
)

@Serializable
data class MealAnalysis(
    val isFood: Boolean,
    val confidence: Double,
    val dishes: List<DishItem>,
    val totalCaloriesMin: Int,
    val totalCaloriesMax: Int,
    val totalProteinG: Int,
    val totalFibreG: Int,
    val foodScore: Int,
    val scoreReason: String,
    val roast: String,
    val tip: String
)
