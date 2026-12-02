package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateDeep.copy(alpha = 0.80f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (stampConfig.showMiniMap) {
                MiniRadarMapCanvas(
                    azimuthDegrees = telemetry.azimuthDegrees,
                    hasFix = telemetry.hasFix,
                    modifier = Modifier.size(76.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                if (stampConfig.groupTag.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AmberSignal.copy(alpha = 0.22f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "# ${stampConfig.groupTag.trim()}",
                            color = AmberSignal,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Text(
                    text = telemetry.headlineLocation,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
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

@Composable
fun MiniRadarMapCanvas(
    azimuthDegrees: Float,
    hasFix: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF112430))
            .border(1.dp, TealGps.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Coordinate grid lines
        val gridColor = Color(0xFF9EB3C2).copy(alpha = 0.16f)
        val step = w / 4f
        for (i in 1..3) {
            drawLine(gridColor, Offset(step * i, 0f), Offset(step * i, h), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, step * i), Offset(w, step * i), strokeWidth = 1f)
        }

        // Radar rings
        val ringColor = TealGps.copy(alpha = 0.30f)
        drawCircle(ringColor, radius = w * 0.34f, center = Offset(cx, cy), style = Stroke(width = 1.5f))
        drawCircle(ringColor, radius = w * 0.18f, center = Offset(cx, cy), style = Stroke(width = 1.5f))

        // Accuracy halo
        val haloColor = if (hasFix) TealGps.copy(alpha = 0.22f) else WarningGold.copy(alpha = 0.20f)
        drawCircle(haloColor, radius = w * 0.22f, center = Offset(cx, cy))

        // Compass needle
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

        // Center Pin
        drawCircle(Color.White, radius = w * 0.085f, center = Offset(cx, cy))
        drawCircle(AmberSignal, radius = w * 0.06f, center = Offset(cx, cy))
    }
}
