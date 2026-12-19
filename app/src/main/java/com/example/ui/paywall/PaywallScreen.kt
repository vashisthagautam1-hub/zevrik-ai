package com.example.ui.paywall

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.billing.CancelRetentionAction
import com.example.billing.SubscriptionPlanId
import com.example.core.AppCopy
import com.example.core.LocalAppCopy
import com.example.core.copyFor
import com.example.domain.model.AppLanguage
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikTheme

@Composable
fun PaywallScreen(
    onDismiss: () -> Unit,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val copy = LocalAppCopy.current
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    val isHinglish = copy.language == AppLanguage.HINGLISH

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PaywallEvent.DismissWithSuccess -> onDismiss()
                is PaywallEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    PaywallContent(
        state = state,
        copy = copy,
        snackbarHostState = snackbarHostState,
        onDismiss = onDismiss,
        onSelectPlan = viewModel::selectPlan,
        onToggleReminder = viewModel::setRemindBeforeBilling,
        onStartTrial = { viewModel.startTrialOrPurchase(activity, isHinglish) },
        onRestore = { viewModel.restorePurchases(isHinglish) },
        onCancelAction = { reason, action ->
            viewModel.submitCancelAction(reason, action, activity, isHinglish)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallContent(
    state: PaywallUiState,
    copy: AppCopy,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    onSelectPlan: (SubscriptionPlanId) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onStartTrial: () -> Unit,
    onRestore: () -> Unit,
    onCancelAction: (reason: String, action: CancelRetentionAction) -> Unit
) {
    var showCancelSheet by remember { mutableStateOf(false) }
    val isHinglish = copy.language == AppLanguage.HINGLISH
    val cfg = state.remoteConfig

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("paywall_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onRestore,
                        enabled = !state.isRestoring,
                        modifier = Modifier.testTag("restore_purchases_button")
                    ) {
                        Text(copy.paywallRestoreCta)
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
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_zevrik_logo),
                    contentDescription = "Zevrik AI",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                )

                Text(
                    text = copy.paywallTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = copy.paywallSubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Feature Comparison Card
                ZevrikCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProBenefitRow(
                            text = if (isHinglish) "Unlimited daily plate scans (Free: 3/day)" else "Unlimited daily meal scans (Free: 3/day)"
                        )
                        ProBenefitRow(
                            text = if (isHinglish) "Detailed dish carbs & fat breakdown" else "Detailed per-dish carbs & fat breakdown"
                        )
                        ProBenefitRow(
                            text = if (isHinglish) "Weekly macro insights & clean Roast Cards" else "Weekly nutrition insights & clean Roast Cards"
                        )
                        ProBenefitRow(
                            text = if (isHinglish) "One-tap CSV meal history export" else "Full CSV meal history export"
                        )
                    }
                }

                // Plans (Annual highlighted default)
                val monthlyPkgPrice = state.billingState.packagesByPlan[SubscriptionPlanId.MONTHLY]?.product?.price?.formatted
                    ?: "₹${cfg.priceMonthlyInr}/mo"
                val annualPkgPrice = state.billingState.packagesByPlan[SubscriptionPlanId.ANNUAL]?.product?.price?.formatted
                    ?: "₹${cfg.priceAnnualInr}/yr"
                val studentPkgPrice = state.billingState.packagesByPlan[SubscriptionPlanId.STUDENT_ANNUAL]?.product?.price?.formatted
                    ?: "₹${cfg.priceStudentAnnualInr}/yr"

                PlanOptionCard(
                    title = copy.paywallAnnualLabel,
                    priceLabel = annualPkgPrice,
                    subline = "About ₹${cfg.annualMonthlyEquivalentInr}/month • Save ${cfg.annualSavingsPercent}%",
                    badgeText = copy.paywallBestValueBadge,
                    selected = state.selectedPlan == SubscriptionPlanId.ANNUAL,
                    onClick = { onSelectPlan(SubscriptionPlanId.ANNUAL) },
                    testTag = "plan_annual"
                )

                PlanOptionCard(
                    title = copy.paywallMonthlyLabel,
                    priceLabel = monthlyPkgPrice,
                    subline = if (isHinglish) "Har mahine flexible billing" else "Flexible monthly billing",
                    badgeText = null,
                    selected = state.selectedPlan == SubscriptionPlanId.MONTHLY,
                    onClick = { onSelectPlan(SubscriptionPlanId.MONTHLY) },
                    testTag = "plan_monthly"
                )

                PlanOptionCard(
                    title = copy.paywallStudentLabel,
                    priceLabel = studentPkgPrice,
                    subline = if (isHinglish) "Students ke liye special annual plan" else "Special discounted annual student tier",
                    badgeText = null,
                    leadingIcon = Icons.Filled.School,
                    selected = state.selectedPlan == SubscriptionPlanId.STUDENT_ANNUAL,
                    onClick = { onSelectPlan(SubscriptionPlanId.STUDENT_ANNUAL) },
                    testTag = "plan_student"
                )

                // Reminder before billing toggle
                ZevrikCard(
                    cornerRadius = 18.dp,
                    onClick = { onToggleReminder(!state.remindBeforeBilling) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = ZevrikLimeText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = copy.paywallReminderToggle,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = state.remindBeforeBilling,
                            onCheckedChange = onToggleReminder,
                            colors = CheckboxDefaults.colors(
                                checkedColor = ZevrikCharcoal,
                                checkmarkColor = Color.White
                            )
                        )
                    }
                }

                // Trial CTA
                Button(
                    onClick = onStartTrial,
                    enabled = !state.billingState.isPurchasing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_trial_button"),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZevrikCharcoal,
                        contentColor = Color.White
                    )
                ) {
                    if (state.billingState.isPurchasing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = copy.paywallStartTrialCta, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Clear trial terms + UPI note + Manage/Cancel flow
                Text(
                    text = copy.paywallTrialTerms,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = ZevrikLimeText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = copy.paywallUpiNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = ZevrikLimeText
                    )
                }

                TextButton(
                    onClick = { showCancelSheet = true },
                    modifier = Modifier.testTag("open_cancel_flow_button")
                ) {
                    Text(
                        text = copy.paywallCancelLink,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showCancelSheet) {
        CancelSubscriptionSheet(
            copy = copy,
            onDismiss = { showCancelSheet = false },
            onSelectAction = { reason, action ->
                showCancelSheet = false
                onCancelAction(reason, action)
            }
        )
    }
}

@Composable
private fun ProBenefitRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = ZevrikLimeText,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    priceLabel: String,
    subline: String,
    badgeText: String?,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    ZevrikCard(
        onClick = onClick,
        cornerRadius = 22.dp,
        containerColor = if (selected) ZevrikLimeTint else MaterialTheme.colorScheme.surface,
        borderColor = if (selected) ZevrikLime else ZevrikHairline,
        borderWidth = if (selected) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = ZevrikCharcoal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ZevrikCharcoal
                    )
                    if (badgeText != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ZevrikCharcoal
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subline,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) ZevrikLimeText else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = priceLabel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ZevrikCharcoal
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CancelSubscriptionSheet(
    copy: AppCopy,
    onDismiss: () -> Unit,
    onSelectAction: (reason: String, action: CancelRetentionAction) -> Unit
) {
    val isHinglish = copy.language == AppLanguage.HINGLISH
    val reasons = if (isHinglish) {
        listOf("Thoda mehenga laga", "Zyada scan nahi kar raha", "Break lena hai", "Other")
    } else {
        listOf("Too expensive", "Not scanning enough", "Taking a break", "Other")
    }
    var selectedReason by remember { mutableStateOf(reasons.first()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = copy.cancelFlowTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = copy.cancelFlowSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                reasons.forEach { reason ->
                    FilterChip(
                        selected = selectedReason == reason,
                        onClick = { selectedReason = reason },
                        label = { Text(reason) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ZevrikLimeTint,
                            selectedLabelColor = ZevrikLimeText
                        )
                    )
                }
            }

            Button(
                onClick = { onSelectAction(selectedReason, CancelRetentionAction.PAUSE_ONE_MONTH) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_pause_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZevrikCharcoal,
                    contentColor = Color.White
                )
            ) {
                Text(copy.cancelPauseCta, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { onSelectAction(selectedReason, CancelRetentionAction.SWITCH_TO_ANNUAL) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_switch_annual_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ZevrikHairline)
            ) {
                Text(copy.cancelSwitchAnnualCta)
            }

            TextButton(
                onClick = { onSelectAction(selectedReason, CancelRetentionAction.PROCEED_TO_PLAY_CANCEL) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cancel_confirm_play_button")
            ) {
                Text(
                    text = copy.cancelConfirmPlayCta,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PaywallPreview() {
    ZevrikTheme {
        PaywallContent(
            state = PaywallUiState(),
            copy = copyFor(AppLanguage.HINGLISH),
            snackbarHostState = SnackbarHostState(),
            onDismiss = {},
            onSelectPlan = {},
            onToggleReminder = {},
            onStartTrial = {},
            onRestore = {},
            onCancelAction = { _, _ -> }
        )
    }
}
