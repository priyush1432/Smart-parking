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

private val DarkColorScheme = darkColorScheme(
    primary = SnowWhite,
    onPrimary = Obsidian,
    primaryContainer = Graphite,
    onPrimaryContainer = SnowWhite,
    secondary = StatusAvailable,
    onSecondary = Obsidian,
    secondaryContainer = StatusAvailableDarkSoft,
    onSecondaryContainer = StatusAvailable,
    tertiary = StatusUnverified,
    onTertiary = SnowWhite,
    background = Obsidian,
    onBackground = SnowWhite,
    surface = Charcoal,
    onSurface = SnowWhite,
    surfaceVariant = Graphite,
    onSurfaceVariant = MutedTextDark,
    outline = SlateBorderDark,
    outlineVariant = Color(0xFF202833),
    error = StatusFull,
    onError = SnowWhite,
    errorContainer = StatusFullDarkSoft,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val LightColorScheme = lightColorScheme(
    primary = Obsidian,
    onPrimary = SnowWhite,
    primaryContainer = Color(0xFFEAEEF3),
    onPrimaryContainer = Obsidian,
    secondary = AiAccent,
    onSecondary = SnowWhite,
    secondaryContainer = StatusAvailableSoft,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = StatusUnverified,
    onTertiary = SnowWhite,
    background = MistSurface,
    onBackground = Obsidian,
    surface = SoftCardLight,
    onSurface = Obsidian,
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = MutedTextLight,
    outline = SlateBorderLight,
    outlineVariant = Color(0xFFEBF0F5),
    error = StatusFull,
    onError = SnowWhite,
    errorContainer = StatusFullSoft,
    onErrorContainer = Color(0xFF991B1B)
)

val ParkingShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ParkingSpaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ParkingShapes,
        content = content
    )
}
