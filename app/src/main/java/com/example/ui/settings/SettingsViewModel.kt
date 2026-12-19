package com.example.ui.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.billing.BillingManager
import com.example.billing.CancelRetentionAction
import com.example.billing.SubscriptionAccessSnapshot
import com.example.billing.SubscriptionCoordinator
import com.example.data.repository.PendingScanStore
import com.example.data.repository.ZevrikRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.RoastIntensity
import com.example.workers.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: ZevrikRepository,
    private val pendingScanStore: PendingScanStore,
    private val reminderScheduler: ReminderScheduler,
    subscriptionCoordinator: SubscriptionCoordinator,
    private val billingManager: BillingManager,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    val language: StateFlow<AppLanguage> = repository.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.HINGLISH)

    val roastIntensity: StateFlow<RoastIntensity> = repository.roastIntensityFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoastIntensity.MILD)

    val remindersEnabled: StateFlow<Boolean> = repository.remindersEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val accessSnapshot: StateFlow<SubscriptionAccessSnapshot> = subscriptionCoordinator.accessFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionAccessSnapshot())

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
        }
    }

    fun setRoastIntensity(intensity: RoastIntensity) {
        viewModelScope.launch {
            repository.setRoastIntensity(intensity)
            analyticsTracker.trackRoastIntensityChanged(intensity.promptValue)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setRemindersEnabled(enabled)
            if (enabled) {
                reminderScheduler.scheduleAll()
            } else {
                reminderScheduler.cancelAll()
            }
        }
    }

    fun submitCancelAction(reason: String, action: CancelRetentionAction, activity: Activity?) {
        viewModelScope.launch {
            billingManager.handleCancelRetention(reason, action, activity)
        }
    }

    fun deleteAllData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            reminderScheduler.cancelAll()
            pendingScanStore.clear()
            repository.deleteAllUserData()
            onDeleted()
        }
    }
}
