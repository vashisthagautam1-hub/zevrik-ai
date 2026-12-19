package com.example.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.billing.BillingConfigCalculator
import com.example.billing.PaywallVariant
import com.example.billing.SubscriptionAccessSnapshot
import com.example.core.AppCopy
import com.example.core.LocalAppCopy
import com.example.core.copyFor
import com.example.data.ai.ScanFailureType
import com.example.domain.model.AppLanguage
import com.example.ui.components.ZevrikCard
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeText
import com.example.ui.theme.ZevrikLimeTint
import com.example.ui.theme.ZevrikLimeVibrant
import com.example.ui.theme.ZevrikSurfaceSubtle
import com.example.ui.theme.ZevrikTheme
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun ScanScreen(
    onOpenSettings: () -> Unit,
    onOpenPaywall: (triggerSource: String) -> Unit,
    onResultReady: () -> Unit,
    bottomBar: @Composable () -> Unit = {},
    viewModel: ScanViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val copy = LocalAppCopy.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dailyCalorieGoal by viewModel.dailyCalorieGoal.collectAsStateWithLifecycle()
    val accessSnapshot by viewModel.accessSnapshot.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var flashEnabled by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.processImageUri(
                uri = uri,
                onLimitReached = { onOpenPaywall("daily_limit") },
                onSuccessNavigateToResult = onResultReady
            )
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    LaunchedEffect(flashEnabled) {
        imageCapture.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    val capturePhoto: () -> Unit = {
        if (!accessSnapshot.canStartScan) {
            onOpenPaywall("daily_limit")
        } else {
            val tempDir = File(context.cacheDir, "camera_raw").apply { mkdirs() }
            val rawFile = File(tempDir, "capture_${System.currentTimeMillis()}.jpg")
            val outputOptions = ImageCapture.OutputFileOptions.Builder(rawFile).build()
            imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        viewModel.processImageUri(
                            uri = Uri.fromFile(rawFile),
                            onLimitReached = {
                                rawFile.delete()
                                onOpenPaywall("daily_limit")
                            },
                            onSuccessNavigateToResult = {
                                rawFile.delete()
                                onResultReady()
                            }
                        )
                    }

                    override fun onError(exception: ImageCaptureException) {
                        rawFile.delete()
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                }
            )
        }
    }

    ScanContent(
        uiState = uiState,
        copy = copy,
        dailyCalorieGoal = dailyCalorieGoal,
        access = accessSnapshot,
        hasCameraPermission = hasCameraPermission,
        flashEnabled = flashEnabled,
        imageCapture = imageCapture,
        onRequestCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onPickFromGallery = {
            if (!accessSnapshot.canStartScan) {
                onOpenPaywall("daily_limit")
            } else {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        },
        onSnapPhoto = capturePhoto,
        onToggleFlash = { flashEnabled = !flashEnabled },
        onOpenSettings = onOpenSettings,
        onOpenPaywall = onOpenPaywall,
        onRetry = {
            viewModel.retryLastScan(
                onLimitReached = { onOpenPaywall("daily_limit") },
                onSuccessNavigateToResult = onResultReady
            )
        },
        onDismissError = viewModel::resetToReady,
        bottomBar = bottomBar
    )
}

