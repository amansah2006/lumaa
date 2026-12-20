package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LumaDarkColorScheme = darkColorScheme(
    primary = LumaRose,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3F1320),
    onPrimaryContainer = Color(0xFFFFD8DF),
    secondary = LumaIndigo,
    onSecondary = Color.White,
    secondaryContainer = LumaIndigoSoftDark,
    onSecondaryContainer = Color(0xFFDCE0FF),
    tertiary = LumaAmber,
    onTertiary = Color(0xFF1A1205),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF242834),
    outline = DarkOutline,
    outlineVariant = DarkOutlineStrong,
    error = Color(0xFFFF6B6B),
    onError = Color.White,
)

private val LumaLightColorScheme = lightColorScheme(
    primary = LumaRose,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6EB),
    onPrimaryContainer = Color(0xFF5D081D),
    secondary = LumaIndigo,
    onSecondary = Color.White,
    secondaryContainer = LumaIndigoSoftLight,
    onSecondaryContainer = Color(0xFF1B1F68),
    tertiary = LumaAmber,
    onTertiary = Color(0xFF2B1800),
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceContainer,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE9EBF1),
    outline = LightOutline,
    outlineVariant = LightOutlineStrong,
    error = LumaError,
    onError = Color.White,
)

val LumaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LumaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LumaDarkColorScheme else LumaLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = LumaShapes,
        content = content
    )
}
