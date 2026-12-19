package com.example.billing

import com.example.data.repository.ZevrikRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class SubscriptionAccessSnapshot(
    val isPremium: Boolean = false,
    val hasPlayBillingPremium: Boolean = false,
    val hasReferralPremium: Boolean = false,
    val scansUsedToday: Int = 0,
    val freeDailyScansLimit: Int = 3,
    val totalSuccessfulScans: Int = 0,
    val firstScanPaywallShown: Boolean = false,
    val paywallVariant: PaywallVariant = PaywallVariant.A_AFTER_FIRST_SCAN,
    val isPausedLocally: Boolean = false
) {
    val canStartScan: Boolean
        get() = isPremium || BillingConfigCalculator.canScanForFree(scansUsedToday, freeDailyScansLimit)

    val remainingFreeScansToday: Int
        get() = (freeDailyScansLimit - scansUsedToday).coerceAtLeast(0)
}

@Singleton
class SubscriptionCoordinator @Inject constructor(
    private val billingManager: BillingManager,
    private val remoteConfigManager: RemoteConfigManager,
    private val repository: ZevrikRepository
) {
    val accessFlow: Flow<SubscriptionAccessSnapshot> = combine(
        billingManager.state,
        remoteConfigManager.config,
        repository.referralStateFlow,
        repository.scansUsedTodayFlow,
        combine(
            repository.totalSuccessfulScansFlow,
            repository.firstScanPaywallShownFlow,
            repository.subscriptionPausedUntilFlow
        ) { totalScans, shownFirstPaywall, pausedUntil ->
            Triple(totalScans, shownFirstPaywall, pausedUntil)
        }
    ) { billingState, remoteConfig, referralState, scansToday, triple ->
        val (totalScans, shownFirstPaywall, pausedUntil) = triple
        val referralActive = referralState.isPremiumActive
        val isPremium = billingState.hasPlayBillingPremium || referralActive
        SubscriptionAccessSnapshot(
            isPremium = isPremium,
            hasPlayBillingPremium = billingState.hasPlayBillingPremium,
            hasReferralPremium = referralActive,
            scansUsedToday = scansToday,
            freeDailyScansLimit = remoteConfig.freeDailyScansLimit,
            totalSuccessfulScans = totalScans,
            firstScanPaywallShown = shownFirstPaywall,
            paywallVariant = remoteConfig.paywallVariant,
            isPausedLocally = pausedUntil > System.currentTimeMillis()
        )
    }
}
