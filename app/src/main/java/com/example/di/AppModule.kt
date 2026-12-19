package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.analytics.AnalyticsTracker
import com.example.analytics.FirebaseAnalyticsTracker
import com.example.data.ai.FirebaseFoodAnalyzer
import com.example.data.ai.FoodAnalyzer
import com.example.data.local.MealEntryDao
import com.example.data.local.StreakStateDao
import com.example.data.local.UserProfileDao
import com.example.data.local.ZevrikDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideZevrikDatabase(
        @ApplicationContext context: Context
    ): ZevrikDatabase = Room.databaseBuilder(
        context,
        ZevrikDatabase::class.java,
        "zevrik_ai.db"
    ).build()

    @Provides
    fun provideMealEntryDao(db: ZevrikDatabase): MealEntryDao = db.mealEntryDao()

    @Provides
    fun provideUserProfileDao(db: ZevrikDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideStreakStateDao(db: ZevrikDatabase): StreakStateDao = db.streakStateDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AiBindingModule {

    @Binds
    @Singleton
    abstract fun bindFoodAnalyzer(impl: FirebaseFoodAnalyzer): FoodAnalyzer

    @Binds
    @Singleton
    abstract fun bindAnalyticsTracker(impl: FirebaseAnalyticsTracker): AnalyticsTracker
}
