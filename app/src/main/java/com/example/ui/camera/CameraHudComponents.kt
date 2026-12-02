package com.example.ui.camera

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PhotoEntity
import com.example.ui.components.TerraStampLogo
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.TealGps
import com.example.ui.theme.WarningGold
import java.io.File
import java.util.Locale

@Composable
internal fun CameraAdjustmentBar(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = SlateDeep.copy(alpha = 0.86f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                color = TealGps,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = AmberSignal,
                    activeTrackColor = AmberSignal
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close slider",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun ZoomPresetRow(
    minZoom: Float,
    zoomRatio: Float,
    maxZoomRatio: Float,
    onSelectZoom: (Float) -> Unit
) {
    val presets = buildList {
        if (minZoom < 0.85f) add(minZoom)
        add(1.0f)
        if (maxZoomRatio >= 2.0f) add(2.0f)
        if (maxZoomRatio >= 5.0f) add(5.0f)
    }
    if (presets.size <= 1) return

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black.copy(alpha = 0.52f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { zoom ->
            val selected = kotlin.math.abs(zoomRatio - zoom) < 0.25f
            val label = if (zoom < 1.0f) String.format(Locale.US, "%.1fx", zoom) else "${zoom.toInt()}x"
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) AmberSignal else Color.Transparent)
                    .clickable { onSelectZoom(zoom) }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun ZoomPresetColumn(
    minZoom: Float,
    zoomRatio: Float,
    maxZoomRatio: Float,
    onSelectZoom: (Float) -> Unit
) {
    val presets = buildList {
        if (minZoom < 0.85f) add(minZoom)
        add(1.0f)
        if (maxZoomRatio >= 2.0f) add(2.0f)
        if (maxZoomRatio >= 5.0f) add(5.0f)
    }
    if (presets.size <= 1) return

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black.copy(alpha = 0.52f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        presets.forEach { zoom ->
            val selected = kotlin.math.abs(zoomRatio - zoom) < 0.25f
            val label = if (zoom < 1.0f) String.format(Locale.US, "%.1fx", zoom) else "${zoom.toInt()}x"
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) AmberSignal else Color.Transparent)
                    .clickable { onSelectZoom(zoom) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun ProPillButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) AmberSignal.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.50f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) AmberSignal else Color.White.copy(alpha = 0.20f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) AmberSignal else Color.White,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = if (active) AmberSignal else Color.White,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun TopHudIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (active) TealGps.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.50f))
            .border(
                1.dp,
                if (active) TealGps else Color.White.copy(alpha = 0.22f),
                CircleShape
            )
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) TealGps else Color.White
        )
    }
}

@Composable
internal fun GalleryThumbnailButton(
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
internal fun ShutterButton(
    isCapturing: Boolean,
    isCountingDown: Boolean,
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
            .size(78.dp)
            .scale(shutterScale)
            .clip(CircleShape)
            .border(4.dp, Color.White, CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(
                when {
                    isCapturing || isCountingDown -> AmberSignal
                    else -> Color.White
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        when {
            isCapturing -> {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
            }
            isCountingDown -> {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel timer",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(2.dp, AmberSignal.copy(alpha = 0.65f), CircleShape)
                )
            }
        }
    }
}

@Composable
internal fun FlipCameraButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .testTag("flip_camera_button")
    ) {
        Icon(
            imageVector = Icons.Default.Cameraswitch,
            contentDescription = stringResource(R.string.cd_switch_camera),
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
internal fun GpsStatusPill(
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
        hasFix && accuracyMeters != null -> "±${accuracyMeters.toInt()}m"
        hasFix -> "Locked"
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                color = Color.White,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Refresh GPS",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
internal fun OverlayToggleChip(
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Default.LocationOn else Icons.Default.LocationOff,
                contentDescription = stringResource(R.string.cd_toggle_overlay),
                tint = if (enabled) TealGps else Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (enabled) stringResource(R.string.overlay_on) else stringResource(R.string.overlay_off),
                color = if (enabled) TealGps else Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp)
            )
        }
    }
}

@Composable
internal fun CameraPermissionView(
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
            TerraStampLogo(subtitle = "FIELD CAMERA")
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
