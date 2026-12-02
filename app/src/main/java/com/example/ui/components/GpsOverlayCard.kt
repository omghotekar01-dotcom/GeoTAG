package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraEnhance
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GpsTelemetry
import com.example.model.MapTileStyle
import com.example.model.StampConfig
import com.example.model.StampStyle
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TealGps
import com.example.ui.theme.WarningGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GpsOverlayCard(
    telemetry: GpsTelemetry,
    stampConfig: StampConfig,
    modifier: Modifier = Modifier
) {
    val timeString = remember(telemetry.timestampMillis) {
        SimpleDateFormat("dd MMM yyyy • hh:mm:ss a", Locale.getDefault())
            .format(Date(telemetry.timestampMillis))
    }

    val metaLine = remember(telemetry, stampConfig, timeString) {
        buildList {
            if (stampConfig.showTimestamp) add(timeString)
            if (stampConfig.showAltitudeAccuracy) {
                telemetry.altitudeMeters?.let { add("Alt ${it.toInt()}m") }
                telemetry.accuracyMeters?.let { add("±${it.toInt()}m") }
            }
            if (stampConfig.showCompass) add(telemetry.compassCardinal())
        }.joinToString("  |  ")
    }

    val infiniteTransition = rememberInfiniteTransition(label = "gps_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gps_pulse_alpha"
    )

    val bgAlpha = stampConfig.stampAlpha.coerceIn(0.45f, 0.96f)

    BoxWithConstraints(modifier = modifier) {
        val isCompactCard = maxWidth < 340.dp
        val mapSize = if (isCompactCard) 62.dp else 76.dp

        when (stampConfig.stampStyle) {
            StampStyle.MINIMAL_BANNER -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateDeep.copy(alpha = bgAlpha))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (stampConfig.showBrandLogo) {
                            TerraStampMark(size = 24.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = AmberSignal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = telemetry.headlineLocation,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (stampConfig.groupTag.isNotBlank()) {
                                    Text(
                                        text = "#${stampConfig.groupTag.trim()}",
                                        color = AmberSignal,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            if (stampConfig.showCoordinates) {
                                Text(
                                    text = telemetry.formattedCoordinates(stampConfig.coordFormat),
                                    color = TealGps,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    color = Color(0xFFB0C4D2),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            StampStyle.FIELD_WATERMARK -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A1620).copy(alpha = bgAlpha),
                                    Color(0xFF162B38).copy(alpha = bgAlpha)
                                )
                            )
                        )
                        .border(1.2.dp, AmberSignal.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                if (stampConfig.showBrandLogo) {
                                    TerraStampMark(size = 22.dp)
                                }
                                Text(
                                    text = "FIELD REPORT",
                                    color = AmberSignal,
                                    fontFamily = SpaceGroteskFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.2.sp
                                )
                            }
                            if (stampConfig.groupTag.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AmberSignal.copy(alpha = 0.22f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "#${stampConfig.groupTag.trim()}",
                                        color = AmberSignal,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (stampConfig.showMiniMap) {
                                MapTileCanvas(
                                    azimuthDegrees = telemetry.azimuthDegrees,
                                    hasFix = telemetry.hasFix,
                                    style = stampConfig.mapTileStyle,
                                    latitude = telemetry.latitude,
                                    longitude = telemetry.longitude,
                                    modifier = Modifier.size(64.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = telemetry.headlineLocation,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (stampConfig.showCoordinates) {
                                    Text(
                                        text = telemetry.formattedCoordinates(stampConfig.coordFormat),
                                        color = TealGps,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                                if (stampConfig.showAddress && telemetry.fullAddress.isNotBlank()) {
                                    Text(
                                        text = telemetry.fullAddress,
                                        color = Color(0xFFD5E1EA),
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (stampConfig.customNote.isNotBlank()) {
                                    Text(
                                        text = "Note: ${stampConfig.customNote.trim()}",
                                        color = Color(0xFFFFD6C2),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        color = Color(0xFFA7BCCB),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            StampStyle.CLASSIC_CARD, StampStyle.MAP_AND_PIP -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    SlateDeep.copy(alpha = bgAlpha),
                                    SlateCard.copy(alpha = (bgAlpha - 0.05f).coerceAtLeast(0.4f))
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    TealGps.copy(alpha = 0.25f)
                                )
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(if (isCompactCard) 10.dp else 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (stampConfig.showMiniMap) {
                            MapTileCanvas(
                                azimuthDegrees = telemetry.azimuthDegrees,
                                hasFix = telemetry.hasFix,
                                style = stampConfig.mapTileStyle,
                                latitude = telemetry.latitude,
                                longitude = telemetry.longitude,
                                modifier = Modifier.size(mapSize)
                            )
                        }

                        // Secondary "Scene Inset / Image Two" PiP preview badge when MAP_AND_PIP is selected
                        if (stampConfig.stampStyle == StampStyle.MAP_AND_PIP) {
                            ScenePipBadge(
                                modifier = Modifier.size(width = 56.dp, height = mapSize)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (stampConfig.showBrandLogo) {
                                        TerraStampMark(size = 15.dp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .alpha(pulseAlpha)
                                            .clip(CircleShape)
                                            .background(if (telemetry.hasFix) TealGps else WarningGold)
                                    )
                                    Text(
                                        text = if (telemetry.hasFix) "GPS LOCKED" else "ACQUIRING",
                                        color = if (telemetry.hasFix) TealGps else WarningGold,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.7.sp
                                    )
                                }

                                if (stampConfig.groupTag.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(AmberSignal.copy(alpha = 0.24f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "#${stampConfig.groupTag.trim()}",
                                            color = AmberSignal,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.5.sp
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(3.dp))

                            Text(
                                text = telemetry.headlineLocation,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactCard) 13.5.sp else 15.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (stampConfig.showAddress) {
                                val addressLabel = telemetry.fullAddress.ifBlank {
                                    if (telemetry.hasFix) "Resolving street address…" else "Waiting for GPS fix…"
                                }
                                Spacer(modifier = Modifier.height(1.dp))
                                Text(
                                    text = addressLabel,
                                    color = Color(0xFFDDE7EE),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (stampConfig.showCoordinates) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = telemetry.formattedCoordinates(stampConfig.coordFormat),
                                    color = TealGps,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (stampConfig.customNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stampConfig.customNote.trim(),
                                    color = Color(0xFFFFD8C4),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (metaLine.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = metaLine,
                                    color = Color(0xFFB0C4D2),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenePipBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F3847), Color(0xFF12232D))
                )
            )
            .border(1.dp, AmberSignal.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CameraEnhance,
                contentDescription = "Scene PiP Inset",
                tint = AmberSignal,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "SCENE\nINSET",
                color = Color.White,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
fun MapTileCanvas(
    azimuthDegrees: Float,
    hasFix: Boolean,
    style: MapTileStyle = MapTileStyle.RADAR_DARK,
    latitude: Double? = null,
    longitude: Double? = null,
    modifier: Modifier = Modifier
) {
    val bgColor = when (style) {
        MapTileStyle.RADAR_DARK -> Color(0xFF10222E)
        MapTileStyle.SATELLITE_GRID -> Color(0xFF122922)
        MapTileStyle.LIGHT_CARTO -> Color(0xFFEAF0EC)
    }
    val borderColor = when (style) {
        MapTileStyle.RADAR_DARK -> TealGps.copy(alpha = 0.45f)
        MapTileStyle.SATELLITE_GRID -> Color(0xFF34D399).copy(alpha = 0.50f)
        MapTileStyle.LIGHT_CARTO -> Color(0xFF94A3B8)
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        when (style) {
            MapTileStyle.RADAR_DARK -> {
                val gridColor = Color(0xFF9EB3C2).copy(alpha = 0.16f)
                val step = w / 4f
                for (i in 1..3) {
                    drawLine(gridColor, Offset(step * i, 0f), Offset(step * i, h), strokeWidth = 1f)
                    drawLine(gridColor, Offset(0f, step * i), Offset(w, step * i), strokeWidth = 1f)
                }
                val ringColor = TealGps.copy(alpha = 0.30f)
                drawCircle(ringColor, radius = w * 0.34f, center = Offset(cx, cy), style = Stroke(width = 1.5f))
                drawCircle(ringColor, radius = w * 0.18f, center = Offset(cx, cy), style = Stroke(width = 1.5f))
            }

            MapTileStyle.SATELLITE_GRID -> {
                // Contour rings + diagonal terrain lines
                val contourColor = Color(0xFF34D399).copy(alpha = 0.28f)
                drawCircle(contourColor, radius = w * 0.44f, center = Offset(cx * 0.85f, cy * 0.9f), style = Stroke(1.5f))
                drawCircle(contourColor, radius = w * 0.31f, center = Offset(cx * 0.95f, cy * 0.95f), style = Stroke(1.5f))
                drawCircle(contourColor, radius = w * 0.19f, center = Offset(cx, cy), style = Stroke(1.5f))
                val cross = Color(0xFFA7F3D0).copy(alpha = 0.22f)
                drawLine(cross, Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.2f)
                drawLine(cross, Offset(0f, cy), Offset(w, cy), strokeWidth = 1.2f)
            }

            MapTileStyle.LIGHT_CARTO -> {
                // Classic paper map blocks + arterial roads + river curve
                val parkColor = Color(0xFFCDE7D0)
                drawRect(
                    color = parkColor,
                    topLeft = Offset(w * 0.08f, h * 0.10f),
                    size = androidx.compose.ui.geometry.Size(w * 0.34f, h * 0.28f)
                )
                val river = Path().apply {
                    moveTo(0f, h * 0.78f)
                    quadraticTo(w * 0.45f, h * 0.56f, w, h * 0.72f)
                }
                drawPath(river, color = Color(0xFF93C5FD), style = Stroke(width = w * 0.08f))

                val roadMinor = Color(0xFFFFFFFF)
                val roadMajor = Color(0xFFFCD34D)
                drawLine(roadMinor, Offset(w * 0.28f, 0f), Offset(w * 0.28f, h), strokeWidth = 3f)
                drawLine(roadMinor, Offset(0f, h * 0.36f), Offset(w, h * 0.36f), strokeWidth = 3f)
                drawLine(roadMajor, Offset(0f, h * 0.62f), Offset(w, h * 0.25f), strokeWidth = 4.5f)
                drawLine(roadMajor, Offset(w * 0.64f, 0f), Offset(w * 0.56f, h), strokeWidth = 4f)
            }
        }

        // Subtle shift based on fractional coordinate micro-offset for realistic feel
        val offsetX = ((latitude ?: 0.0) * 1000.0 % 1.0).toFloat() * 4f
        val offsetY = ((longitude ?: 0.0) * 1000.0 % 1.0).toFloat() * 4f
        val pinCenter = Offset(cx + offsetX - 2f, cy + offsetY - 2f)

        val haloColor = if (hasFix) TealGps.copy(alpha = 0.24f) else WarningGold.copy(alpha = 0.22f)
        drawCircle(haloColor, radius = w * 0.20f, center = pinCenter)

        val rad = Math.toRadians((azimuthDegrees - 90f).toDouble())
        val needleLen = w * 0.36f
        val nx = pinCenter.x + (cos(rad) * needleLen).toFloat()
        val ny = pinCenter.y + (sin(rad) * needleLen).toFloat()
        drawLine(
            color = if (style == MapTileStyle.LIGHT_CARTO) Color(0xFF0F766E) else TealGps,
            start = pinCenter,
            end = Offset(nx, ny),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        drawCircle(Color.White, radius = w * 0.088f, center = pinCenter)
        drawCircle(AmberSignal, radius = w * 0.062f, center = pinCenter)
    }
}
