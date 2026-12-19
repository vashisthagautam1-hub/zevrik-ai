package com.example.ui.settings

import android.app.Activity
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.billing.CancelRetentionAction
import com.example.billing.SubscriptionAccessSnapshot
import com.example.core.AppCopy
import com.example.core.LocalAppCopy
import com.example.core.copyFor
import com.example.domain.model.AppLanguage
import com.example.domain.model.RoastIntensity
import com.example.ui.components.ZevrikCard
import com.example.ui.paywall.CancelSubscriptionSheet
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikCoral
import com.example.ui.theme.ZevrikCoralTint
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikTheme

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenReferral: () -> Unit,
    onOpenPaywall: (triggerSource: String) -> Unit,
    onDataDeleted: () -> Unit,
    onOpenAccuracyHarness: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val intensity by viewModel.roastIntensity.collectAsStateWithLifecycle()
    val remindersEnabled by viewModel.remindersEnabled.collectAsStateWithLifecycle()
    val access by viewModel.accessSnapshot.collectAsStateWithLifecycle()
    val copy = LocalAppCopy.current
    val activity = LocalContext.current as? Activity

    SettingsContent(
        copy = copy,
        selectedLanguage = language,
        selectedIntensity = intensity,
        remindersEnabled = remindersEnabled,
        access = access,
        onBack = onBack,
        onSelectLanguage = viewModel::setLanguage,
        onSelectIntensity = viewModel::setRoastIntensity,
        onToggleReminders = viewModel::setRemindersEnabled,
        onEditProfile = onEditProfile,
        onOpenReferral = onOpenReferral,
        onOpenPaywall = onOpenPaywall,
        onCancelAction = { reason, action -> viewModel.submitCancelAction(reason, action, activity) },
        onDeleteAllData = { viewModel.deleteAllData(onDataDeleted) },
        onOpenAccuracyHarness = onOpenAccuracyHarness
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsContent(
    copy: AppCopy,
    selectedLanguage: AppLanguage,
    selectedIntensity: RoastIntensity,
    remindersEnabled: Boolean,
    access: SubscriptionAccessSnapshot,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectIntensity: (RoastIntensity) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onOpenReferral: () -> Unit,
    onOpenPaywall: (triggerSource: String) -> Unit,
    onCancelAction: (reason: String, action: CancelRetentionAction) -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenAccuracyHarness: (() -> Unit)? = null
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCancelSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = copy.settingsTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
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
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Zevrik Pro / Manage Subscription Card
                ZevrikCard(
                    cornerRadius = 24.dp,
                    containerColor = if (access.isPremium) ZevrikLimeTint else MaterialTheme.colorScheme.surface,
                    borderColor = if (access.isPremium) ZevrikLime else ZevrikHairline
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = if (access.isPremium) ZevrikLimeText else ZevrikCharcoal
                            )
                            Text(
                                text = if (access.isPremium) copy.paywallPremiumActiveLabel else copy.paywallTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (access.isPremium) ZevrikLimeText else ZevrikCharcoal
                            )
                        }
                        if (!access.isPremium) {
                            Button(
                                onClick = { onOpenPaywall("settings") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_upgrade_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZevrikCharcoal,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(copy.paywallUpgradeCta, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = { showCancelSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_manage_subscription_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ZevrikHairline)
                        ) {
                            Text(copy.paywallCancelLink)
                        }
                    }
                }

                // Language toggle
                ZevrikCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = null,
                                tint = ZevrikCharcoal
                            )
                            Text(
                                text = copy.languageToggleTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = copy.languageToggleSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = selectedLanguage == AppLanguage.HINGLISH,
                                onClick = { onSelectLanguage(AppLanguage.HINGLISH) },
                                label = { Text("Hinglish") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ZevrikLimeTint,
                                    selectedLabelColor = ZevrikLimeText
                                ),
                                modifier = Modifier.testTag("language_hinglish")
                            )
                            FilterChip(
                                selected = selectedLanguage == AppLanguage.ENGLISH,
                                onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                                label = { Text("English") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ZevrikLimeTint,
                                    selectedLabelColor = ZevrikLimeText
                                ),
                                modifier = Modifier.testTag("language_english")
                            )
                        }
                    }
                }

                // Meal Reminders Toggle
                ZevrikCard(cornerRadius = 24.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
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
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = ZevrikLimeText
                                )
                                Text(
                                    text = copy.remindersSettingTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = copy.remindersSettingBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = remindersEnabled,
                            onCheckedChange = onToggleReminders,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ZevrikLime,
                                uncheckedBorderColor = ZevrikHairline
                            ),
                            modifier = Modifier.testTag("reminders_toggle")
                        )
                    }
                }

                // Roast Intensity
                ZevrikCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Whatshot,
                                contentDescription = null,
                                tint = ZevrikCharcoal
                            )
                            Text(
                                text = copy.roastIntensityTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RoastIntensity.entries.forEach { level ->
                                FilterChip(
                                    selected = selectedIntensity == level,
                                    onClick = { onSelectIntensity(level) },
                                    label = { Text(copy.roastLabel(level)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ZevrikLimeTint,
                                        selectedLabelColor = ZevrikLimeText
                                    ),
                                    modifier = Modifier.testTag("roast_intensity_${level.promptValue}")
                                )
                            }
                        }
                        Text(
                            text = copy.roastDescription(selectedIntensity),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZevrikLimeText
                        )
                    }
                }

                // Invite Friends (7 Days Free)
                Button(
                    onClick = onOpenReferral,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_referral_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZevrikLimeTint,
                        contentColor = ZevrikCharcoal
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.CardGiftcard,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = ZevrikLimeText
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = copy.referralOpenCta, fontWeight = FontWeight.SemiBold)
                }

                // Update Goal & Profile
                OutlinedButton(
                    onClick = onEditProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("edit_profile_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ZevrikHairline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = copy.editProfileCta)
                }

                // Privacy & Photo Handling
                ZevrikCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PrivacyTip,
                                contentDescription = null,
                                tint = ZevrikLimeText
                            )
                            Text(
                                text = copy.privacyTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = copy.privacyExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_data_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZevrikCoralTint,
                                contentColor = ZevrikCoral
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = copy.deleteMyDataCta, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (BuildConfig.DEBUG && onOpenAccuracyHarness != null) {
                    ZevrikCard(cornerRadius = 24.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BugReport,
                                    contentDescription = null,
                                    tint = ZevrikCharcoal
                                )
                                Text(
                                    text = "Debug: AI Accuracy Harness",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "Run Gemini Vision batch benchmarks against labeled meal photos and ground-truth CSV.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenAccuracyHarness,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_accuracy_harness_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, ZevrikHairline)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BugReport,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Open Accuracy Harness",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(copy.deleteConfirmTitle) },
            text = { Text(copy.deleteConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAllData()
                    },
                    modifier = Modifier.testTag("confirm_delete_data_button")
                ) {
                    Text(
                        text = copy.deleteConfirmButton,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(copy.cancelCta)
                }
            }
        )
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

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    ZevrikTheme {
        SettingsContent(
            copy = copyFor(AppLanguage.HINGLISH),
            selectedLanguage = AppLanguage.HINGLISH,
            selectedIntensity = RoastIntensity.MILD,
            remindersEnabled = true,
            access = SubscriptionAccessSnapshot(),
            onBack = {},
            onSelectLanguage = {},
            onSelectIntensity = {},
            onToggleReminders = {},
            onEditProfile = {},
            onOpenReferral = {},
            onOpenPaywall = {},
            onCancelAction = { _, _ -> },
            onDeleteAllData = {},
            onOpenAccuracyHarness = {}
        )
    }
}
