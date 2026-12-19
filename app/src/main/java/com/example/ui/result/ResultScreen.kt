package com.example.ui.result

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.billing.PaywallVariant
import com.example.core.AppCopy
import com.example.core.LocalAppCopy
import com.example.core.ShareOutcome
import com.example.core.ShareTarget
import com.example.core.copyFor
import com.example.data.repository.ActiveScanPayload
import com.example.domain.model.AppLanguage
import com.example.domain.model.DishItem
import com.example.domain.model.MealAnalysis
import com.example.domain.model.RoastIntensity
import com.example.ui.components.ComposeRoastCard
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikAmber
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikCoral
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikNavy
import com.example.ui.theme.ZevrikSurfaceElevated
import com.example.ui.theme.ZevrikSurfaceSubtle
import com.example.ui.theme.ZevrikTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ResultScreen(
    onBackToScan: () -> Unit,
    onOpenPaywall: (triggerSource: String) -> Unit,
    viewModel: ResultViewModel = hiltViewModel()
) {
    val activeScan by viewModel.activeScan.collectAsStateWithLifecycle()
    val roastIntensity by viewModel.roastIntensity.collectAsStateWithLifecycle()
    val inviteLink by viewModel.inviteLink.collectAsStateWithLifecycle()
    val access by viewModel.accessSnapshot.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isSharing by viewModel.isSharing.collectAsStateWithLifecycle()
    val copy = LocalAppCopy.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.shareFeedback.collect { outcome ->
            if (outcome == ShareOutcome.FALLBACK_TO_SHARESHEET) {
                snackbarHostState.showSnackbar(copy.shareFallbackNotice)
            }
        }
    }

    // Variant A: Paywall shown right AFTER the first scan reveal
    LaunchedEffect(
        activeScan?.analysis,
        access.paywallVariant,
        access.isPremium,
        access.firstScanPaywallShown,
        access.totalSuccessfulScans
    ) {
        if (
            activeScan != null &&
            access.paywallVariant == PaywallVariant.A_AFTER_FIRST_SCAN &&
            !access.isPremium &&
            !access.firstScanPaywallShown &&
            access.totalSuccessfulScans in 1..1
        ) {
            delay(1400L)
            viewModel.markFirstScanPaywallShown()
            onOpenPaywall("variant_a_first_scan")
        }
    }

    BackHandler {
        viewModel.onLeaveWithoutSaving()
        onBackToScan()
    }

    val payload = activeScan
    if (payload == null) {
        LaunchedEffect(Unit) { onBackToScan() }
        return
    }

    ResultContent(
        payload = payload,
        roastIntensity = roastIntensity,
        inviteLink = inviteLink,
        isPremium = access.isPremium,
        copy = copy,
        isSaving = isSaving,
        isSharing = isSharing,
        snackbarHostState = snackbarHostState,
        onBack = {
            viewModel.onLeaveWithoutSaving()
            onBackToScan()
        },
        onOpenPaywall = onOpenPaywall,
        onShareTarget = viewModel::shareRoastBitmap,
        onSaveMeal = viewModel::saveMeal,
        onEditDish = viewModel::updateDish
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResultContent(
    payload: ActiveScanPayload,
    roastIntensity: RoastIntensity,
    inviteLink: String,
    isPremium: Boolean,
    copy: AppCopy,
    isSaving: Boolean,
    isSharing: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenPaywall: (triggerSource: String) -> Unit,
    onShareTarget: (bitmap: android.graphics.Bitmap?, target: ShareTarget) -> Unit,
    onSaveMeal: () -> Unit,
    onEditDish: (index: Int, newName: String, newPortion: String, multiplier: Double) -> Unit
) {
    val analysis = payload.analysis
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    val graphicsLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()

    val triggerCaptureAndShare: (ShareTarget) -> Unit = { target ->
        scope.launch {
            val captured = runCatching {
                graphicsLayer.toImageBitmap().asAndroidBitmap()
            }.getOrNull()
            onShareTarget(captured, target)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = copy.resultTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("result_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { triggerCaptureAndShare(ShareTarget.SHARESHEET) },
                        enabled = !isSharing,
                        modifier = Modifier.testTag("top_share_roast_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = copy.shareRoastCta,
                            tint = MaterialTheme.colorScheme.onBackground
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
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Score First: Food Score Ring + Reason + Calorie Range & Macros
                ZevrikCard(cornerRadius = 28.dp, shadowElevation = 4.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FoodScoreRing(
                            score = analysis.foodScore,
                            label = copy.foodScoreLabel
                        )

                        Text(
                            text = analysis.scoreReason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MacroPill(
                                label = copy.calorieRangeLabel,
                                value = "${analysis.totalCaloriesMin}–${analysis.totalCaloriesMax}",
                                unit = "kcal",
                                dotColor = ZevrikCharcoal,
                                modifier = Modifier.weight(1.45f)
                            )
                            MacroPill(
                                label = copy.proteinLabel,
                                value = "${analysis.totalProteinG}",
                                unit = "g",
                                dotColor = ZevrikLime,
                                modifier = Modifier.weight(1f)
                            )
                            MacroPill(
                                label = copy.fibreLabel,
                                value = "${analysis.totalFibreG}",
                                unit = "g",
                                dotColor = ZevrikNavy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Roast Second: Editorial Compose-drawn Roast Card + One-Tap Share Row
                ComposeRoastCard(
                    analysis = analysis,
                    roastIntensity = roastIntensity,
                    inviteLink = inviteLink,
                    disclaimer = copy.disclaimer,
                    graphicsLayer = graphicsLayer
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { triggerCaptureAndShare(ShareTarget.INSTAGRAM_STORY) },
                        enabled = !isSharing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_ig_story_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZevrikCharcoal,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.shareIgStoryCta, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = { triggerCaptureAndShare(ShareTarget.WHATSAPP_STATUS) },
                        enabled = !isSharing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_whatsapp_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZevrikLimeTint,
                            contentColor = ZevrikLimeText
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.shareWhatsAppCta, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { triggerCaptureAndShare(ShareTarget.SHARESHEET) },
                        enabled = !isSharing,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("share_roast_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ZevrikHairline)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = copy.shareMoreCta,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // 3. Tip Third: Friendly Tip Card
                ZevrikCard(
                    cornerRadius = 22.dp,
                    containerColor = ZevrikLimeTint,
                    borderColor = ZevrikLime.copy(alpha = 0.55f),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Lightbulb,
                                    contentDescription = null,
                                    tint = ZevrikLimeText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = copy.tipCardHeader,
                                style = MaterialTheme.typography.labelLarge,
                                color = ZevrikLimeText
                            )
                            Text(
                                text = analysis.tip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZevrikCharcoal
                            )
                        }
                    }
                }

                // 4. Interactive Dish Chips (tap to edit name or portion)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = copy.dishesHeader,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = copy.dishesTapHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        analysis.dishes.forEachIndexed { index, dish ->
                            Surface(
                                onClick = { editingIndex = index },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ZevrikHairline),
                                modifier = Modifier.testTag("dish_chip_$index")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "${dish.name} (${dish.portion})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${dish.caloriesMin}–${dish.caloriesMax} kcal • ${dish.proteinG}g P" +
                                                if (isPremium) " • ${dish.carbsG}g C • ${dish.fatG}g F" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = copy.editDishTitle,
                                        tint = ZevrikLimeText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Detailed Nutrition Breakdown (Premium feature)
                    val totalCarbsG = analysis.dishes.sumOf { it.carbsG }
                    val totalFatG = analysis.dishes.sumOf { it.fatG }
                    if (isPremium) {
                        ZevrikCard(cornerRadius = 20.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Carbs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${totalCarbsG}g", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ZevrikAmber)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Fats", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${totalFatG}g", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ZevrikNavy)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Protein", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${analysis.totalProteinG}g", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ZevrikLimeText)
                                }
                            }
                        }
                    } else {
                        ZevrikCard(
                            onClick = { onOpenPaywall("detailed_nutrition") },
                            cornerRadius = 18.dp,
                            borderColor = ZevrikLime.copy(alpha = 0.65f),
                            modifier = Modifier.testTag("detailed_nutrition_lock_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = ZevrikLimeText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = copy.detailedNutritionLockTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = copy.paywallUpgradeCta,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ZevrikLimeText
                                )
                            }
                        }
                    }
                }

                // 5. Save Meal + Scan Again actions (Thumb-Zone)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveMeal,
                        enabled = !payload.isSaved && !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("save_meal_button"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ZevrikHairline)
                    ) {
                        Icon(
                            imageVector = if (payload.isSaved) {
                                Icons.Filled.Bookmark
                            } else {
                                Icons.Filled.BookmarkBorder
                            },
                            contentDescription = null,
                            tint = if (payload.isSaved) ZevrikLimeText else ZevrikCharcoal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (payload.isSaved) copy.mealSavedLabel else copy.saveMealCta,
                            fontWeight = FontWeight.SemiBold,
                            color = if (payload.isSaved) ZevrikLimeText else ZevrikCharcoal
                        )
                    }

                    Button(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("scan_again_button"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZevrikCharcoal,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = copy.scanAgainCta, fontWeight = FontWeight.SemiBold)
                    }
                }

                // 6. Persistent Disclaimer
                Text(
                    text = copy.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }
        }
    }

    val activeIndex = editingIndex
    if (activeIndex != null && activeIndex in analysis.dishes.indices) {
        EditDishSheet(
            dish = analysis.dishes[activeIndex],
            copy = copy,
            onDismiss = { editingIndex = null },
            onConfirm = { newName, newPortion, multiplier ->
                onEditDish(activeIndex, newName, newPortion, multiplier)
                editingIndex = null
            }
        )
    }
}