@Composable
fun ScanContent(
    uiState: ScanUiState,
    copy: AppCopy,
    dailyCalorieGoal: Int,
    access: SubscriptionAccessSnapshot,
    hasCameraPermission: Boolean,
    flashEnabled: Boolean,
    imageCapture: ImageCapture?,
    onRequestCamera: () -> Unit,
    onPickFromGallery: () -> Unit,
    onSnapPhoto: () -> Unit,
    onToggleFlash: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPaywall: (triggerSource: String) -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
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
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Minimal Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_zevrik_logo),
                            contentDescription = "Zevrik AI",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        )
                        Column {
                            Text(
                                text = copy.scanTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = copy.scanSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { if (!access.isPremium) onOpenPaywall("header_pill") },
                            shape = RoundedCornerShape(50),
                            color = if (access.isPremium) ZevrikLimeTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (access.isPremium) ZevrikLime else ZevrikHairline)
                        ) {
                            Text(
                                text = if (access.isPremium) {
                                    "Pro"
                                } else {
                                    "${access.remainingFreeScansToday}/${access.freeDailyScansLimit} free"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (access.isPremium) ZevrikLimeText else ZevrikCharcoal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ZevrikHairline)
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = copy.settingsTitle,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Variant C: Soft paywall banner on the 3rd scan of the day
                if (
                    access.paywallVariant == PaywallVariant.C_SOFT_THIRD_SCAN &&
                    BillingConfigCalculator.shouldShowVariantCSoftPrompt(
                        scansUsedToday = access.scansUsedToday,
                        freeDailyLimit = access.freeDailyScansLimit,
                        isPremium = access.isPremium
                    )
                ) {
                    ZevrikCard(
                        onClick = { onOpenPaywall("variant_c_third_scan") },
                        cornerRadius = 18.dp,
                        containerColor = ZevrikLimeTint,
                        borderColor = ZevrikLime.copy(alpha = 0.65f),
                        shadowElevation = 0.dp,
                        modifier = Modifier.testTag("variant_c_soft_paywall_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = ZevrikLimeText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = copy.paywallSoftBannerTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZevrikCharcoal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Main Viewfinder Surface
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .shadow(
                            elevation = 4.dp,
                            shape = RoundedCornerShape(30.dp),
                            ambientColor = ZevrikCharcoal.copy(alpha = 0.08f),
                            spotColor = ZevrikCharcoal.copy(alpha = 0.08f)
                        )
                        .clip(RoundedCornerShape(30.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            width = 1.dp,
                            color = ZevrikHairline,
                            shape = RoundedCornerShape(30.dp)
                        )
                ) {
                    when (uiState) {
                        is ScanUiState.Ready -> {
                            if (!access.canStartScan) {
                                DailyScanLimitCard(
                                    copy = copy,
                                    onUpgrade = { onOpenPaywall("daily_limit") }
                                )
                            } else if (hasCameraPermission && imageCapture != null) {
                                CameraPreviewView(
                                    imageCapture = imageCapture,
                                    modifier = Modifier.fillMaxSize()
                                )
                                ViewfinderOverlay(
                                    flashEnabled = flashEnabled,
                                    onToggleFlash = onToggleFlash
                                )
                            } else {
                                CameraPermissionCard(
                                    copy = copy,
                                    onRequestCamera = onRequestCamera,
                                    onPickFromGallery = onPickFromGallery
                                )
                            }
                        }

                        is ScanUiState.Scanning -> {
                            ScanningAnimationOverlay(
                                copy = copy,
                                previewBitmap = uiState.previewBitmap
                            )
                        }

                        is ScanUiState.Error -> {
                            ScanErrorOverlay(
                                error = uiState,
                                copy = copy,
                                onRetry = onRetry,
                                onPickAnother = onDismissError
                            )
                        }
                    }
                }

                // One-Handed Bottom Shutter Controls
                if (uiState is ScanUiState.Ready) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickFromGallery,
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("gallery_button"),
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(1.dp, ZevrikHairline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = ZevrikCharcoal
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = copy.pickGalleryCta,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = copy.pickGalleryCta,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (hasCameraPermission) {
                            Button(
                                onClick = onSnapPhoto,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("capture_button"),
                                shape = RoundedCornerShape(28.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZevrikCharcoal,
                                    contentColor = Color.White
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(ZevrikLimeVibrant)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = copy.snapMealCta,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = copy.snapMealCta,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = copy.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewView(
    imageCapture: ImageCapture,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, imageCapture) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = CameraXPreview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            }
        }, executor)

        onDispose {
            runCatching {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun ViewfinderOverlay(
    flashEnabled: Boolean,
    onToggleFlash: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Refined plate-framing circle inspired by Zevrik logo
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(226.dp)
                .border(
                    width = 2.dp,
                    color = ZevrikLimeVibrant.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(36.dp)
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.48f)
        ) {
            Text(
                text = "Dal, roti, thali, dosa...",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.48f)
        ) {
            IconButton(
                onClick = onToggleFlash,
                modifier = Modifier.testTag("flash_toggle_button")
            ) {
                Icon(
                    imageVector = if (flashEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = "Toggle Flash",
                    tint = if (flashEnabled) ZevrikLimeVibrant else Color.White
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionCard(
    copy: AppCopy,
    onRequestCamera: () -> Unit,
    onPickFromGallery: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = ZevrikLimeTint,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = ZevrikLimeText,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = copy.cameraPermissionTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = copy.cameraPermissionBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onRequestCamera,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("grant_camera_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZevrikCharcoal,
                contentColor = Color.White
            )
        ) {
            Text(text = copy.grantCameraCta, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onPickFromGallery,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ZevrikHairline)
        ) {
            Text(text = copy.pickGalleryCta)
        }
    }
}

@Composable
private fun ScanningAnimationOverlay(
    copy: AppCopy,
    previewBitmap: android.graphics.Bitmap?
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_beam")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    var sublineIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1800)
            sublineIndex = (sublineIndex + 1) % copy.scanningSublines.size
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = copy.scanningHeadline,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F1724).copy(alpha = 0.62f))
        )

        // Subtle lime-green scanner beam
        val beamOffset = maxHeight * (0.14f + beamProgress * 0.68f)
        Box(
            modifier = Modifier
                .offset(y = beamOffset)
                .fillMaxWidth()
                .height(3.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ZevrikLimeVibrant,
                            Color.White,
                            ZevrikLimeVibrant,
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                color = ZevrikLimeVibrant,
                strokeWidth = 3.5.dp,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = copy.scanningHeadline,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.14f)
            ) {
                Text(
                    text = copy.scanningSublines[sublineIndex],
                    style = MaterialTheme.typography.bodySmall,
                    color = ZevrikLimeVibrant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ScanErrorOverlay(
    error: ScanUiState.Error,
    copy: AppCopy,
    onRetry: () -> Unit,
    onPickAnother: () -> Unit
) {
    val (title, body) = when (error.type) {
        ScanFailureType.OFFLINE -> copy.offlineTitle to copy.offlineBody
        ScanFailureType.TIMEOUT -> copy.timeoutTitle to copy.timeoutBody
        ScanFailureType.BAD_JSON -> copy.badJsonTitle to copy.badJsonBody
        ScanFailureType.NOT_FOOD -> copy.notFoodTitle to copy.notFoodBody
        ScanFailureType.AI_ERROR -> copy.aiErrorTitle to copy.aiErrorBody
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZevrikSurfaceSubtle),
        contentAlignment = Alignment.Center
    ) {
        ZevrikCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            cornerRadius = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ZevrikSurfaceSubtle,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (error.type == ScanFailureType.OFFLINE) {
                                Icons.Filled.WifiOff
                            } else {
                                Icons.Filled.Restaurant
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (error.canRetrySamePhoto) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("retry_scan_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZevrikCharcoal,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = copy.retryCta, fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedButton(
                    onClick = onPickAnother,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("try_another_photo_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ZevrikHairline)
                ) {
                    Text(text = copy.tryAnotherPhotoCta)
                }
            }
        }
    }
}

@Composable
private fun DailyScanLimitCard(
    copy: AppCopy,
    onUpgrade: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = ZevrikLimeTint,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = ZevrikLimeText,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = copy.paywallLimitReachedTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = copy.paywallLimitReachedBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onUpgrade,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("daily_limit_upgrade_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZevrikCharcoal,
                contentColor = Color.White
            )
        ) {
            Text(text = copy.paywallUpgradeCta, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ScanReadyPreview() {
    ZevrikTheme {
        ScanContent(
            uiState = ScanUiState.Ready,
            copy = copyFor(AppLanguage.HINGLISH),
            dailyCalorieGoal = 2100,
            access = SubscriptionAccessSnapshot(),
            hasCameraPermission = false,
            flashEnabled = false,
            imageCapture = null,
            onRequestCamera = {},
            onPickFromGallery = {},
            onSnapPhoto = {},
            onToggleFlash = {},
            onOpenSettings = {},
            onOpenPaywall = {},
            onRetry = {},
            onDismissError = {}
        )
    }
}
