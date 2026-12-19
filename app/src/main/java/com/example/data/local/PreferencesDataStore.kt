package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.ReferralPolicy
import com.example.core.ReferralState
import com.example.domain.model.AppLanguage
import com.example.domain.model.RoastIntensity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "zevrik_prefs")

@Singleton
class PreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val ROAST_INTENSITY = stringPreferencesKey("roast_intensity")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val LAST_NUDGE_TS = longPreferencesKey("last_nudge_ts")

        val MY_INVITE_CODE = stringPreferencesKey("my_invite_code")
        val APPLIED_FRIEND_CODE = stringPreferencesKey("applied_friend_code")
        val SCANS_SINCE_REFERRAL = intPreferencesKey("scans_since_referral")
        val FRIEND_REWARD_UNLOCKED = booleanPreferencesKey("friend_reward_unlocked")
        val SUCCESSFUL_INVITES = intPreferencesKey("successful_invites")
        val TOTAL_PREMIUM_DAYS = intPreferencesKey("total_premium_days")
        val PREMIUM_EXPIRES_AT = longPreferencesKey("premium_expires_at")

        val DAILY_SCAN_DATE = longPreferencesKey("daily_scan_date")
        val DAILY_SCAN_COUNT = intPreferencesKey("daily_scan_count")
        val TOTAL_SUCCESSFUL_SCANS = intPreferencesKey("total_successful_scans")
        val FIRST_SCAN_PAYWALL_SHOWN = booleanPreferencesKey("first_scan_paywall_shown")
        val SUBSCRIPTION_PAUSED_UNTIL = longPreferencesKey("subscription_paused_until")
    }

    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.LANGUAGE]) {
            AppLanguage.ENGLISH.name -> AppLanguage.ENGLISH
            else -> AppLanguage.HINGLISH
        }
    }

    val roastIntensityFlow: Flow<RoastIntensity> = context.dataStore.data.map { prefs ->
        RoastIntensity.entries.firstOrNull { it.name == prefs[Keys.ROAST_INTENSITY] }
            ?: RoastIntensity.MILD
    }

    val remindersEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.REMINDERS_ENABLED] ?: true
    }

    val lastNudgeTimestampFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_NUDGE_TS] ?: 0L
    }

    val referralStateFlow: Flow<ReferralState> = context.dataStore.data.map { prefs ->
        val code = prefs[Keys.MY_INVITE_CODE] ?: ReferralPolicy.generateInviteCode()
        ReferralState(
            myInviteCode = code,
            myInviteLink = ReferralPolicy.buildInviteLink(code),
            appliedFriendCode = prefs[Keys.APPLIED_FRIEND_CODE],
            scansCompletedSinceReferral = prefs[Keys.SCANS_SINCE_REFERRAL] ?: 0,
            friendRewardUnlocked = prefs[Keys.FRIEND_REWARD_UNLOCKED] ?: false,
            successfulInvitesCount = prefs[Keys.SUCCESSFUL_INVITES] ?: 0,
            totalPremiumDaysEarned = prefs[Keys.TOTAL_PREMIUM_DAYS] ?: 0,
            premiumExpiresAtMillis = prefs[Keys.PREMIUM_EXPIRES_AT] ?: 0L
        )
    }

    val scansUsedTodayFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        val todayEpoch = LocalDate.now().toEpochDay()
        if (prefs[Keys.DAILY_SCAN_DATE] == todayEpoch) {
            prefs[Keys.DAILY_SCAN_COUNT] ?: 0
        } else {
            0
        }
    }

    val totalSuccessfulScansFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.TOTAL_SUCCESSFUL_SCANS] ?: 0
    }

    val firstScanPaywallShownFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FIRST_SCAN_PAYWALL_SHOWN] ?: false
    }

    val subscriptionPausedUntilFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.SUBSCRIPTION_PAUSED_UNTIL] ?: 0L
    }

    suspend fun ensureInviteCodePersisted(): String {
        var resolvedCode = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.MY_INVITE_CODE]
            if (existing.isNullOrBlank()) {
                val generated = ReferralPolicy.generateInviteCode()
                prefs[Keys.MY_INVITE_CODE] = generated
                resolvedCode = generated
            } else {
                resolvedCode = existing
            }
        }
        return resolvedCode
    }

    suspend fun saveReferralState(state: ReferralState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MY_INVITE_CODE] = state.myInviteCode
            if (state.appliedFriendCode != null) {
                prefs[Keys.APPLIED_FRIEND_CODE] = state.appliedFriendCode
            } else {
                prefs.remove(Keys.APPLIED_FRIEND_CODE)
            }
            prefs[Keys.SCANS_SINCE_REFERRAL] = state.scansCompletedSinceReferral
            prefs[Keys.FRIEND_REWARD_UNLOCKED] = state.friendRewardUnlocked
            prefs[Keys.SUCCESSFUL_INVITES] = state.successfulInvitesCount
            prefs[Keys.TOTAL_PREMIUM_DAYS] = state.totalPremiumDaysEarned
            prefs[Keys.PREMIUM_EXPIRES_AT] = state.premiumExpiresAtMillis
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.name
        }
    }

    suspend fun setRoastIntensity(intensity: RoastIntensity) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROAST_INTENSITY] = intensity.name
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun setLastNudgeTimestamp(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_NUDGE_TS] = timestamp
        }
    }

    suspend fun incrementDailyScanCount() {
        val todayEpoch = LocalDate.now().toEpochDay()
        context.dataStore.edit { prefs ->
            val currentDay = prefs[Keys.DAILY_SCAN_DATE] ?: -1L
            val currentCount = if (currentDay == todayEpoch) (prefs[Keys.DAILY_SCAN_COUNT] ?: 0) else 0
            prefs[Keys.DAILY_SCAN_DATE] = todayEpoch
            prefs[Keys.DAILY_SCAN_COUNT] = currentCount + 1
            prefs[Keys.TOTAL_SUCCESSFUL_SCANS] = (prefs[Keys.TOTAL_SUCCESSFUL_SCANS] ?: 0) + 1
        }
    }

    suspend fun markFirstScanPaywallShown() {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIRST_SCAN_PAYWALL_SHOWN] = true
        }
    }

    suspend fun setSubscriptionPausedUntil(untilMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUBSCRIPTION_PAUSED_UNTIL] = untilMillis
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
