package com.example.ui.referral

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.core.ReferralApplyResult
import com.example.core.ReferralPolicy
import com.example.core.ReferralState
import com.example.core.RoastShareHelper
import com.example.data.repository.ZevrikRepository
import com.example.domain.model.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReferralViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ZevrikRepository,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    val referralState: StateFlow<ReferralState> = repository.referralStateFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReferralState(
                myInviteCode = "ZEV-LOADING",
                myInviteLink = ReferralPolicy.buildInviteLink("ZEV-LOADING")
            )
        )

    private val _friendCodeInput = MutableStateFlow("")
    val friendCodeInput: StateFlow<String> = _friendCodeInput.asStateFlow()

    private val _applyFeedback = MutableStateFlow<ReferralApplyResult?>(null)
    val applyFeedback: StateFlow<ReferralApplyResult?> = _applyFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInviteCode()
        }
    }

    fun updateFriendCodeInput(value: String) {
        _friendCodeInput.value = value.uppercase().take(12)
        _applyFeedback.value = null
    }

    fun applyFriendCode() {
        val code = _friendCodeInput.value
        viewModelScope.launch {
            val result = repository.applyFriendReferralCode(code)
            _applyFeedback.value = result
            analyticsTracker.trackReferralCodeApplied(result == ReferralApplyResult.APPLIED)
        }
    }

    fun shareInvite() {
        val state = referralState.value
        viewModelScope.launch {
            val isHinglish = repository.languageFlow.first() == AppLanguage.HINGLISH
            analyticsTracker.trackReferralInviteShared()
            RoastShareHelper.shareInviteLink(
                context = context,
                inviteCode = state.myInviteCode,
                inviteLink = state.myInviteLink,
                isHinglish = isHinglish
            )
        }
    }
}
