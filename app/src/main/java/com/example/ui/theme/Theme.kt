package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AmberSignal,
    onPrimary = Color.White,
    primaryContainer = AmberSignalSoft,
    onPrimaryContainer = AmberSignal,
    secondary = TealGps,
    onSecondary = SlateDeep,
    secondaryContainer = TealGpsSoft,
    onSecondaryContainer = TealGps,
    background = SlateDeep,
    onBackground = InkPrimaryDark,
    surface = SlateSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = SlateCard,
    onSurfaceVariant = InkSecondaryDark,
    outline = SlateBorder,
    error = ErrorCoral,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = AmberDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5D9),
    onPrimaryContainer = AmberDark,
    secondary = TealDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = TealDark,
    background = LightBackground,
    onBackground = InkPrimaryLight,
    surface = LightSurface,
    onSurface = InkPrimaryLight,
    surfaceVariant = LightCard,
    onSurfaceVariant = InkSecondaryLight,
    outline = LightBorder,
    error = ErrorCoral,
    onError = Color.White
)

val TerraStampShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun TerraStampTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TerraStampTypography,
        shapes = TerraStampShapes,
        content = content
    )
}
