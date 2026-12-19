package com.example.data.repository

import android.content.Context
import com.example.core.ImageCompressor
import com.example.core.StreakCalculator
import com.example.data.local.MealEntryDao
import com.example.data.local.MealEntryEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.local.StreakStateDao
import com.example.data.local.StreakStateEntity
import com.example.data.local.UserProfileDao
import com.example.data.local.UserProfileEntity
import com.example.domain.model.ActivityLevel
import com.example.domain.model.AppLanguage
import com.example.domain.model.DietType
import com.example.domain.model.DishItem
import com.example.domain.model.MealAnalysis
import com.example.domain.model.RoastIntensity
import com.example.domain.model.UserGoal
import com.example.domain.model.UserProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ZevrikRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userProfileDao: UserProfileDao,
    private val mealEntryDao: MealEntryDao,
    private val streakStateDao: StreakStateDao,
    private val preferencesDataStore: PreferencesDataStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    val userProfileFlow: Flow<UserProfile?> = userProfileDao.observeProfile().map { entity ->
        entity?.toDomain()
    }

    val languageFlow: Flow<AppLanguage> = preferencesDataStore.languageFlow

    val roastIntensityFlow: Flow<RoastIntensity> = preferencesDataStore.roastIntensityFlow

    val remindersEnabledFlow: Flow<Boolean> = preferencesDataStore.remindersEnabledFlow

    val referralStateFlow: Flow<com.example.core.ReferralState> = preferencesDataStore.referralStateFlow

    val scansUsedTodayFlow: Flow<Int> = preferencesDataStore.scansUsedTodayFlow

    val totalSuccessfulScansFlow: Flow<Int> = preferencesDataStore.totalSuccessfulScansFlow

    val firstScanPaywallShownFlow: Flow<Boolean> = preferencesDataStore.firstScanPaywallShownFlow

    val subscriptionPausedUntilFlow: Flow<Long> = preferencesDataStore.subscriptionPausedUntilFlow

    val savedMealsFlow: Flow<List<MealEntryEntity>> = mealEntryDao.observeAllMeals()

    val streakStateFlow: Flow<StreakStateEntity?> = streakStateDao.observeStreak()

    suspend fun ensureInviteCode(): String = preferencesDataStore.ensureInviteCodePersisted()

    suspend fun applyFriendReferralCode(rawCode: String): com.example.core.ReferralApplyResult {
        preferencesDataStore.ensureInviteCodePersisted()
        val current = preferencesDataStore.referralStateFlow.first()
        val (updated, result) = com.example.core.ReferralPolicy.applyFriendCode(current, rawCode)
        if (result == com.example.core.ReferralApplyResult.APPLIED) {
            preferencesDataStore.saveReferralState(updated)
        }
        return result
    }

    suspend fun recordSuccessfulScanForReferral() {
        preferencesDataStore.ensureInviteCodePersisted()
        val current = preferencesDataStore.referralStateFlow.first()
        val updated = com.example.core.ReferralPolicy.onScanCompleted(current)
        if (updated != current) {
            preferencesDataStore.saveReferralState(updated)
        }
    }

    suspend fun recordCompletedScanQuota() {
        preferencesDataStore.incrementDailyScanCount()
    }

    suspend fun markFirstScanPaywallShown() {
        preferencesDataStore.markFirstScanPaywallShown()
    }

    suspend fun getUserProfileOnce(): UserProfile? = userProfileDao.getProfileOnce()?.toDomain()

    suspend fun saveUserProfile(profile: UserProfile) {
        userProfileDao.upsertProfile(
            UserProfileEntity(
                id = 1,
                goal = profile.goal.key,
                dietType = profile.dietType.key,
                age = profile.age,
                heightCm = profile.heightCm,
                weightKg = profile.weightKg,
                activityLevel = profile.activityLevel.key,
                dailyCalorieGoal = profile.dailyCalorieGoal,
                onboardingCompleted = profile.onboardingCompleted
            )
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        preferencesDataStore.setLanguage(language)
    }

    suspend fun setRoastIntensity(intensity: RoastIntensity) {
        preferencesDataStore.setRoastIntensity(intensity)
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        preferencesDataStore.setRemindersEnabled(enabled)
    }

    suspend fun saveMeal(analysis: MealAnalysis, tempPhotoFile: File?): Long {
        val permanentPath = if (tempPhotoFile != null && tempPhotoFile.exists()) {
            ImageCompressor.saveToPermanentMealFile(context, tempPhotoFile)
        } else {
            null
        }
        val dishesJson = json.encodeToString(analysis.dishes)
        val now = System.currentTimeMillis()
        val id = mealEntryDao.insertMeal(
            MealEntryEntity(
                timestamp = now,
                imageUri = permanentPath,
                dishesJson = dishesJson,
                caloriesMin = analysis.totalCaloriesMin,
                caloriesMax = analysis.totalCaloriesMax,
                protein = analysis.totalProteinG,
                fibre = analysis.totalFibreG,
                score = analysis.foodScore,
                roast = analysis.roast,
                scoreReason = analysis.scoreReason,
                tip = analysis.tip
            )
        )
        syncStreakState()
        return id
    }

    suspend fun deleteMeal(entry: MealEntryEntity) {
        mealEntryDao.deleteById(entry.id)
        entry.imageUri?.let { path ->
            runCatching { File(path).delete() }
        }
        syncStreakState()
    }

    fun decodeDishes(dishesJson: String): List<DishItem> = runCatching {
        json.decodeFromString<List<DishItem>>(dishesJson)
    }.getOrDefault(emptyList())

    suspend fun syncStreakState() {
        val allMeals = mealEntryDao.getAllMealsOnce()
        val summary = StreakCalculator.computeStreak(allMeals)
        streakStateDao.upsertStreak(
            StreakStateEntity(
                id = 1,
                currentStreak = summary.currentStreak,
                longestStreak = summary.longestStreak,
                freezesAvailable = summary.freezesRemainingThisWeek,
                lastCountedDateEpochDay = if (summary.todayMealCount >= StreakCalculator.MEALS_REQUIRED_PER_DAY) {
                    LocalDate.now().toEpochDay()
                } else {
                    null
                },
                lastMealTimestamp = allMeals.maxOfOrNull { it.timestamp }
            )
        )
    }

    suspend fun deleteAllUserData() = withContext(Dispatchers.IO) {
        mealEntryDao.clearAll()
        userProfileDao.clearAll()
        streakStateDao.clearAll()
        preferencesDataStore.clearAll()
        listOf(
            File(context.filesDir, "meals"),
            File(context.cacheDir, "meal_temp"),
            File(context.cacheDir, "shared_roasts"),
            File(context.cacheDir, "exports")
        ).forEach { dir ->
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
    }

    suspend fun exportMealHistoryCsv(): File = withContext(Dispatchers.IO) {
        val meals = mealEntryDao.getAllMealsOnce()
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "zevrik_meal_history.csv")
        val sb = StringBuilder()
        sb.appendLine("id,timestamp,dishes,calories_min,calories_max,protein_g,fibre_g,food_score,roast")
        meals.forEach { m ->
            val dishes = decodeDishes(m.dishesJson).joinToString("; ") { "${it.name} (${it.portion})" }
            val safeDishes = dishes.replace("\"", "\"\"")
            val safeRoast = m.roast.replace("\"", "\"\"")
            sb.appendLine(
                "${m.id},${m.timestamp},\"$safeDishes\",${m.caloriesMin},${m.caloriesMax},${m.protein},${m.fibre},${m.score},\"$safeRoast\""
            )
        }
        outFile.writeText(sb.toString())
        outFile
    }

    private fun UserProfileEntity.toDomain(): UserProfile {
        return UserProfile(
            goal = UserGoal.entries.firstOrNull { it.key == goal } ?: UserGoal.MAINTAIN,
            dietType = DietType.entries.firstOrNull { it.key == dietType } ?: DietType.VEG,
            age = age,
            heightCm = heightCm,
            weightKg = weightKg,
            activityLevel = ActivityLevel.entries.firstOrNull { it.key == activityLevel }
                ?: ActivityLevel.MODERATE,
            dailyCalorieGoal = dailyCalorieGoal,
            onboardingCompleted = onboardingCompleted
        )
    }
}
