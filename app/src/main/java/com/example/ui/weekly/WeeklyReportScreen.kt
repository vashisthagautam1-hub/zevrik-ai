package com.example.ui.weekly

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppCopy
import com.example.core.DailyMacroPoint
import com.example.core.LocalAppCopy
import com.example.core.StreakBadge
import com.example.core.StreakCalculator
import com.example.core.copyFor
import com.example.domain.model.AppLanguage
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikAmber
import com.example.ui.theme.ZevrikAmberTint
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikNavy
import com.example.ui.theme.ZevrikSurfaceElevated
import com.example.ui.theme.ZevrikSurfaceSubtle
import com.example.ui.theme.ZevrikTheme

@Composable
fun WeeklyReportScreen(
    onOpenPaywall: (triggerSource: String) -> Unit,
    bottomBar: @Composable () -> Unit,
    viewModel: WeeklyReportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val copy = LocalAppCopy.current

    WeeklyReportContent(
        state = state,
        copy = copy,
        onShareWeekly = viewModel::shareWeeklyReport,
        onShareBadge = viewModel::shareBadge,
        onExportHistory = {
            if (state.isPremium) {
                viewModel.exportHistoryCsv()
            } else {
                onOpenPaywall("weekly_export")
            }
        },
        bottomBar = bottomBar
    )
}

@Composable
fun WeeklyReportContent(
    state: WeeklyUiState,
    copy: AppCopy,
    onShareWeekly: () -> Unit,
    onShareBadge: (StreakBadge) -> Unit,
    onExportHistory: () -> Unit,
    bottomBar: @Composable () -> Unit
) {
    val report = state.report
    val streak = state.streakSummary
    val unlockedDays = streak.unlockedBadges.map { it.days }.toSet()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = bottomBar
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Text(
                        text = copy.weeklyTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Weekly Summary Card
                item {
                    ZevrikCard(cornerRadius = 26.dp, shadowElevation = 4.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (report.mealCount == 0) {
                                Text(
                                    text = copy.weeklyEmptyTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = copy.weeklyEmptyBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = copy.weeklyAvgScoreLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${report.averageFoodScore}/100",
                                            style = MaterialTheme.typography.displaySmall,
                                            color = ZevrikLimeText
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${report.mealCount} meals",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Avg ${report.averageProteinG}g P • ${report.averageFibreG}g F",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Protein & Fibre 7-day Trend Chart
                                Text(
                                    text = copy.weeklyTrendTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                MacroTrendBarChart(points = report.dailyPoints)

                                // Best Meal
                                report.bestMeal?.let { best ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = ZevrikLimeTint
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ThumbUp,
                                                contentDescription = null,
                                                tint = ZevrikLimeText
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${copy.weeklyBestMealTitle} • ${best.score}/100",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = ZevrikLimeText
                                                )
                                                Text(
                                                    text = "${best.caloriesMin}–${best.caloriesMax} kcal • ${best.protein}g P",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = ZevrikCharcoal
                                                )
                                            }
                                        }
                                    }
                                }

                                // Worst Meal (Kind Roast)
                                report.worstMeal?.let { worst ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = ZevrikSurfaceSubtle,
                                        border = BorderStroke(1.dp, ZevrikHairline)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Whatshot,
                                                contentDescription = null,
                                                tint = ZevrikAmber
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${copy.weeklyWorstMealTitle} • ${worst.score}/100",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = ZevrikCharcoal
                                                )
                                                Text(
                                                    text = report.worstMealKindRoast.orEmpty(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = onShareWeekly,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("share_weekly_report_button"),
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
                                    Text(copy.weeklyShareCta, fontWeight = FontWeight.SemiBold)
                                }

                                OutlinedButton(
                                    onClick = onExportHistory,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("export_history_csv_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, ZevrikHairline)
                                ) {
                                    Icon(
                                        imageVector = if (state.isPremium) Icons.Filled.FileDownload else Icons.Filled.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(copy.exportHistoryCta)
                                }
                            }
                        }
                    }
                }

                // Streak Badges Header
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = ZevrikLimeText
                        )
                        Text(
                            text = copy.badgesTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                items(StreakCalculator.ALL_BADGES, key = { it.days }) { badge ->
                    val unlocked = badge.days in unlockedDays
                    BadgeCard(
                        badge = badge,
                        unlocked = unlocked,
                        isHinglish = state.isHinglish,
                        copy = copy,
                        onShare = { onShareBadge(badge) }
                    )
                }

                item {
                    Text(
                        text = copy.disclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroTrendBarChart(points: List<DailyMacroPoint>) {
    val maxProtein = (points.maxOfOrNull { it.proteinG } ?: 0).coerceAtLeast(30)
    val maxFibre = (points.maxOfOrNull { it.fibreG } ?: 0).coerceAtLeast(15)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEach { pt ->
                val proteinFraction = (pt.proteinG.toFloat() / maxProtein.toFloat()).coerceIn(0.06f, 1f)
                val fibreFraction = (pt.fibreG.toFloat() / maxFibre.toFloat()).coerceIn(0.06f, 1f)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(82.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height((76 * proteinFraction).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (pt.proteinG > 0) ZevrikLime else ZevrikSurfaceElevated)
                        )
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height((76 * fibreFraction).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (pt.fibreG > 0) ZevrikNavy else ZevrikSurfaceElevated)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pt.dayLabel.take(3),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(ZevrikLime))
                Text("Protein (g)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(ZevrikNavy))
                Text("Fibre (g)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BadgeCard(
    badge: StreakBadge,
    unlocked: Boolean,
    isHinglish: Boolean,
    copy: AppCopy,
    onShare: () -> Unit
) {
    val title = if (isHinglish) badge.titleHi else badge.titleEn
    val roast = if (isHinglish) badge.specialRoastHi else badge.specialRoastEn

    ZevrikCard(
        cornerRadius = 22.dp,
        containerColor = if (unlocked) ZevrikLimeTint else MaterialTheme.colorScheme.surface,
        borderColor = if (unlocked) ZevrikLime else ZevrikHairline
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (unlocked) ZevrikLime else ZevrikSurfaceSubtle,
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (unlocked) {
                        Text(
                            text = "${badge.days}d",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ZevrikCharcoal
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (unlocked) "\"$roast\"" else "${badge.days} ${copy.badgeLockedHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (unlocked) {
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .testTag("share_badge_${badge.days}"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ZevrikLime)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.badgeShareCta)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WeeklyReportPreview() {
    ZevrikTheme {
        WeeklyReportContent(
            state = WeeklyUiState(),
            copy = copyFor(AppLanguage.HINGLISH),
            onShareWeekly = {},
            onShareBadge = {},
            onExportHistory = {},
            bottomBar = {}
        )
    }
}
