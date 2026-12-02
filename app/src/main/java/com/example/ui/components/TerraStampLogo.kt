package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TealGps
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom vector-drawn TerraStamp emblem (camera aperture ring + GPS location pin).
 */
@Composable
fun TerraStampMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SlateDeep)
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        // Outer teal aperture ring
        drawCircle(
            color = TealGps,
            radius = w * 0.43f,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.085f)
        )

        // Subtle shutter blade ticks around inner ring
        for (i in 0 until 6) {
            val angle = Math.toRadians((i * 60.0) - 15.0)
            val r1 = w * 0.25f
            val r2 = w * 0.37f
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(cx + (cos(angle) * r1).toFloat(), cy + (sin(angle) * r1).toFloat()),
                end = Offset(cx + (cos(angle + 0.38) * r2).toFloat(), cy + (sin(angle + 0.38) * r2).toFloat()),
                strokeWidth = w * 0.06f,
                cap = StrokeCap.Round
            )
        }

        // Inner dark lens core
        drawCircle(
            color = Color(0xFF0E2B38),
            radius = w * 0.24f,
            center = Offset(cx, cy)
        )

        // Amber GPS pin silhouette in center
        val pinPath = Path().apply {
            moveTo(cx, cy + h * 0.19f)
            cubicTo(
                cx - w * 0.16f, cy + h * 0.03f,
                cx - w * 0.16f, cy - h * 0.15f,
                cx, cy - h * 0.15f
            )
            cubicTo(
                cx + w * 0.16f, cy - h * 0.15f,
                cx + w * 0.16f, cy + h * 0.03f,
                cx, cy + h * 0.19f
            )
            close()
        }
        drawPath(path = pinPath, color = AmberSignal)
        drawCircle(
            color = Color.White,
            radius = w * 0.055f,
            center = Offset(cx, cy - h * 0.035f)
        )
    }
}

@Composable
fun TerraStampLogo(
    modifier: Modifier = Modifier,
    subtitle: String? = "GPS CAM",
    compact: Boolean = false,
    darkSurface: Boolean = true
) {
    val titleColor = if (darkSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val containerBrush = if (darkSurface) {
        Brush.horizontalGradient(listOf(SlateDeep.copy(alpha = 0.85f), SlateCard.copy(alpha = 0.78f)))
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surface
            )
        )
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(containerBrush)
            .border(
                1.dp,
                if (darkSurface) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TerraStampMark(size = if (compact) 22.dp else 28.dp)

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Terra",
                    color = titleColor,
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 13.sp else 15.sp
                )
                Text(
                    text = "Stamp",
                    color = AmberSignal,
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 13.sp else 15.sp
                )
            }
            if (!compact && !subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = TealGps,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}
