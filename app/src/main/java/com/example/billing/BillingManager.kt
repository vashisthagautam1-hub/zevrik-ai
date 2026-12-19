package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.analytics.AnalyticsTracker
import com.example.data.local.PreferencesDataStore
import com.example.workers.TrialReminderWorker
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class BillingState(
    val isRevenueCatConfigured: Boolean = false,
    val hasPlayBillingPremium: Boolean = false,
    val activeProductId: String? = null,
    val isLoadingOfferings: Boolean = false,
    val isPurchasing: Boolean = false,
    val packagesByPlan: Map<SubscriptionPlanId, Package> = emptyMap(),
    val offeringsError: String? = null
)

sealed interface PurchaseOutcome {
    data object Success : PurchaseOutcome
    data object Cancelled : PurchaseOutcome
    data object RevenueCatNotConfigured : PurchaseOutcome
    data class Failed(val message: String) : PurchaseOutcome
}

sealed interface RestoreOutcome {
    data class Restored(val active: Boolean) : RestoreOutcome
    data object RevenueCatNotConfigured : RestoreOutcome
    data class Failed(val message: String) : RestoreOutcome
}

enum class CancelRetentionAction(val key: String) {
    PAUSE_ONE_MONTH("pause_one_month"),
    SWITCH_TO_ANNUAL("switch_to_annual"),
    PROCEED_TO_PLAY_CANCEL("proceed_to_play_cancel")
}

