package com.example.ui.referral

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppCopy
import com.example.core.LocalAppCopy
import com.example.core.ReferralApplyResult
import com.example.core.ReferralPolicy
import com.example.core.ReferralState
import com.example.core.copyFor
import com.example.domain.model.AppLanguage
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikSurfaceElevated
import com.example.ui.theme.ZevrikSurfaceSubtle
import com.example.ui.theme.ZevrikTheme
import kotlinx.coroutines.launch

@Composable
fun ReferralScreen(
    onBack: () -> Unit,
    viewModel: ReferralViewModel = hiltViewModel()
) {
    val state by viewModel.referralState.collectAsStateWithLifecycle()
    val friendCodeInput by viewModel.friendCodeInput.collectAsStateWithLifecycle()
    val applyFeedback by viewModel.applyFeedback.collectAsStateWithLifecycle()
    val copy = LocalAppCopy.current

    ReferralContent(
        state = state,
        friendCodeInput = friendCodeInput,
        applyFeedback = applyFeedback,
        copy = copy,
        onBack = onBack,
        onFriendCodeChange = viewModel::updateFriendCodeInput,
        onApplyCode = viewModel::applyFriendCode,
        onShareInvite = viewModel::shareInvite
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReferralContent(
    state: ReferralState,
    friendCodeInput: String,
    applyFeedback: ReferralApplyResult?,
    copy: AppCopy,
    onBack: () -> Unit,
    onFriendCodeChange: (String) -> Unit,
    onApplyCode: () -> Unit,
    onShareInvite: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(copy.referralTitle, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Hero Invite Card
                ZevrikCard(
                    cornerRadius = 26.dp,
                    containerColor = ZevrikLimeTint,
                    borderColor = ZevrikLime.copy(alpha = 0.7f),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = null,
                                tint = ZevrikLimeText
                            )
                            Text(
                                text = copy.referralTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = ZevrikCharcoal
                            )
                        }

                        Text(
                            text = copy.referralSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZevrikCharcoal.copy(alpha = 0.85f)
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ZevrikHairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = copy.referralYourCodeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = state.myInviteCode,
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ZevrikCharcoal
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.myInviteCode))
                                        scope.launch {
                                            snackbarHostState.showSnackbar(copy.referralCopiedNotice)
                                        }
                                    },
                                    modifier = Modifier.testTag("copy_invite_code_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ZevrikHairline)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(copy.referralCopyCodeCta)
                                }
                            }
                        }

                        Button(
                            onClick = onShareInvite,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("share_invite_link_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZevrikCharcoal,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(copy.referralShareInviteCta, fontWeight = FontWeight.SemiBold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${copy.referralCapLabel}: ${state.successfulInvitesCount}/${state.maxRewardsCap}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZevrikCharcoal
                            )
                            Text(
                                text = "${state.totalPremiumDaysEarned} days earned",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ZevrikLimeText
                            )
                        }
                    }
                }

                // Apply Friend Code / 3-Scan Progress
                ZevrikCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.appliedFriendCode.isNullOrBlank()) {
                            Text(
                                text = copy.referralApplyTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = friendCodeInput,
                                onValueChange = onFriendCodeChange,
                                placeholder = { Text(copy.referralCodeHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("friend_code_input")
                            )
                            if (applyFeedback != null && applyFeedback != ReferralApplyResult.APPLIED) {
                                val errorMsg = when (applyFeedback) {
                                    ReferralApplyResult.INVALID_FORMAT ->
                                        if (copy.language == AppLanguage.HINGLISH) {
                                            "Valid code dalo (jaise ZEV-7K4M9P)."
                                        } else {
                                            "Please enter a valid code (e.g. ZEV-7K4M9P)."
                                        }
                                    ReferralApplyResult.SELF_CODE_NOT_ALLOWED ->
                                        if (copy.language == AppLanguage.HINGLISH) {
                                            "Apna khud ka code apply nahi kar sakte!"
                                        } else {
                                            "You cannot apply your own invite code."
                                        }
                                    else -> ""
                                }
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = onApplyCode,
                                enabled = friendCodeInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("apply_friend_code_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZevrikCharcoal,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(copy.referralApplyCta, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = ZevrikLimeText
                                )
                                Text(
                                    text = "Code applied: ${state.appliedFriendCode}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZevrikLimeText
                                )
                            }

                            val progress = (
                                state.scansCompletedSinceReferral.toFloat() /
                                    ReferralPolicy.SCANS_REQUIRED_FOR_REWARD
                                ).coerceIn(0f, 1f)

                            Text(
                                text = if (state.friendRewardUnlocked) {
                                    copy.referralUnlockedLabel
                                } else {
                                    "${copy.referralProgressLabel}: ${state.scansCompletedSinceReferral}/${ReferralPolicy.SCANS_REQUIRED_FOR_REWARD}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = ZevrikLime,
                                trackColor = ZevrikSurfaceElevated
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReferralPreview() {
    ZevrikTheme {
        ReferralContent(
            state = ReferralState(
                myInviteCode = "ZEV-7K4M9P",
                myInviteLink = "https://zevrik.app/i/ZEV-7K4M9P",
                appliedFriendCode = "ZEV-9A2B3C",
                scansCompletedSinceReferral = 2
            ),
            friendCodeInput = "",
            applyFeedback = null,
            copy = copyFor(AppLanguage.HINGLISH),
            onBack = {},
            onFriendCodeChange = {},
            onApplyCode = {},
            onShareInvite = {}
        )
    }
}