@Composable
private fun FoodScoreRing(score: Int, label: String) {
    val clamped = score.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 360f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "score_sweep"
    )
    val ringColor = when {
        clamped >= 75 -> ZevrikLime
        clamped >= 50 -> ZevrikAmber
        else -> ZevrikCoral
    }

    Box(
        modifier = Modifier.size(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            drawArc(
                color = ZevrikSurfaceElevated,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MacroPill(
    label: String,
    value: String,
    unit: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = ZevrikSurfaceSubtle,
        border = BorderStroke(1.dp, ZevrikHairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "$value $unit",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditDishSheet(
    dish: DishItem,
    copy: AppCopy,
    onDismiss: () -> Unit,
    onConfirm: (newName: String, newPortion: String, multiplier: Double) -> Unit
) {
    var name by remember(dish) { mutableStateOf(dish.name) }
    var portion by remember(dish) { mutableStateOf(dish.portion) }
    var multiplier by remember(dish) { mutableDoubleStateOf(1.0) }
    val multipliers = listOf(0.5, 0.75, 1.0, 1.5, 2.0)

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
                text = copy.editDishTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(copy.dishNameField) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_dish_name_input")
            )

            OutlinedTextField(
                value = portion,
                onValueChange = { portion = it },
                label = { Text(copy.dishPortionField) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_dish_portion_input")
            )

            Text(
                text = copy.portionMultiplierLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                multipliers.forEach { factor ->
                    FilterChip(
                        selected = multiplier == factor,
                        onClick = { multiplier = factor },
                        label = { Text("${factor}x") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ZevrikLimeTint,
                            selectedLabelColor = ZevrikLimeText
                        )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(copy.cancelCta)
                }
                Button(
                    onClick = { onConfirm(name, portion, multiplier) },
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                        .testTag("recalculate_dish_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZevrikCharcoal,
                        contentColor = Color.White
                    )
                ) {
                    Text(text = copy.recalculateCta, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ResultPreview() {
    ZevrikTheme {
        ResultContent(
            payload = ActiveScanPayload(
                analysis = MealAnalysis(
                    isFood = true,
                    confidence = 0.92,
                    dishes = listOf(
                        DishItem("Paneer Butter Masala", "1 katori", 260, 340, 12, 2, 14, 22),
                        DishItem("Tandoori Roti", "2 piece", 210, 260, 7, 4, 42, 4),
                        DishItem("Boondi Raita", "1 katori", 90, 130, 5, 1, 9, 5)
                    ),
                    totalCaloriesMin = 560,
                    totalCaloriesMax = 730,
                    totalProteinG = 24,
                    totalFibreG = 7,
                    foodScore = 76,
                    scoreReason = "Good protein from paneer and curd, bas gravy mein butter thoda extra hai.",
                    roast = "Paneer ko dekh ke lagta hai butter ne swimming pool banaya hai!",
                    tip = "Ek katori kachumber salad add karo, plate 10/10 ho jayegi."
                ),
                tempPhotoFile = null
            ),
            roastIntensity = RoastIntensity.MEDIUM,
            inviteLink = "https://zevrik.app/i/ZEV-7K4M9P",
            isPremium = false,
            copy = copyFor(AppLanguage.HINGLISH),
            isSaving = false,
            isSharing = false,
            snackbarHostState = SnackbarHostState(),
            onBack = {},
            onOpenPaywall = {},
            onShareTarget = { _, _ -> },
            onSaveMeal = {},
            onEditDish = { _, _, _, _ -> }
        )
    }
}
