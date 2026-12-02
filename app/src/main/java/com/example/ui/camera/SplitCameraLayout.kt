package com.example.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PhotoEntity
import com.example.model.GpsTelemetry
import com.example.model.MapTileStyle
import com.example.model.StampConfig
import com.example.model.StampStyle
import com.example.ui.components.MapTileCanvas
import com.example.ui.components.TerraStampLogo
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.TealGps
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun SplitCameraLayout(
    isWideLandscape: Boolean,
    viewfinderContent: @Composable (Modifier) -> Unit,
    gpsTelemetry: GpsTelemetry,
    stampConfig: StampConfig,
    uiState: CameraUiState,
    latestPhoto: PhotoEntity?,
    totalPhotoCount: Int,
    hasLocationPermission: Boolean,
    imageCaptureAvailable: Boolean,
    onRequestLocation: () -> Unit,
    onRefreshGps: () -> Unit,
    onToggleSplitScreen: () -> Unit,
    onToggleOverlay: () -> Unit,
    onUpdateStampConfig: ((StampConfig) -> StampConfig) -> Unit,
    onCustomizeStamp: () -> Unit,
    onCycleFlash: () -> Unit,
    onCycleAspect: () -> Unit,
    onCycleTimer: () -> Unit,
    onCycleGrid: () -> Unit,
    onToggleFocusLock: () -> Unit,
    onToggleZoomSlider: () -> Unit,
    onSelectZoom: (Float) -> Unit,
    onToggleExposureSlider: () -> Unit,
    onSetExposure: (Int) -> Unit,
    onShutterClick: () -> Unit,
    onFlipCamera: () -> Unit,
    onNavigateToGallery: () -> Unit
) {
    val mapAndStudioPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Column(
            modifier = paneModifier
                .background(
                    Brush.verticalGradient(
                        listOf(SlateDeep, Color(0xFF0A141B))
                    )
                )
                .then(
                    if (isWideLandscape) Modifier.statusBarsPadding().navigationBarsPadding()
                    else Modifier.navigationBarsPadding()
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Split-Screen Brand Header + Stamp/Split Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TerraStampLogo(subtitle = "SPLIT STUDIO", compact = false)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OverlayToggleChip(
                        enabled = stampConfig.overlayEnabled,
                        onToggle = onToggleOverlay
                    )
                    TopHudIconButton(
                        icon = Icons.Default.Splitscreen,
                        contentDescription = stringResource(R.string.cd_split_screen),
                        active = true,
                        testTag = "split_screen_button",
                        onClick = onToggleSplitScreen
                    )
                }
            }

            // Middle: Live Map Radar + Coordinates & Quick Style Switchers
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapTileCanvas(
                        azimuthDegrees = gpsTelemetry.azimuthDegrees,
                        hasFix = gpsTelemetry.hasFix,
                        style = stampConfig.mapTileStyle,
                        latitude = gpsTelemetry.latitude,
                        longitude = gpsTelemetry.longitude,
                        modifier = Modifier.size(94.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        GpsStatusPill(
                            hasPermission = hasLocationPermission,
                            hasFix = gpsTelemetry.hasFix,
                            isAcquiring = gpsTelemetry.isAcquiring,
                            accuracyMeters = gpsTelemetry.accuracyMeters,
                            onClick = {
                                if (!hasLocationPermission) onRequestLocation() else onRefreshGps()
                            }
                        )
                        Text(
                            text = gpsTelemetry.headlineLocation,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = gpsTelemetry.formattedCoordinates(stampConfig.coordFormat),
                            color = TealGps,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                        if (gpsTelemetry.fullAddress.isNotBlank()) {
                            Text(
                                text = gpsTelemetry.fullAddress,
                                color = Color(0xFFBBD0DE),
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Quick Stamp Style & Map Theme Switcher Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StampStyle.entries.forEach { style ->
                        val selected = stampConfig.stampStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateStampConfig { it.copy(stampStyle = style) } },
                            label = { Text(style.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberSignal.copy(alpha = 0.24f),
                                selectedLabelColor = AmberSignal,
                                labelColor = Color(0xFFD5E1EA)
                            )
                        )
                    }
                    MapTileStyle.entries.forEach { mapStyle ->
                        val selected = stampConfig.mapTileStyle == mapStyle
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateStampConfig { it.copy(mapTileStyle = mapStyle) } },
                            label = { Text(mapStyle.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TealGps.copy(alpha = 0.22f),
                                selectedLabelColor = TealGps,
                                labelColor = Color(0xFFD5E1EA)
                            )
                        )
                    }
                }

                if (uiState.showZoomSlider) {
                    CameraAdjustmentBar(
                        title = "Zoom ${String.format(Locale.US, "%.1fx", uiState.zoomRatio)}",
                        value = uiState.zoomRatio,
                        valueRange = uiState.minZoomRatio..uiState.maxZoomRatio,
                        onValueChange = onSelectZoom,
                        onClose = onToggleZoomSlider
                    )
                }
                if (uiState.showExposureSlider) {
                    val ev = uiState.exposureIndex * uiState.exposureStep
                    CameraAdjustmentBar(
                        title = String.format(Locale.US, "Exposure %+.1f EV", ev),
                        value = uiState.exposureIndex.toFloat(),
                        valueRange = uiState.minExposureIndex.toFloat()..uiState.maxExposureIndex.toFloat(),
                        onValueChange = { onSetExposure(it.roundToInt()) },
                        onClose = onToggleExposureSlider
                    )
                }
            }

            // Bottom: Zoom Presets + Shutter + Gallery + Flip + Customize
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZoomPresetRow(
                    minZoom = uiState.minZoomRatio,
                    zoomRatio = uiState.zoomRatio,
                    maxZoomRatio = uiState.maxZoomRatio,
                    onSelectZoom = onSelectZoom
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        enabled = !uiState.isCapturing && imageCaptureAvailable,
                        onClick = onShutterClick
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlipCameraButton(onClick = onFlipCamera)
                        IconButton(
                            onClick = onCustomizeStamp,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(SlateCard)
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .testTag("customize_stamp_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = stringResource(R.string.cd_customize_stamp),
                                tint = AmberSignal
                            )
                        }
                    }
                }
            }
        }
    }

    val viewfinderWithTopTools: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier = modifier) {
            viewfinderContent(Modifier.fillMaxSize())

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
                    )
                    .statusBarsPadding()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProPillButton(
                    icon = if (uiState.afAeLocked) Icons.Default.Lock else Icons.Default.CenterFocusStrong,
                    label = if (uiState.afAeLocked) "Locked" else "Focus",
                    active = uiState.afAeLocked,
                    testTag = "focus_lock_button",
                    onClick = onToggleFocusLock
                )
                ProPillButton(
                    icon = Icons.Default.ZoomIn,
                    label = String.format(Locale.US, "%.1fx", uiState.zoomRatio),
                    active = uiState.showZoomSlider,
                    testTag = "zoom_slider_button",
                    onClick = onToggleZoomSlider
                )
                ProPillButton(
                    icon = Icons.Default.Exposure,
                    label = "EV",
                    active = uiState.showExposureSlider || uiState.exposureIndex != 0,
                    testTag = "exposure_button",
                    onClick = onToggleExposureSlider
                )
                ProPillButton(
                    icon = Icons.Default.AspectRatio,
                    label = uiState.aspectRatio.label,
                    active = uiState.aspectRatio == CameraAspectRatio.RATIO_16_9,
                    testTag = "aspect_ratio_button",
                    onClick = onCycleAspect
                )
                ProPillButton(
                    icon = Icons.Default.Timer,
                    label = uiState.timerOption.label,
                    active = uiState.timerOption != TimerOption.OFF,
                    testTag = "timer_button",
                    onClick = onCycleTimer
                )
                ProPillButton(
                    icon = if (uiState.gridMode == GridMode.OFF) Icons.Default.GridOff else Icons.Default.GridOn,
                    label = uiState.gridMode.label,
                    active = uiState.gridMode != GridMode.OFF,
                    testTag = "grid_toggle_button",
                    onClick = onCycleGrid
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
                    onClick = onCycleFlash
                )
            }
        }
    }

    if (isWideLandscape) {
        Row(modifier = Modifier.fillMaxSize()) {
            viewfinderWithTopTools(Modifier.weight(0.56f).fillMaxHeight())
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(TealGps.copy(alpha = 0.35f))
            )
            mapAndStudioPane(Modifier.weight(0.44f).fillMaxHeight())
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            viewfinderWithTopTools(Modifier.weight(0.54f).fillMaxWidth())
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(TealGps.copy(alpha = 0.35f))
            )
            mapAndStudioPane(Modifier.weight(0.46f).fillMaxWidth())
        }
    }
}
