package com.example.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AppCopy
import com.example.core.LocalAppCopy
import com.example.core.copyFor
import com.example.domain.model.ActivityLevel
import com.example.domain.model.AppLanguage
import com.example.domain.model.DietType
import com.example.domain.model.UserGoal
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikSurfaceSubtle
import com.example.ui.theme.ZevrikTheme

@Composable
fun OnboardingScreen(
    onOnboardingComplete: (showPaywallAfterOnboarding: Boolean) -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val copy = LocalAppCopy.current

    OnboardingContent(
        state = state,
        copy = copy,
        onSelectGoal = viewModel::selectGoal,
        onSelectDiet = viewModel::selectDiet,
        onToggleOptionalStats = viewModel::toggleOptionalStats,
        onAgeChange = viewModel::updateAge,
        onHeightChange = viewModel::updateHeight,
        onWeightChange = viewModel::updateWeight,
        onSelectActivity = viewModel::selectActivity,
        onToggleLanguage = { viewModel.toggleLanguage(copy.language) },
        onSkipToScan = { viewModel.completeOnboarding(skipOptionalStats = true, onDone = onOnboardingComplete) },
        onStartScanning = { viewModel.completeOnboarding(skipOptionalStats = false, onDone = onOnboardingComplete) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingContent(
    state: OnboardingUiState,
    copy: AppCopy,
    onSelectGoal: (UserGoal) -> Unit,
    onSelectDiet: (DietType) -> Unit,
    onToggleOptionalStats: () -> Unit,
    onAgeChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
    onSelectActivity: (ActivityLevel) -> Unit,
    onToggleLanguage: () -> Unit,
    onSkipToScan: () -> Unit,
    onStartScanning: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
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
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Clean Apple-style Brand Header + Language Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_zevrik_logo),
                            contentDescription = "Zevrik AI Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = "Zevrik AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("onboarding_language_toggle"),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ZevrikHairline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = ZevrikCharcoal
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (copy.language == AppLanguage.HINGLISH) "Hinglish" else "English",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Editorial Hero Card (Clean photo + crisp white caption footer, zero dark clutter)
                ZevrikCard(cornerRadius = 26.dp, shadowElevation = 4.dp) {
                    Image(
                        painter = painterResource(id = R.drawable.img_onboarding_thali_1797600412665),
                        contentDescription = copy.brandTagline,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = copy.onboardingTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = copy.onboardingSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Goal section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = copy.goalSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val goals = UserGoal.entries
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        goals.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { goal ->
                                    val selected = state.goal == goal
                                    Surface(
                                        onClick = { onSelectGoal(goal) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("goal_option_${goal.key}"),
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (selected) ZevrikLimeTint else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) ZevrikLime else ZevrikHairline
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 15.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.Bolt,
                                                contentDescription = null,
                                                tint = if (selected) ZevrikLimeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = copy.goalLabel(goal),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ZevrikCharcoal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Diet Type section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = copy.dietSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DietType.entries.forEach { diet ->
                            val selected = state.dietType == diet
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDiet(diet) },
                                label = {
                                    Text(
                                        text = copy.dietLabel(diet),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Restaurant,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    selectedContainerColor = ZevrikLimeTint,
                                    selectedLabelColor = ZevrikLimeText,
                                    selectedLeadingIconColor = ZevrikLimeText
                                ),
                                modifier = Modifier.testTag("diet_chip_${diet.key}")
                            )
                        }
                    }
                }

                // Optional stats expandable card
                ZevrikCard(cornerRadius = 22.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = onToggleOptionalStats,
                            color = Color.Transparent,
                            modifier = Modifier.testTag("toggle_optional_stats")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = copy.statsSectionTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = copy.statsOptionalHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (state.showOptionalStats) {
                                        Icons.Filled.ExpandLess
                                    } else {
                                        Icons.Filled.ExpandMore
                                    },
                                    contentDescription = copy.statsSectionTitle,
                                    tint = ZevrikCharcoal
                                )
                            }
                        }

                        AnimatedVisibility(visible = state.showOptionalStats) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = state.ageInput,
                                        onValueChange = onAgeChange,
                                        label = { Text(copy.ageLabel) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = state.heightInput,
                                        onValueChange = onHeightChange,
                                        label = { Text(copy.heightLabel) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = state.weightInput,
                                        onValueChange = onWeightChange,
                                        label = { Text(copy.weightLabel) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(
                                    text = copy.activityLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ActivityLevel.entries.forEach { level ->
                                        FilterChip(
                                            selected = state.activityLevel == level,
                                            onClick = { onSelectActivity(level) },
                                            label = { Text(copy.activityLabelText(level)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ZevrikLimeTint,
                                                selectedLabelColor = ZevrikLimeText
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily calorie reference preview pill
                ZevrikCard(
                    cornerRadius = 22.dp,
                    containerColor = ZevrikSurfaceSubtle,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = copy.dailyTargetPreviewTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = copy.disclaimer,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "~${state.estimatedCalories} kcal",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = ZevrikLimeText
                        )
                    }
                }

                // Primary CTA + quick Skip CTA (One-handed bottom thumb zone)
                Button(
                    onClick = onStartScanning,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_scanning_button"),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZevrikCharcoal,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = copy.startScanningCta,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null
                    )
                }

                TextButton(
                    onClick = onSkipToScan,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("skip_onboarding_button")
                ) {
                    Text(
                        text = copy.skipStatsCta,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPreview() {
    ZevrikTheme {
        OnboardingContent(
            state = OnboardingUiState(showOptionalStats = true),
            copy = copyFor(AppLanguage.HINGLISH),
            onSelectGoal = {},
            onSelectDiet = {},
            onToggleOptionalStats = {},
            onAgeChange = {},
            onHeightChange = {},
            onWeightChange = {},
            onSelectActivity = {},
            onToggleLanguage = {},
            onSkipToScan = {},
            onStartScanning = {}
        )
    }
}
