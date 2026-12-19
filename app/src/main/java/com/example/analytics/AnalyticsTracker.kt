package com.example.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Private app analytics interface routed exclusively to Google Analytics for Firebase.
 * Tracks visits, sign-ups, funnel events, paywall A/B performance, and roast/score properties
 * without exposing analytics data inside the app UI or logging sensitive photos/PII.
 */
interface AnalyticsTracker {
    fun trackScreenVisit(screenName: String)
    fun trackOnboardingStarted()
    fun trackSignUp(goal: String, dietType: String, skippedStats: Boolean)
    fun trackScanStarted(source: String, isFreeTier: Boolean)
    fun trackScanCompleted(
        score: Int,
        roastIntensity: String,
        isFreeTier: Boolean,
        dishesCount: Int,
        confidence: Double
    )
    fun trackScanFailed(failureType: String)
    fun trackDishEdited(scoreAfter: Int)
    fun trackMealSaved(score: Int, caloriesMid: Int)
    fun trackRoastShared(target: String, score: Int, roastIntensity: String)
    fun trackRoastIntensityChanged(roastIntensity: String)
    fun trackPaywallViewed(variant: String, triggerSource: String)
    fun trackTrialStarted(planId: String, variant: String)
    fun trackPurchaseCompleted(planId: String, priceInr: Int, variant: String)
    fun trackPurchaseRestored(restoredActive: Boolean)
    fun trackCancelFlowAction(reason: String, action: String)
    fun trackReferralInviteShared()
    fun trackReferralCodeApplied(success: Boolean)
    fun trackHistoryExported(mealCount: Int)
}

@Singleton
class FirebaseAnalyticsTracker @Inject constructor(
    @ApplicationContext private val context: Context
) : AnalyticsTracker {

    private val firebaseAnalytics: FirebaseAnalytics? by lazy {
        runCatching { FirebaseAnalytics.getInstance(context) }.getOrNull()
    }

    override fun trackScreenVisit(screenName: String) {
        logEvent(
            FirebaseAnalytics.Event.SCREEN_VIEW,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            }
        )
    }

    override fun trackOnboardingStarted() {
        logEvent("onboarding_started", Bundle())
    }

    override fun trackSignUp(goal: String, dietType: String, skippedStats: Boolean) {
        logEvent(
            FirebaseAnalytics.Event.SIGN_UP,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.METHOD, if (skippedStats) "quick_skip" else "full_profile")
                putString("goal", goal)
                putString("diet_type", dietType)
            }
        )
    }

    override fun trackScanStarted(source: String, isFreeTier: Boolean) {
        logEvent(
            "meal_scan_started",
            Bundle().apply {
                putString("source", source)
                putString("tier", if (isFreeTier) "free" else "premium")
            }
        )
    }

    override fun trackScanCompleted(
        score: Int,
        roastIntensity: String,
        isFreeTier: Boolean,
        dishesCount: Int,
        confidence: Double
    ) {
        logEvent(
            "meal_scan_completed",
            Bundle().apply {
                putInt("score", score)
                putString("roast_intensity", roastIntensity)
                putString("tier", if (isFreeTier) "free" else "premium")
                putInt("dishes_count", dishesCount)
                putDouble("confidence", confidence)
            }
        )
    }

    override fun trackScanFailed(failureType: String) {
        logEvent(
            "meal_scan_failed",
            Bundle().apply {
                putString("failure_type", failureType)
            }
        )
    }

    override fun trackDishEdited(scoreAfter: Int) {
        logEvent(
            "dish_edited",
            Bundle().apply {
                putInt("score", scoreAfter)
            }
        )
    }

    override fun trackMealSaved(score: Int, caloriesMid: Int) {
        logEvent(
            "meal_saved",
            Bundle().apply {
                putInt("score", score)
                putInt("calories_mid", caloriesMid)
            }
        )
    }

    override fun trackRoastShared(target: String, score: Int, roastIntensity: String) {
        logEvent(
            FirebaseAnalytics.Event.SHARE,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.CONTENT_TYPE, "roast_card")
                putString(FirebaseAnalytics.Param.METHOD, target)
                putInt("score", score)
                putString("roast_intensity", roastIntensity)
            }
        )
    }

    override fun trackRoastIntensityChanged(roastIntensity: String) {
        logEvent(
            "roast_intensity_changed",
            Bundle().apply {
                putString("roast_intensity", roastIntensity)
            }
        )
    }

    override fun trackPaywallViewed(variant: String, triggerSource: String) {
        logEvent(
            "paywall_viewed",
            Bundle().apply {
                putString("paywall_variant", variant)
                putString("trigger_source", triggerSource)
            }
        )
    }

    override fun trackTrialStarted(planId: String, variant: String) {
        logEvent(
            "start_trial",
            Bundle().apply {
                putString(FirebaseAnalytics.Param.ITEM_ID, planId)
                putString("paywall_variant", variant)
            }
        )
    }

    override fun trackPurchaseCompleted(planId: String, priceInr: Int, variant: String) {
        logEvent(
            FirebaseAnalytics.Event.PURCHASE,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.ITEM_ID, planId)
                putString(FirebaseAnalytics.Param.CURRENCY, "INR")
                putDouble(FirebaseAnalytics.Param.VALUE, priceInr.toDouble())
                putString("paywall_variant", variant)
            }
        )
    }

    override fun trackPurchaseRestored(restoredActive: Boolean) {
        logEvent(
            "purchase_restored",
            Bundle().apply {
                putBoolean("restored_active", restoredActive)
            }
        )
    }

    override fun trackCancelFlowAction(reason: String, action: String) {
        logEvent(
            "subscription_cancel_flow",
            Bundle().apply {
                putString("reason", reason)
                putString("action", action)
            }
        )
    }

    override fun trackReferralInviteShared() {
        logEvent("referral_invite_shared", Bundle())
    }

    override fun trackReferralCodeApplied(success: Boolean) {
        logEvent(
            "referral_code_applied",
            Bundle().apply {
                putBoolean("success", success)
            }
        )
    }

    override fun trackHistoryExported(mealCount: Int) {
        logEvent(
            "history_csv_exported",
            Bundle().apply {
                putInt("meal_count", mealCount)
            }
        )
    }

    private fun logEvent(name: String, params: Bundle) {
        runCatching {
            firebaseAnalytics?.logEvent(name, params)
        }
    }
}
