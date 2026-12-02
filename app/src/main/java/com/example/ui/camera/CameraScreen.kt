package com.example.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.StampPosition
import com.example.ui.components.GpsOverlayCard
import com.example.ui.components.TerraStampLogo
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TealGps
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onNavigateToGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val gpsTelemetry by viewModel.gpsTelemetry.collectAsStateWithLifecycle()
    val stampConfig by viewModel.stampConfig.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val latestPhoto by viewModel.latestPhoto.collectAsStateWithLifecycle()
    val totalPhotoCount by viewModel.totalPhotoCount.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasLocationPermission =
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
        if (hasLocationPermission) {
            viewModel.startLocationUpdates()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            viewModel.startLocationUpdates()
        }
    }

    DisposableEffect(lifecycleOwner, hasLocationPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (hasLocationPermission) viewModel.startLocationUpdates()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.stopLocationUpdates()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopLocationUpdates()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.lastCaptureMessage) {
        val msg = uiState.lastCaptureMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearCaptureMessage()
        }
    }

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var shutterFlashVisible by remember { mutableStateOf(false) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }

    val currentAfAeLocked by rememberUpdatedState(uiState.afAeLocked)
    val currentZoomRatio by rememberUpdatedState(uiState.zoomRatio)
    val currentCamera by rememberUpdatedState(cameraInstance)

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    LaunchedEffect(focusTapOffset, uiState.afAeLocked) {
        if (focusTapOffset != null && !uiState.afAeLocked) {
            delay(1800)
            focusTapOffset = null
            if (!uiState.afAeLocked) {
                viewModel.setFocusStatus(FocusStatus.CONTINUOUS)
            }
        }
    }

    LaunchedEffect(shutterFlashVisible) {
        if (shutterFlashVisible) {
            delay(140)
            shutterFlashVisible = false
        }
    }

    LaunchedEffect(uiState.zoomRatio, cameraInstance) {
        cameraInstance?.cameraControl?.setZoomRatio(uiState.zoomRatio)
    }

    LaunchedEffect(uiState.exposureIndex, cameraInstance) {
        cameraInstance?.cameraControl?.setExposureCompensationIndex(uiState.exposureIndex)
    }

    LaunchedEffect(uiState.flashOption, imageCapture, cameraInstance) {
        imageCapture?.flashMode = uiState.flashOption.imageCaptureMode
        cameraInstance?.cameraControl?.enableTorch(uiState.flashOption.isTorch)
    }

    val executePhotoCapture = {
        val capture = imageCapture
        if (capture != null && !uiState.isCapturing) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.setCapturing(true)
            shutterFlashVisible = true
            val tempFile = File(
                context.cacheDir,
                "raw_capture_${System.currentTimeMillis()}.jpg"
            )
            val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
            capture.takePicture(
                outputOptions,
                cameraExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        viewModel.processCapturedFile(tempFile)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        viewModel.setCapturing(false)
                    }
                }
            )
        }
    }

    val onShutterPressed = {
        if (uiState.countdownRemaining != null) {
            viewModel.cancelCountdown()
        } else {
            viewModel.startTimedCapture(executePhotoCapture)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val isWideLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

        if (!hasCameraPermission) {
            CameraPermissionView(
                photoCount = totalPhotoCount,
                onRequestPermissions = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.CAMERA,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                onOpenGallery = onNavigateToGallery
            )
        } else {
            val previewView = remember {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            }

            LaunchedEffect(uiState.lensFacing, uiState.aspectRatio, hasCameraPermission) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener(
                    {
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val selector = CameraSelector.Builder()
                                .requireLensFacing(uiState.lensFacing)
                                .build()

                            if (!cameraProvider.hasCamera(selector)) {
                                cameraError = "Selected camera lens unavailable on this device."
                                return@addListener
                            }

                            val aspectStrategy = if (uiState.aspectRatio == CameraAspectRatio.RATIO_16_9) {
                                AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                            } else {
                                AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                            }
                            val resSelector = ResolutionSelector.Builder()
                                .setAspectRatioStrategy(aspectStrategy)
                                .build()

                            val preview = Preview.Builder()
                                .setResolutionSelector(resSelector)
                                .build()
                                .also { it.surfaceProvider = previewView.surfaceProvider }

                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                .setResolutionSelector(resSelector)
                                .setJpegQuality(96)
                                .setFlashMode(uiState.flashOption.imageCaptureMode)
                                .build()

                            cameraProvider.unbindAll()
                            val boundCamera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                capture
                            )

                            cameraInstance = boundCamera
                            imageCapture = capture
                            cameraError = null

                            val zoomState = boundCamera.cameraInfo.zoomState.value
                            viewModel.updateZoomBounds(
                                minZoom = zoomState?.minZoomRatio ?: 1.0f,
                                maxZoom = zoomState?.maxZoomRatio ?: 6.0f
                            )

                            val expState = boundCamera.cameraInfo.exposureState
                            if (expState.isExposureCompensationSupported) {
                                viewModel.updateExposureRange(
                                    minIdx = expState.exposureCompensationRange.lower,
                                    maxIdx = expState.exposureCompensationRange.upper,
                                    step = expState.exposureCompensationStep.toFloat()
                                )
                            }
                        } catch (e: Exception) {
                            cameraError = "Unable to initialize camera: ${e.localizedMessage ?: "Check hardware"}"
                        }
                    },
                    ContextCompat.getMainExecutor(context)
                )
            }

            val viewfinderContent: @Composable (Modifier) -> Unit = { boxModifier ->
                Box(
                    modifier = boxModifier
                        .background(Color.Black)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    viewModel.setZoomRatio(currentZoomRatio * zoom)
                                }
                            }
                        }
                ) {
                    AndroidView(
                        factory = {
                            previewView.apply {
                                setOnTouchListener { v, event ->
                                    if (event.action == MotionEvent.ACTION_UP && event.pointerCount == 1) {
                                        val point = meteringPointFactory.createPoint(event.x, event.y)
                                        val actionBuilder = FocusMeteringAction.Builder(
                                            point,
                                            FocusMeteringAction.FLAG_AF or
                                                FocusMeteringAction.FLAG_AE or
                                                FocusMeteringAction.FLAG_AWB
                                        )
                                        if (currentAfAeLocked) {
                                            actionBuilder.disableAutoCancel()
                                        } else {
                                            actionBuilder.setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        }
                                        focusTapOffset = Offset(event.x, event.y)
                                        viewModel.setFocusStatus(FocusStatus.FOCUSING)
                                        val future = currentCamera?.cameraControl
                                            ?.startFocusAndMetering(actionBuilder.build())
                                        future?.addListener(
                                            {
                                                val ok = runCatching { future.get().isFocusSuccessful }.getOrDefault(true)
                                                viewModel.setFocusStatus(
                                                    when {
                                                        currentAfAeLocked -> FocusStatus.AF_AE_LOCKED
                                                        ok -> FocusStatus.FOCUSED
                                                        else -> FocusStatus.CONTINUOUS
                                                    }
                                                )
                                            },
                                            ContextCompat.getMainExecutor(context)
                                        )
                                        v.performClick()
                                    }
                                    true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (uiState.gridMode != GridMode.OFF) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineColor = Color.White.copy(alpha = 0.28f)
                            if (uiState.gridMode == GridMode.THIRDS) {
                                val thirdW = size.width / 3f
                                val thirdH = size.height / 3f
                                drawLine(lineColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1.5f)
                                drawLine(lineColor, Offset(thirdW * 2, 0f), Offset(thirdW * 2, size.height), strokeWidth = 1.5f)
                                drawLine(lineColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1.5f)
                                drawLine(lineColor, Offset(0f, thirdH * 2), Offset(size.width, thirdH * 2), strokeWidth = 1.5f)
                            } else {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawLine(lineColor, Offset(cx - 48f, cy), Offset(cx + 48f, cy), strokeWidth = 2f)
                                drawLine(lineColor, Offset(cx, cy - 48f), Offset(cx, cy + 48f), strokeWidth = 2f)
                                drawCircle(
                                    color = TealGps.copy(alpha = 0.45f),
                                    radius = 58f,
                                    center = Offset(cx, cy),
                                    style = Stroke(2f)
                                )
                            }
                        }
                    }

                    focusTapOffset?.let { offset ->
                        val reticleColor = when (uiState.focusStatus) {
                            FocusStatus.FOCUSED, FocusStatus.AF_AE_LOCKED -> TealGps
                            else -> AmberSignal
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.offset {
                                IntOffset(
                                    (offset.x - 42f).roundToInt(),
                                    (offset.y - 42f).roundToInt()
                                )
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .border(2.dp, reticleColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(reticleColor)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = when (uiState.focusStatus) {
                                        FocusStatus.AF_AE_LOCKED -> "AF/AE LOCKED"
                                        FocusStatus.FOCUSED -> "FOCUSED"
                                        FocusStatus.FOCUSING -> "FOCUSING…"
                                        FocusStatus.CONTINUOUS -> "AUTO"
                                    },
                                    color = reticleColor,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    uiState.countdownRemaining?.let { sec ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f))
                                .clickable { viewModel.cancelCountdown() },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = sec.toString(),
                                    color = Color.White,
                                    fontFamily = SpaceGroteskFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 86.sp
                                )
                                Text(
                                    text = "Tap to cancel",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    cameraError?.let { errorMsg ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SlateDeep.copy(alpha = 0.88f))
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = errorMsg,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = shutterFlashVisible,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.55f))
                        )
                    }

                    if (uiState.zoomRatio > 1.04f || uiState.zoomRatio < 0.96f) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.60f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, AmberSignal.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1fx", uiState.zoomRatio),
                                color = AmberSignal,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.splitScreenMode) {
                SplitCameraLayout(
                    isWideLandscape = isWideLandscape,
                    viewfinderContent = viewfinderContent,
                    gpsTelemetry = gpsTelemetry,
                    stampConfig = stampConfig,
                    uiState = uiState,
                    latestPhoto = latestPhoto,
                    totalPhotoCount = totalPhotoCount,
                    hasLocationPermission = hasLocationPermission,
                    imageCaptureAvailable = imageCapture != null,
                    onRequestLocation = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onRefreshGps = { viewModel.refreshLocation() },
                    onToggleSplitScreen = { viewModel.toggleSplitScreenMode() },
                    onToggleOverlay = { viewModel.toggleOverlay() },
                    onUpdateStampConfig = { viewModel.updateStampConfig(it) },
                    onCustomizeStamp = { viewModel.setCustomizeSheetVisible(true) },
                    onCycleFlash = { viewModel.cycleFlash() },
                    onCycleAspect = { viewModel.cycleAspectRatio() },
                    onCycleTimer = { viewModel.cycleTimer() },
                    onCycleGrid = { viewModel.cycleGridMode() },
                    onToggleFocusLock = {
                        if (uiState.afAeLocked) {
                            cameraInstance?.cameraControl?.cancelFocusAndMetering()
                            focusTapOffset = null
                        }
                        viewModel.toggleAfAeLock()
                    },
                    onToggleZoomSlider = { viewModel.toggleZoomSlider() },
                    onSelectZoom = { viewModel.setZoomRatio(it) },
                    onToggleExposureSlider = { viewModel.toggleExposureSlider() },
                    onSetExposure = { viewModel.setExposureIndex(it) },
                    onShutterClick = onShutterPressed,
                    onFlipCamera = { viewModel.flipCamera() },
                    onNavigateToGallery = onNavigateToGallery
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    viewfinderContent(Modifier.fillMaxSize())

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(
                                start = 14.dp,
                                end = if (isWideLandscape) 128.dp else 14.dp,
                                top = 8.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TerraStampLogo(compact = true)
                                GpsStatusPill(
                                    hasPermission = hasLocationPermission,
                                    hasFix = gpsTelemetry.hasFix,
                                    isAcquiring = gpsTelemetry.isAcquiring,
                                    accuracyMeters = gpsTelemetry.accuracyMeters,
                                    onClick = {
                                        if (!hasLocationPermission) {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        } else {
                                            viewModel.refreshLocation()
                                        }
                                    }
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OverlayToggleChip(
                                    enabled = stampConfig.overlayEnabled,
                                    onToggle = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleOverlay()
                                    }
                                )

                                TopHudIconButton(
                                    icon = Icons.Default.Splitscreen,
                                    contentDescription = stringResource(R.string.cd_split_screen),
                                    active = false,
                                    testTag = "split_screen_button",
                                    onClick = { viewModel.toggleSplitScreenMode() }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProPillButton(
                                icon = if (uiState.afAeLocked) Icons.Default.Lock else Icons.Default.CenterFocusStrong,
                                label = if (uiState.afAeLocked) "AF Locked" else "AF Auto",
                                active = uiState.afAeLocked,
                                testTag = "focus_lock_button",
                                onClick = {
                                    if (uiState.afAeLocked) {
                                        cameraInstance?.cameraControl?.cancelFocusAndMetering()
                                        focusTapOffset = null
                                    }
                                    viewModel.toggleAfAeLock()
                                }
                            )

                            ProPillButton(
                                icon = Icons.Default.Exposure,
                                label = if (uiState.exposureIndex == 0) "EV" else {
                                    val ev = uiState.exposureIndex * uiState.exposureStep
                                    String.format(Locale.US, "%+.1f", ev)
                                },
                                active = uiState.showExposureSlider || uiState.exposureIndex != 0,
                                testTag = "exposure_button",
                                onClick = { viewModel.toggleExposureSlider() }
                            )

                            ProPillButton(
                                icon = Icons.Default.ZoomIn,
                                label = String.format(Locale.US, "%.1fx", uiState.zoomRatio),
                                active = uiState.showZoomSlider || uiState.zoomRatio > 1.05f || uiState.zoomRatio < 0.95f,
                                testTag = "zoom_slider_button",
                                onClick = { viewModel.toggleZoomSlider() }
                            )

                            ProPillButton(
                                icon = Icons.Default.AspectRatio,
                                label = uiState.aspectRatio.label,
                                active = uiState.aspectRatio == CameraAspectRatio.RATIO_16_9,
                                testTag = "aspect_ratio_button",
                                onClick = { viewModel.cycleAspectRatio() }
                            )

                            ProPillButton(
                                icon = Icons.Default.Timer,
                                label = uiState.timerOption.label,
                                active = uiState.timerOption != TimerOption.OFF,
                                testTag = "timer_button",
                                onClick = { viewModel.cycleTimer() }
                            )

                            ProPillButton(
                                icon = if (uiState.gridMode == GridMode.OFF) Icons.Default.GridOff else Icons.Default.GridOn,
                                label = uiState.gridMode.label,
                                active = uiState.gridMode != GridMode.OFF,
                                testTag = "grid_toggle_button",
                                onClick = { viewModel.cycleGridMode() }
                            )

                            ProPillButton(
                                icon = when (uiState.flashOption) {
                                    FlashOption.AUTO -> Icons.Default.FlashAuto
                                    FlashOption.ON -> Icons.Default.FlashOn
                                    FlashOption.TORCH -> Icons.Default.FlashlightOn
                                    FlashOption.OFF -> Icons.Default.FlashOff
                                },
                                label = uiState.flashOption.label,
                                active = uiState.flashOption == FlashOption.ON || uiState.flashOption == FlashOption.TORCH,
                                testTag = "flash_button",
                                onClick = { viewModel.cycleFlash() }
                            )

                            ProPillButton(
                                icon = Icons.Default.Tune,
                                label = if (stampConfig.groupTag.isNotBlank()) "#${stampConfig.groupTag}" else "Stamp",
                                active = stampConfig.groupTag.isNotBlank(),
                                testTag = "customize_stamp_button",
                                onClick = { viewModel.setCustomizeSheetVisible(true) }
                            )
                        }

                        if (stampConfig.overlayEnabled && stampConfig.stampPosition == StampPosition.TOP) {
                            GpsOverlayCard(
                                telemetry = gpsTelemetry,
                                stampConfig = stampConfig,
                                modifier = Modifier
                                    .widthIn(max = 520.dp)
                                    .testTag("live_gps_overlay_card")
                            )
                        }
                    }

                    if (isWideLandscape) {
                        if (stampConfig.overlayEnabled && stampConfig.stampPosition == StampPosition.BOTTOM) {
                            GpsOverlayCard(
                                telemetry = gpsTelemetry,
                                stampConfig = stampConfig,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .navigationBarsPadding()
                                    .padding(start = 18.dp, bottom = 18.dp, end = 136.dp)
                                    .widthIn(max = 460.dp)
                                    .testTag("live_gps_overlay_card")
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ZoomPresetColumn(
                                minZoom = uiState.minZoomRatio,
                                zoomRatio = uiState.zoomRatio,
                                maxZoomRatio = uiState.maxZoomRatio,
                                onSelectZoom = { viewModel.setZoomRatio(it) }
                            )

                            FlipCameraButton(onClick = { viewModel.flipCamera() })

                            ShutterButton(
                                isCapturing = uiState.isCapturing,
                                isCountingDown = uiState.countdownRemaining != null,
                                enabled = !uiState.isCapturing && imageCapture != null,
                                onClick = onShutterPressed
                            )

                            GalleryThumbnailButton(
                                latestPhoto = latestPhoto,
                                photoCount = totalPhotoCount,
                                onClick = onNavigateToGallery
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AnimatedVisibility(visible = uiState.showZoomSlider) {
                                CameraAdjustmentBar(
                                    title = "Zoom ${String.format(Locale.US, "%.1fx", uiState.zoomRatio)}",
                                    value = uiState.zoomRatio,
                                    valueRange = uiState.minZoomRatio..uiState.maxZoomRatio,
                                    onValueChange = { viewModel.setZoomRatio(it) },
                                    onClose = { viewModel.toggleZoomSlider() }
                                )
                            }

                            AnimatedVisibility(visible = uiState.showExposureSlider) {
                                val ev = uiState.exposureIndex * uiState.exposureStep
                                CameraAdjustmentBar(
                                    title = String.format(Locale.US, "Exposure %+.1f EV", ev),
                                    value = uiState.exposureIndex.toFloat(),
                                    valueRange = uiState.minExposureIndex.toFloat()..uiState.maxExposureIndex.toFloat(),
                                    onValueChange = { viewModel.setExposureIndex(it.roundToInt()) },
                                    onClose = { viewModel.toggleExposureSlider() }
                                )
                            }

                            AnimatedVisibility(
                                visible = stampConfig.overlayEnabled && stampConfig.stampPosition == StampPosition.BOTTOM,
                                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                    slideInVertically { it / 4 },
                                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                    slideOutVertically { it / 4 }
                            ) {
                                GpsOverlayCard(
                                    telemetry = gpsTelemetry,
                                    stampConfig = stampConfig,
                                    modifier = Modifier
                                        .widthIn(max = 520.dp)
                                        .padding(bottom = 10.dp)
                                        .testTag("live_gps_overlay_card")
                                )
                            }

                            ZoomPresetRow(
                                minZoom = uiState.minZoomRatio,
                                zoomRatio = uiState.zoomRatio,
                                maxZoomRatio = uiState.maxZoomRatio,
                                onSelectZoom = { viewModel.setZoomRatio(it) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 420.dp)
                                    .padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GalleryThumbnailButton(
                                    latestPhoto = latestPhoto,
                                    photoCount = totalPhotoCount,
                                    onClick = onNavigateToGallery
                                )

                                ShutterButton(
                                    isCapturing = uiState.isCapturing,
                                    isCountingDown = uiState.countdownRemaining != null,
                                    enabled = !uiState.isCapturing && imageCapture != null,
                                    onClick = onShutterPressed
                                )

                                FlipCameraButton(onClick = { viewModel.flipCamera() })
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        )
    }

    if (uiState.showCustomizeSheet) {
        StampCustomizeSheet(
            stampConfig = stampConfig,
            onDismiss = { viewModel.setCustomizeSheetVisible(false) },
            onUpdateConfig = { transform -> viewModel.updateStampConfig(transform) }
        )
    }
}
