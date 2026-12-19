package com.example.ui.paywall

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.billing.BillingManager
import com.example.billing.BillingState
import com.example.billing.CancelRetentionAction
import com.example.billing.PurchaseOutcome
import com.example.billing.RemoteBillingConfig
import com.example.billing.RemoteConfigManager
import com.example.billing.RestoreOutcome
import com.example.billing.SubscriptionAccessSnapshot
import com.example.billing.SubscriptionCoordinator
import com.example.billing.SubscriptionPlanId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PaywallUiState(
    val selectedPlan: SubscriptionPlanId = SubscriptionPlanId.ANNUAL,
    val remindBeforeBilling: Boolean = true,
    val remoteConfig: RemoteBillingConfig = RemoteBillingConfig(),
    val billingState: BillingState = BillingState(),
    val access: SubscriptionAccessSnapshot = SubscriptionAccessSnapshot(),
    val isRestoring: Boolean = false
)

sealed interface PaywallEvent {
    data object DismissWithSuccess : PaywallEvent
    data class Message(val text: String) : PaywallEvent
}

@HiltViewModel
class PaywallViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val billingManager: BillingManager,
    remoteConfigManager: RemoteConfigManager,
    subscriptionCoordinator: SubscriptionCoordinator,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    private val triggerSource: String = savedStateHandle["triggerSource"] ?: "manual"

    private val _selectedPlan = MutableStateFlow(SubscriptionPlanId.ANNUAL)
    private val _remindBeforeBilling = MutableStateFlow(true)
    private val _isRestoring = MutableStateFlow(false)

    private val _events = MutableSharedFlow<PaywallEvent>()
    val events: SharedFlow<PaywallEvent> = _events.asSharedFlow()

    val uiState: StateFlow<PaywallUiState> = combine(
        _selectedPlan,
        _remindBeforeBilling,
        remoteConfigManager.config,
        billingManager.state,
        combine(subscriptionCoordinator.accessFlow, _isRestoring) { access, restoring ->
            access to restoring
        }
    ) { plan, remind, config, billing, pair ->
        PaywallUiState(
            selectedPlan = plan,
            remindBeforeBilling = remind,
            remoteConfig = config,
            billingState = billing,
            access = pair.first,
            isRestoring = pair.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PaywallUiState()
    )

    init {
        billingManager.refreshOfferings()
        val variant = remoteConfigManager.config.value.paywallVariant.key
        analyticsTracker.trackPaywallViewed(variant = variant, triggerSource = triggerSource)
    }

    fun selectPlan(plan: SubscriptionPlanId) {
        _selectedPlan.value = plan
    }

    fun setRemindBeforeBilling(enabled: Boolean) {
        _remindBeforeBilling.value = enabled
    }

    fun startTrialOrPurchase(activity: Activity?, isHinglish: Boolean) {
        if (activity == null) return
        val current = uiState.value
        viewModelScope.launch {
            val outcome = billingManager.purchasePlan(
                activity = activity,
                plan = current.selectedPlan,
                variant = current.remoteConfig.paywallVariant,
                scheduleTrialReminder = current.remindBeforeBilling
            )
            when (outcome) {
                is PurchaseOutcome.Success -> _events.emit(PaywallEvent.DismissWithSuccess)
                is PurchaseOutcome.Cancelled -> Unit
                is PurchaseOutcome.RevenueCatNotConfigured -> {
                    val msg = if (isHinglish) {
                        "RevenueCat Google API Key missing hai. AI Studio Secrets panel mein REVENUECAT_GOOGLE_API_KEY add karo."
                    } else {
                        "RevenueCat key not configured. Add REVENUECAT_GOOGLE_API_KEY in the AI Studio Secrets panel."
                    }
                    _events.emit(PaywallEvent.Message(msg))
                }
                is PurchaseOutcome.Failed -> {
                    _events.emit(PaywallEvent.Message(outcome.message))
                }
            }
        }
    }

    fun restorePurchases(isHinglish: Boolean) {
        if (_isRestoring.value) return
        _isRestoring.value = true
        viewModelScope.launch {
            try {
                when (val outcome = billingManager.restorePurchases()) {
                    is RestoreOutcome.Restored -> {
                        if (outcome.active) {
                            _events.emit(PaywallEvent.DismissWithSuccess)
                        } else {
                            val msg = if (isHinglish) {
                                "Koi active Google Play subscription nahi mili."
                            } else {
                                "No active Google Play subscription found to restore."
                            }
                            _events.emit(PaywallEvent.Message(msg))
                        }
                    }
                    is RestoreOutcome.RevenueCatNotConfigured -> {
                        val msg = if (isHinglish) {
                            "Restore karne ke liye REVENUECAT_GOOGLE_API_KEY Secrets panel mein set karo."
                        } else {
                            "Add REVENUECAT_GOOGLE_API_KEY in Secrets panel to restore Play Billing purchases."
                        }
                        _events.emit(PaywallEvent.Message(msg))
                    }
                    is RestoreOutcome.Failed -> {
                        _events.emit(PaywallEvent.Message(outcome.message))
                    }
                }
            } finally {
                _isRestoring.value = false
            }
        }
    }

    fun submitCancelAction(
        reason: String,
        action: CancelRetentionAction,
        activity: Activity?,
        isHinglish: Boolean
    ) {
        viewModelScope.launch {
            billingManager.handleCancelRetention(reason, action, activity)
            if (action == CancelRetentionAction.PAUSE_ONE_MONTH) {
                val msg = if (isHinglish) {
                    "1-month pause request noted — Play Store subscription settings khul gayi hai."
                } else {
                    "Pause preference saved — opened Google Play subscriptions to pause billing."
                }
                _events.emit(PaywallEvent.Message(msg))
            }
        }
    }
}
