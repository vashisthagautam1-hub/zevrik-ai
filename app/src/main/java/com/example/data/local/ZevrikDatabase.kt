package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "meal_entries")
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val imageUri: String?,
    val dishesJson: String,
    val caloriesMin: Int,
    val caloriesMax: Int,
    val protein: Int,
    val fibre: Int,
    val score: Int,
    val roast: String,
    val scoreReason: String = "",
    val tip: String = ""
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val goal: String,
    val dietType: String,
    val age: Int?,
    val heightCm: Int?,
    val weightKg: Int?,
    val activityLevel: String,
    val dailyCalorieGoal: Int,
    val onboardingCompleted: Boolean
)

@Entity(tableName = "streak_state")
data class StreakStateEntity(
    @PrimaryKey val id: Int = 1,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val freezesAvailable: Int = 1,
    val lastCountedDateEpochDay: Long? = null,
    val lastMealTimestamp: Long? = null
)

@Dao
interface MealEntryDao {
    @Query("SELECT * FROM meal_entries ORDER BY timestamp DESC")
    fun observeAllMeals(): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries ORDER BY timestamp DESC")
    suspend fun getAllMealsOnce(): List<MealEntryEntity>

    @Query("SELECT MAX(timestamp) FROM meal_entries")
    suspend fun getLastMealTimestamp(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(entry: MealEntryEntity): Long

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM meal_entries")
    suspend fun clearAll()
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun clearAll()
}

@Dao
interface StreakStateDao {
    @Query("SELECT * FROM streak_state WHERE id = 1")
    fun observeStreak(): Flow<StreakStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreak(streak: StreakStateEntity)

    @Query("DELETE FROM streak_state")
    suspend fun clearAll()
}

@Database(
    entities = [
        MealEntryEntity::class,
        UserProfileEntity::class,
        StreakStateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZevrikDatabase : RoomDatabase() {
    abstract fun mealEntryDao(): MealEntryDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun streakStateDao(): StreakStateDao
}
