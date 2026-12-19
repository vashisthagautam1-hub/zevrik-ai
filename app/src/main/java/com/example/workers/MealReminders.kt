package com.example.workers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.local.MealEntryDao
import com.example.data.local.PreferencesDataStore
import com.example.domain.model.AppLanguage
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

object NotificationHelper {
    private const val CHANNEL_ID = "zevrik_meal_reminders"

    fun showReminder(context: Context, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Zevrik Meal Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Friendly meal scan reminders and gentle check-ins"
        }
        manager.createNotificationChannel(channel)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

@HiltWorker
class MealReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val mealEntryDao: MealEntryDao,
    private val preferencesDataStore: PreferencesDataStore
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!preferencesDataStore.remindersEnabledFlow.first()) {
            return Result.success()
        }

        val slot = inputData.getString(KEY_MEAL_SLOT) ?: SLOT_LUNCH
        val language = preferencesDataStore.languageFlow.first()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val zone = ZoneId.systemDefault()

        val todayMeals = mealEntryDao.getAllMealsOnce().filter { entry ->
            Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDate() == today
        }

        // Skip reminder if user already logged a meal in this window
        val alreadyLoggedInWindow = todayMeals.any { entry ->
            val hour = Instant.ofEpochMilli(entry.timestamp).atZone(zone).hour
            when (slot) {
                SLOT_BREAKFAST -> hour in 5..11
                SLOT_LUNCH -> hour in 12..16
                else -> hour >= 17
            }
        }
        if (alreadyLoggedInWindow) return Result.success()

        val (title, body, notifId) = when (slot) {
            SLOT_BREAKFAST -> if (language == AppLanguage.HINGLISH) {
                Triple(
                    "Breakfast ka time!",
                    "Poha, paratha ya chai — plate ki photo bhejo, roast ready hai.",
                    1001
                )
            } else {
                Triple(
                    "Breakfast check-in",
                    "Snap your morning plate — Zevrik's roast is warmed up.",
                    1001
                )
            }

            SLOT_LUNCH -> if (language == AppLanguage.HINGLISH) {
                Triple(
                    "Lunch ka time.",
                    "Plate ki photo bhejo, roast ready hai.",
                    1002
                )
            } else {
                Triple(
                    "Lunch time!",
                    "Snap your lunch plate — your roast is ready.",
                    1002
                )
            }

            else -> if (language == AppLanguage.HINGLISH) {
                Triple(
                    "Dinner time ho gaya!",
                    "Aaj ki aakhri plate scan karo aur apna streak lock karo.",
                    1003
                )
            } else {
                Triple(
                    "Dinner time!",
                    "Snap tonight's plate and lock in your daily streak.",
                    1003
                )
            }
        }

        NotificationHelper.showReminder(applicationContext, notifId, title, body)
        return Result.success()
    }

    companion object {
        const val KEY_MEAL_SLOT = "meal_slot"
        const val SLOT_BREAKFAST = "breakfast"
        const val SLOT_LUNCH = "lunch"
        const val SLOT_DINNER = "dinner"
    }
}

@HiltWorker
class LapsedUserWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val mealEntryDao: MealEntryDao,
    private val preferencesDataStore: PreferencesDataStore
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!preferencesDataStore.remindersEnabledFlow.first()) {
            return Result.success()
        }

        val lastMealTs = mealEntryDao.getLastMealTimestamp() ?: return Result.success()
        val now = System.currentTimeMillis()
        val threeDaysMs = TimeUnit.DAYS.toMillis(3)
        if (now - lastMealTs < threeDaysMs) return Result.success()

        val lastNudgeTs = preferencesDataStore.lastNudgeTimestampFlow.first()
        if (now - lastNudgeTs < threeDaysMs) return Result.success()

        val language = preferencesDataStore.languageFlow.first()
        val (title, body) = if (language == AppLanguage.HINGLISH) {
            "Hey, hum yahin hain" to
                "Jab bhi mann kare ek plate snap kar lena — koi pressure nahi, bas apna khayal rakho."
        } else {
            "Whenever you're ready" to
                "No pressure at all — snap a meal whenever you feel like checking in."
        }

        NotificationHelper.showReminder(applicationContext, 1004, title, body)
        preferencesDataStore.setLastNudgeTimestamp(now)
        return Result.success()
    }
}

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val workManager by lazy { WorkManager.getInstance(context) }

    fun scheduleAll() {
        scheduleSlot(
            uniqueName = WORK_BREAKFAST,
            slot = MealReminderWorker.SLOT_BREAKFAST,
            targetTime = LocalTime.of(8, 30)
        )
        scheduleSlot(
            uniqueName = WORK_LUNCH,
            slot = MealReminderWorker.SLOT_LUNCH,
            targetTime = LocalTime.of(13, 30)
        )
        scheduleSlot(
            uniqueName = WORK_DINNER,
            slot = MealReminderWorker.SLOT_DINNER,
            targetTime = LocalTime.of(20, 30)
        )

        val lapsedRequest = PeriodicWorkRequestBuilder<LapsedUserWorker>(
            24,
            TimeUnit.HOURS
        ).build()
        workManager.enqueueUniquePeriodicWork(
            WORK_LAPSED,
            ExistingPeriodicWorkPolicy.KEEP,
            lapsedRequest
        )
    }

    fun cancelAll() {
        workManager.cancelUniqueWork(WORK_BREAKFAST)
        workManager.cancelUniqueWork(WORK_LUNCH)
        workManager.cancelUniqueWork(WORK_DINNER)
        workManager.cancelUniqueWork(WORK_LAPSED)
    }

    private fun scheduleSlot(uniqueName: String, slot: String, targetTime: LocalTime) {
        val now = LocalDateTime.now()
        var nextRun = now.toLocalDate().atTime(targetTime)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1L)

        val request = PeriodicWorkRequestBuilder<MealReminderWorker>(
            24,
            TimeUnit.HOURS
        )
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setInputData(workDataOf(MealReminderWorker.KEY_MEAL_SLOT to slot))
            .build()

        workManager.enqueueUniquePeriodicWork(
            uniqueName,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        private const val WORK_BREAKFAST = "zevrik_reminder_breakfast"
        private const val WORK_LUNCH = "zevrik_reminder_lunch"
        private const val WORK_DINNER = "zevrik_reminder_dinner"
        private const val WORK_LAPSED = "zevrik_lapsed_user_nudge"
    }
}
