package com.example.debug

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikAmber
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikCoral
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikSurfaceElevated
import com.example.ui.theme.ZevrikSurfaceSubtle
import com.example.ui.theme.ZevrikTheme
import kotlin.math.roundToInt

@Composable
fun AccuracyHarnessScreen(
    onBack: () -> Unit,
    viewModel: AccuracyHarnessViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onFolderSelected(uri)
        }
    }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onCsvSelected(uri)
        }
    }

    AccuracyHarnessContent(
        state = state,
        onBack = onBack,
        onPickFolder = { folderPicker.launch(null) },
        onPickCsv = { csvPicker.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*")) },
        onRun = viewModel::runBenchmark,
        onStop = viewModel::stopBenchmark,
        onExportCsv = viewModel::exportCsvReport
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccuracyHarnessContent(
    state: AccuracyHarnessUiState,
    onBack: () -> Unit,
    onPickFolder: () -> Unit,
    onPickCsv: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onExportCsv: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BugReport,
                            contentDescription = null,
                            tint = ZevrikLimeText
                        )
                        Text(
                            text = "Debug Accuracy Harness",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    ZevrikCard(cornerRadius = 22.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Load meal folder + ground-truth CSV",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "CSV columns: filename,calories (or filename,calories_min,calories_max,dish_label). Target: ≥80% inside AI calorie range.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPickFolder,
                                    enabled = !state.isRunning,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("harness_pick_folder"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ZevrikHairline)
                                ) {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(state.folderLabel ?: "Pick Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    onClick = onPickCsv,
                                    enabled = !state.isRunning,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("harness_pick_csv"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ZevrikHairline)
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(state.csvLabel ?: "Pick CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            Text(
                                text = "Matched photos ready: ${state.matchedCount}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (state.matchedCount > 0) ZevrikLimeText else MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (state.errorMessage != null) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (state.isRunning) {
                                val progress = if (state.totalToProcess > 0) {
                                    state.processedCount.toFloat() / state.totalToProcess.toFloat()
                                } else {
                                    0f
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = ZevrikLime,
                                    trackColor = ZevrikSurfaceElevated
                                )
                                Text(
                                    text = "Evaluating ${state.processedCount} / ${state.totalToProcess} meals...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZevrikCharcoal
                                )
                                Button(
                                    onClick = onStop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ZevrikCoral),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Stop Run")
                                }
                            } else {
                                Button(
                                    onClick = onRun,
                                    enabled = state.matchedCount > 0,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("harness_run_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ZevrikCharcoal,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Run Accuracy Benchmark", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                val summary = state.summary
                if (summary != null) {
                    item {
                        ZevrikCard(
                            cornerRadius = 22.dp,
                            borderColor = if (summary.meetsEightyPercentTarget) ZevrikLime else ZevrikAmber,
                            borderWidth = 1.5.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Benchmark Metrics", style = MaterialTheme.typography.titleMedium)
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (summary.meetsEightyPercentTarget) ZevrikLimeTint else Color(0xFFFEF3C7)
                                    ) {
                                        Text(
                                            text = if (summary.meetsEightyPercentTarget) "TARGET ≥80% PASS" else "BELOW 80% TARGET",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (summary.meetsEightyPercentTarget) ZevrikLimeText else ZevrikAmber,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MetricBox(
                                        label = "Inside Range",
                                        value = "${summary.percentInsideRange.roundToInt()}%",
                                        accent = if (summary.meetsEightyPercentTarget) ZevrikLimeText else ZevrikAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricBox(
                                        label = "MAE (kcal)",
                                        value = "${summary.meanAbsoluteErrorKcal.roundToInt()}",
                                        accent = ZevrikCharcoal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricBox(
                                        label = "Evaluated",
                                        value = "${summary.successfulPredictions}/${summary.totalEvaluated}",
                                        accent = ZevrikCharcoal,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                OutlinedButton(
                                    onClick = onExportCsv,
                                    enabled = !state.isRunning,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("harness_export_csv_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, ZevrikHairline)
                                ) {
                                    Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export Results CSV")
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "10 Worst Dishes (Largest Error)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    items(summary.worstTenDishes, key = { "${it.filename}_${it.expectedMidCalories}" }) { item ->
                        WorstDishRowCard(item)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ZevrikSurfaceSubtle,
        border = BorderStroke(1.dp, ZevrikHairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun WorstDishRowCard(item: AccuracyItemResult) {
    ZevrikCard(cornerRadius = 18.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.dishLabel.ifBlank { item.filename },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val predText = if (item.predictedMinCalories != null && item.predictedMaxCalories != null) {
                    "Pred ${item.predictedMinCalories}–${item.predictedMaxCalories} vs Exp ${item.expectedMidCalories.roundToInt()} kcal"
                } else {
                    "Status: ${item.status} vs Exp ${item.expectedMidCalories.roundToInt()} kcal"
                }
                Text(
                    text = predText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "±${item.absoluteErrorKcal.roundToInt()}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (item.isInsidePredictedRange) ZevrikLimeText else ZevrikCoral
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AccuracyHarnessPreview() {
    ZevrikTheme {
        AccuracyHarnessContent(
            state = AccuracyHarnessUiState(
                folderLabel = "25 photos loaded",
                csvLabel = "25 ground-truth rows",
                matchedCount = 25,
                summary = AccuracyReportSummary(
                    totalEvaluated = 25,
                    successfulPredictions = 25,
                    failedCount = 0,
                    meanAbsoluteErrorKcal = 64.2,
                    percentInsideRange = 84.0,
                    meetsEightyPercentTarget = true,
                    worstTenDishes = emptyList(),
                    allResults = emptyList()
                )
            ),
            onBack = {},
            onPickFolder = {},
            onPickCsv = {},
            onRun = {},
            onStop = {},
            onExportCsv = {}
        )
    }
}
