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
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PhotoEntity
import com.example.model.StampConfig
import com.example.ui.components.GpsOverlayCard
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.TealGps
import com.example.ui.theme.WarningGold
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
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

    var showCompositionGrid by remember { mutableStateOf(false) }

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

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(900)
            focusTapOffset = null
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

    LaunchedEffect(uiState.flashOption, imageCapture) {
        imageCapture?.flashMode = uiState.flashOption.imageCaptureMode
    }

    val triggerCapture = {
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

            LaunchedEffect(uiState.lensFacing, hasCameraPermission) {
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

                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }

                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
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

                            val maxZoom = boundCamera.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
                            viewModel.updateMaxZoom(maxZoom)
                        } catch (e: Exception) {
                            cameraError = "Unable to initialize camera: ${e.localizedMessage ?: "Check hardware"}"
                        }
                    },
                    ContextCompat.getMainExecutor(context)
                )
            }

            AndroidView(
                factory = {
                    previewView.apply {
                        setOnTouchListener { v, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                val point = meteringPointFactory.createPoint(event.x, event.y)
                                val action = FocusMeteringAction.Builder(
                                    point,
                                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                )
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                cameraInstance?.cameraControl?.startFocusAndMetering(action)
                                focusTapOffset = Offset(event.x, event.y)
                                v.performClick()
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Optional Rule-of-Thirds Composition Grid
            if (showCompositionGrid) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineColor = Color.White.copy(alpha = 0.24f)
                    val thirdW = size.width / 3f
                    val thirdH = size.height / 3f
                    drawLine(lineColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1.5f)
                    drawLine(lineColor, Offset(thirdW * 2, 0f), Offset(thirdW * 2, size.height), strokeWidth = 1.5f)
                    drawLine(lineColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1.5f)
                    drawLine(lineColor, Offset(0f, thirdH * 2), Offset(size.width, thirdH * 2), strokeWidth = 1.5f)
                }
            }

            // Focus reticle
            focusTapOffset?.let { offset ->
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (offset.x - 36f).roundToInt(),
                                (offset.y - 36f).roundToInt()
                            )
                        }
                        .size(56.dp)
                        .border(2.dp, AmberSignal, CircleShape)
                )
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

            // Top gradient scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
            )

            // Top HUD Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(
                        start = 14.dp,
                        end = if (isWideLandscape) 128.dp else 14.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    OverlayToggleChip(
                        enabled = stampConfig.overlayEnabled,
                        onToggle = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleOverlay()
                        }
                    )

                    // Quick Group Tag Chip
                    Surface(
                        onClick = { viewModel.setCustomizeSheetVisible(true) },
                        color = if (stampConfig.groupTag.isNotBlank()) {
                            AmberSignal.copy(alpha = 0.24f)
                        } else {
                            Color.Black.copy(alpha = 0.50f)
                        },
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(
                            1.dp,
                            if (stampConfig.groupTag.isNotBlank()) AmberSignal else Color.White.copy(alpha = 0.26f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("customize_stamp_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (stampConfig.groupTag.isNotBlank()) Icons.Default.Tag else Icons.Default.Tune,
                                contentDescription = stringResource(R.string.cd_customize_stamp),
                                tint = if (stampConfig.groupTag.isNotBlank()) AmberSignal else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            if (stampConfig.groupTag.isNotBlank()) {
                                Text(
                                    text = stampConfig.groupTag,
                                    color = AmberSignal,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showCompositionGrid = !showCompositionGrid },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .testTag("grid_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (showCompositionGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                            contentDescription = "Toggle composition grid",
                            tint = if (showCompositionGrid) TealGps else Color.White
                        )
                    }

                    IconButton(
                        onClick = { viewModel.cycleFlash() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .testTag("flash_button")
                    ) {
                        val flashIcon = when (uiState.flashOption) {
                            FlashOption.AUTO -> Icons.Default.FlashAuto
                            FlashOption.ON -> Icons.Default.FlashOn
                            FlashOption.OFF -> Icons.Default.FlashOff
                        }
                        Icon(
                            imageVector = flashIcon,
                            contentDescription = stringResource(R.string.cd_toggle_flash),
                            tint = if (uiState.flashOption == FlashOption.ON) AmberSignal else Color.White
                        )
                    }
                }
            }

            if (isWideLandscape) {
                // Wide / Landscape Adaptive Layout:
                // Overlay card at bottom-left, vertical shutter rail on the right!
                AnimatedVisibility(
                    visible = stampConfig.overlayEnabled,
                    enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                        slideInVertically { it / 4 },
                    exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                        slideOutVertically { it / 4 },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 18.dp, bottom = 18.dp, end = 136.dp)
                ) {
                    GpsOverlayCard(
                        telemetry = gpsTelemetry,
                        stampConfig = stampConfig,
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .testTag("live_gps_overlay_card")
                    )
                }

                // Right-side Ergonomic Shutter Rail
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.76f))
                            )
                        )
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.maxZoomRatio > 1.2f) {
                        ZoomSelectorColumn(
                            zoomRatio = uiState.zoomRatio,
                            maxZoomRatio = uiState.maxZoomRatio,
                            onSelectZoom = { viewModel.setZoomRatio(it) }
                        )
                    }

                    FlipCameraButton(onClick = { viewModel.flipCamera() })

                    ShutterButton(
                        isCapturing = uiState.isCapturing,
                        enabled = !uiState.isCapturing && imageCapture != null,
                        onClick = triggerCapture
                    )

                    GalleryThumbnailButton(
                        latestPhoto = latestPhoto,
                        photoCount = totalPhotoCount,
                        onClick = onNavigateToGallery
                    )
                }
            } else {
                // Portrait Layout:
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(
                        visible = stampConfig.overlayEnabled,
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
                                .padding(bottom = 12.dp)
                                .testTag("live_gps_overlay_card")
                        )
                    }

                    if (uiState.maxZoomRatio > 1.2f) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.Black.copy(alpha = 0.50f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(1.0f, 2.0f).forEach { zoom ->
                                if (zoom <= uiState.maxZoomRatio) {
                                    val selected = kotlin.math.abs(uiState.zoomRatio - zoom) < 0.25f
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) AmberSignal else Color.Transparent)
                                            .clickable { viewModel.setZoomRatio(zoom) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "${zoom.toInt()}x",
                                            color = Color.White,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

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
                            enabled = !uiState.isCapturing && imageCapture != null,
                            onClick = triggerCapture
                        )

                        FlipCameraButton(onClick = { viewModel.flipCamera() })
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

@Composable
private fun ZoomSelectorColumn(
    zoomRatio: Float,
    maxZoomRatio: Float,
    onSelectZoom: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black.copy(alpha = 0.50f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        listOf(1.0f, 2.0f).forEach { zoom ->
            if (zoom <= maxZoomRatio) {
                val selected = kotlin.math.abs(zoomRatio - zoom) < 0.25f
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) AmberSignal else Color.Transparent)
                        .clickable { onSelectZoom(zoom) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${zoom.toInt()}x",
                        color = Color.White,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryThumbnailButton(
    latestPhoto: PhotoEntity?,
    photoCount: Int,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .testTag("open_gallery_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(SlateCard)
                .border(1.5.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(15.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (latestPhoto != null) {
                AsyncImage(
                    model = File(latestPhoto.filePath),
                    contentDescription = stringResource(R.string.cd_open_gallery),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_open_gallery),
                    tint = Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        if (photoCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(AmberSignal)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = if (photoCount > 99) "99+" else photoCount.toString(),
                    color = Color.White,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ShutterButton(
    isCapturing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shutterScale by animateFloatAsState(
        targetValue = if (isCapturing) 0.88f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "shutter_scale"
    )
    Box(
        modifier = Modifier
            .size(80.dp)
            .scale(shutterScale)
            .clip(CircleShape)
            .border(4.dp, Color.White, CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(if (isCapturing) AmberSignal else Color.White)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        if (isCapturing) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(26.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(2.dp, AmberSignal.copy(alpha = 0.65f), CircleShape)
            )
        }
    }
}

@Composable
private fun FlipCameraButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .testTag("flip_camera_button")
    ) {
        Icon(
            imageVector = Icons.Default.Cameraswitch,
            contentDescription = stringResource(R.string.cd_switch_camera),
            tint = Color.White,
            modifier = Modifier.size(25.dp)
        )
    }
}

@Composable
private fun GpsStatusPill(
    hasPermission: Boolean,
    hasFix: Boolean,
    isAcquiring: Boolean,
    accuracyMeters: Float?,
    onClick: () -> Unit
) {
    val dotColor = when {
        !hasPermission -> Color(0xFFFF5C5C)
        hasFix -> TealGps
        else -> WarningGold
    }
    val text = when {
        !hasPermission -> "GPS Off"
        hasFix && accuracyMeters != null -> "GPS ±${accuracyMeters.toInt()}m"
        hasFix -> "GPS Locked"
        isAcquiring -> "Acquiring"
        else -> "No Signal"
    }

    Surface(
        onClick = onClick,
        color = Color.Black.copy(alpha = 0.58f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics(mergeDescendants = true) {}
            .testTag("gps_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                color = Color.White,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Refresh GPS",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun OverlayToggleChip(
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        color = if (enabled) TealGps.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.58f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) TealGps else Color.White.copy(alpha = 0.30f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics(mergeDescendants = true) {}
            .testTag("toggle_overlay_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Default.LocationOn else Icons.Default.LocationOff,
                contentDescription = stringResource(R.string.cd_toggle_overlay),
                tint = if (enabled) TealGps else Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (enabled) stringResource(R.string.overlay_on) else stringResource(R.string.overlay_off),
                color = if (enabled) TealGps else Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StampCustomizeSheet(
    stampConfig: StampConfig,
    onDismiss: () -> Unit,
    onUpdateConfig: ((StampConfig) -> StampConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tagDraft by remember(stampConfig.groupTag) { mutableStateOf(stampConfig.groupTag) }
    val presetTags = listOf("Field Log", "Site Survey", "Travel", "Delivery", "Inspection")

    ModalBottomSheet(
        onDismissRequest = {
            onUpdateConfig { it.copy(groupTag = tagDraft.trim()) }
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "GPS Stamp Customization",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Choose what appears on the live viewfinder and captured photos. Full GPS EXIF metadata is always embedded.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = tagDraft,
                onValueChange = {
                    tagDraft = it
                    onUpdateConfig { cfg -> cfg.copy(groupTag = it) }
                },
                label = { Text("Project / Group Tag (optional)") },
                placeholder = { Text("e.g., Site Survey, Field Team A") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_tag_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetTags.forEach { preset ->
                    val selected = tagDraft.equals(preset, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (selected) "" else preset
                            tagDraft = next
                            onUpdateConfig { it.copy(groupTag = next) }
                        },
                        label = { Text(preset) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            StampToggleRow("Show GPS Overlay on Photos", stampConfig.overlayEnabled) { checked ->
                onUpdateConfig { it.copy(overlayEnabled = checked) }
            }
            StampToggleRow("Mini Radar Map", stampConfig.showMiniMap) { checked ->
                onUpdateConfig { it.copy(showMiniMap = checked) }
            }
            StampToggleRow("Street Address", stampConfig.showAddress) { checked ->
                onUpdateConfig { it.copy(showAddress = checked) }
            }
            StampToggleRow("Latitude & Longitude", stampConfig.showCoordinates) { checked ->
                onUpdateConfig { it.copy(showCoordinates = checked) }
            }
            StampToggleRow("Altitude & Accuracy", stampConfig.showAltitudeAccuracy) { checked ->
                onUpdateConfig { it.copy(showAltitudeAccuracy = checked) }
            }
            StampToggleRow("Compass Heading", stampConfig.showCompass) { checked ->
                onUpdateConfig { it.copy(showCompass = checked) }
            }
            StampToggleRow("Date & Timestamp", stampConfig.showTimestamp) { checked ->
                onUpdateConfig { it.copy(showTimestamp = checked) }
            }
        }
    }
}

@Composable
private fun StampToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = AmberSignal)
        )
    }
}

@Composable
private fun CameraPermissionView(
    photoCount: Int,
    onRequestPermissions: () -> Unit,
    onOpenGallery: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SlateDeep, Color(0xFF071117))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(SlateCard)
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AmberSignal.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = AmberSignal,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.permission_body),
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFB4C6D4),
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRequestPermissions,
                colors = ButtonDefaults.buttonColors(containerColor = AmberSignal),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_permissions_button")
            ) {
                Text(
                    text = stringResource(R.string.permission_button),
                    fontWeight = FontWeight.Bold
                )
            }
            if (photoCount > 0) {
                OutlinedButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Browse Gallery ($photoCount)")
                }
            }
        }
    }
}