@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val remoteConfigManager: RemoteConfigManager,
    private val analyticsTracker: AnalyticsTracker
) {
    private val _state = MutableStateFlow(BillingState())
    val state: StateFlow<BillingState> = _state.asStateFlow()

    fun configureIfReady() {
        val key = BuildConfig.REVENUECAT_GOOGLE_API_KEY.trim()
        val hasRealKey = key.isNotBlank() &&
            key != PLACEHOLDER_KEY &&
            !key.startsWith("MY_")

        if (!hasRealKey) {
            _state.update { it.copy(isRevenueCatConfigured = false) }
            return
        }

        runCatching {
            if (BuildConfig.DEBUG) {
                Purchases.logLevel = LogLevel.DEBUG
            }
            if (!Purchases.isConfigured) {
                Purchases.configure(
                    PurchasesConfiguration.Builder(context, key).build()
                )
            }
            Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { info ->
                applyCustomerInfo(info)
            }
            _state.update { it.copy(isRevenueCatConfigured = true) }
            refreshCustomerInfo()
            refreshOfferings()
        }.onFailure {
            _state.update { it.copy(isRevenueCatConfigured = false) }
        }
    }

    fun refreshCustomerInfo() {
        if (!_state.value.isRevenueCatConfigured) return
        runCatching {
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = {},
                onSuccess = { info -> applyCustomerInfo(info) }
            )
        }
    }

    fun refreshOfferings() {
        if (!_state.value.isRevenueCatConfigured) return
        _state.update { it.copy(isLoadingOfferings = true, offeringsError = null) }
        runCatching {
            Purchases.sharedInstance.getOfferingsWith(
                onError = { error ->
                    _state.update {
                        it.copy(
                            isLoadingOfferings = false,
                            offeringsError = error.message
                        )
                    }
                },
                onSuccess = { offerings ->
                    val current = offerings.current
                    val mapped = mutableMapOf<SubscriptionPlanId, Package>()
                    current?.availablePackages?.forEach { pkg ->
                        val id = pkg.identifier.lowercase()
                        val productId = pkg.product.id.lowercase()
                        when {
                            id.contains("student") || productId.contains("student") -> {
                                mapped[SubscriptionPlanId.STUDENT_ANNUAL] = pkg
                            }
                            id.contains("annual") || id.contains("rc_annual") || productId.contains("annual") -> {
                                mapped[SubscriptionPlanId.ANNUAL] = pkg
                            }
                            id.contains("month") || id.contains("rc_monthly") || productId.contains("monthly") -> {
                                mapped[SubscriptionPlanId.MONTHLY] = pkg
                            }
                        }
                    }
                    _state.update {
                        it.copy(
                            isLoadingOfferings = false,
                            packagesByPlan = mapped,
                            offeringsError = null
                        )
                    }
                }
            )
        }.onFailure { err ->
            _state.update {
                it.copy(isLoadingOfferings = false, offeringsError = err.message)
            }
        }
    }

    suspend fun purchasePlan(
        activity: Activity,
        plan: SubscriptionPlanId,
        variant: PaywallVariant,
        scheduleTrialReminder: Boolean
    ): PurchaseOutcome {
        val currentState = _state.value
        if (!currentState.isRevenueCatConfigured) {
            return PurchaseOutcome.RevenueCatNotConfigured
        }
        val pkg = currentState.packagesByPlan[plan]
            ?: return PurchaseOutcome.Failed("Google Play product ${plan.productId} not found in RevenueCat current offering.")

        _state.update { it.copy(isPurchasing = true) }
        val config = remoteConfigManager.config.value

        val outcome = suspendCancellableCoroutine { cont ->
            Purchases.sharedInstance.purchaseWith(
                PurchaseParams.Builder(activity, pkg).build(),
                onError = { error: PurchasesError, userCancelled: Boolean ->
                    _state.update { it.copy(isPurchasing = false) }
                    if (userCancelled || error.code == PurchasesErrorCode.PurchaseCancelledError) {
                        cont.resume(PurchaseOutcome.Cancelled)
                    } else {
                        cont.resume(PurchaseOutcome.Failed(error.message))
                    }
                },
                onSuccess = { _, customerInfo ->
                    applyCustomerInfo(customerInfo)
                    _state.update { it.copy(isPurchasing = false) }
                    if (scheduleTrialReminder && config.trialDays > 0) {
                        TrialReminderWorker.scheduleBeforeTrialEnds(context, config.trialDays)
                    }
                    analyticsTracker.trackTrialStarted(plan.productId, variant.key)
                    analyticsTracker.trackPurchaseCompleted(
                        planId = plan.productId,
                        priceInr = config.priceFor(plan),
                        variant = variant.key
                    )
                    cont.resume(PurchaseOutcome.Success)
                }
            )
        }
        return outcome
    }

    suspend fun restorePurchases(): RestoreOutcome {
        if (!_state.value.isRevenueCatConfigured) {
            return RestoreOutcome.RevenueCatNotConfigured
        }
        return suspendCancellableCoroutine { cont ->
            Purchases.sharedInstance.restorePurchasesWith(
                onError = { error ->
                    analyticsTracker.trackPurchaseRestored(false)
                    cont.resume(RestoreOutcome.Failed(error.message))
                },
                onSuccess = { customerInfo ->
                    applyCustomerInfo(customerInfo)
                    val active = customerInfo.entitlements[ENTITLEMENT_PREMIUM]?.isActive == true
                    analyticsTracker.trackPurchaseRestored(active)
                    cont.resume(RestoreOutcome.Restored(active))
                }
            )
        }
    }

    suspend fun handleCancelRetention(
        reason: String,
        action: CancelRetentionAction,
        activity: Activity?
    ) {
        analyticsTracker.trackCancelFlowAction(reason = reason, action = action.key)
        when (action) {
            CancelRetentionAction.PAUSE_ONE_MONTH -> {
                preferencesDataStore.setSubscriptionPausedUntil(
                    System.currentTimeMillis() + 30L * 24L * 60L * 60L * 1000L
                )
                openPlaySubscriptionsCenter(activity)
            }
            CancelRetentionAction.SWITCH_TO_ANNUAL -> {
                if (activity != null && _state.value.packagesByPlan.containsKey(SubscriptionPlanId.ANNUAL)) {
                    purchasePlan(
                        activity = activity,
                        plan = SubscriptionPlanId.ANNUAL,
                        variant = remoteConfigManager.config.value.paywallVariant,
                        scheduleTrialReminder = false
                    )
                } else {
                    openPlaySubscriptionsCenter(activity)
                }
            }
            CancelRetentionAction.PROCEED_TO_PLAY_CANCEL -> {
                openPlaySubscriptionsCenter(activity)
            }
        }
    }

    fun openPlaySubscriptionsCenter(activity: Activity?) {
        val pkgName = context.packageName
        val url = "https://play.google.com/store/account/subscriptions?package=$pkgName"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            (activity ?: context).startActivity(intent)
        }
    }

    private fun applyCustomerInfo(info: CustomerInfo) {
        val entitlement = info.entitlements[ENTITLEMENT_PREMIUM]
        val active = entitlement?.isActive == true
        _state.update {
            it.copy(
                hasPlayBillingPremium = active,
                activeProductId = entitlement?.productIdentifier
            )
        }
    }

    companion object {
        const val ENTITLEMENT_PREMIUM = "premium"
        private const val PLACEHOLDER_KEY = "REVENUECAT_GOOGLE_API_KEY_DEFAULT_VALUE"
    }
}
