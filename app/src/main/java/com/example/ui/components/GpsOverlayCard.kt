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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GpsTelemetry
import com.example.model.StampConfig
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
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

    BoxWithConstraints(modifier = modifier) {
        val isCompactCard = maxWidth < 340.dp
        val mapSize = if (isCompactCard) 64.dp else 78.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            SlateDeep.copy(alpha = 0.88f),
                            SlateCard.copy(alpha = 0.82f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            TealGps.copy(alpha = 0.22f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(if (isCompactCard) 10.dp else 13.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (stampConfig.showMiniMap) {
                    MiniRadarMapCanvas(
                        azimuthDegrees = telemetry.azimuthDegrees,
                        hasFix = telemetry.hasFix,
                        modifier = Modifier.size(mapSize)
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(if (telemetry.hasFix) TealGps else WarningGold)
                            )
                            Text(
                                text = if (telemetry.hasFix) "LIVE GPS" else "ACQUIRING",
                                color = if (telemetry.hasFix) TealGps else WarningGold,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.8.sp
                            )
                        }

                        if (stampConfig.groupTag.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(AmberSignal.copy(alpha = 0.24f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#${stampConfig.groupTag.trim()}",
                                    color = AmberSignal,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = telemetry.headlineLocation,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactCard) 14.sp else 15.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (stampConfig.showAddress) {
                        val addressLabel = telemetry.fullAddress.ifBlank {
                            if (telemetry.hasFix) "Resolving street address…" else "Waiting for GPS location fix…"
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = addressLabel,
                            color = Color(0xFFDDE7EE),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (stampConfig.showCoordinates) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = telemetry.formattedCoordinates(),
                            color = TealGps,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (metaLine.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = metaLine,
                            color = Color(0xFFB0C4D2),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniRadarMapCanvas(
    azimuthDegrees: Float,
    hasFix: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF10222E))
            .border(1.dp, TealGps.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        val gridColor = Color(0xFF9EB3C2).copy(alpha = 0.16f)
        val step = w / 4f
        for (i in 1..3) {
            drawLine(gridColor, Offset(step * i, 0f), Offset(step * i, h), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, step * i), Offset(w, step * i), strokeWidth = 1f)
        }

        val ringColor = TealGps.copy(alpha = 0.30f)
        drawCircle(ringColor, radius = w * 0.34f, center = Offset(cx, cy), style = Stroke(width = 1.5f))
        drawCircle(ringColor, radius = w * 0.18f, center = Offset(cx, cy), style = Stroke(width = 1.5f))

        val haloColor = if (hasFix) TealGps.copy(alpha = 0.22f) else WarningGold.copy(alpha = 0.20f)
        drawCircle(haloColor, radius = w * 0.22f, center = Offset(cx, cy))

        val rad = Math.toRadians((azimuthDegrees - 90f).toDouble())
        val needleLen = w * 0.38f
        val nx = cx + (cos(rad) * needleLen).toFloat()
        val ny = cy + (sin(rad) * needleLen).toFloat()
        drawLine(
            color = TealGps,
            start = Offset(cx, cy),
            end = Offset(nx, ny),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )

        drawCircle(Color.White, radius = w * 0.085f, center = Offset(cx, cy))
        drawCircle(AmberSignal, radius = w * 0.06f, center = Offset(cx, cy))
    }
}
