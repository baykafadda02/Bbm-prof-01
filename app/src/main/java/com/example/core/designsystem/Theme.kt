package com.example.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = BbmNavy,
    onPrimary = Color.White,
    primaryContainer = BbmNavySoft,
    onPrimaryContainer = BbmNavy,
    secondary = BbmTeal,
    onSecondary = Color.White,
    secondaryContainer = BbmTealContainer,
    onSecondaryContainer = BbmTeal,
    tertiary = BbmGold,
    onTertiary = Color.White,
    tertiaryContainer = BbmGoldSoft,
    onTertiaryContainer = BbmGoldDark,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.65f),
    error = StatusMissingFg,
    errorContainer = StatusMissingBg,
    onError = Color.White,
    onErrorContainer = StatusMissingFg,
)

private val DarkColors = darkColorScheme(
    primary = BbmTealLight,
    onPrimary = BbmNavyDark,
    primaryContainer = Color(0xFF173D28),
    onPrimaryContainer = Color(0xFFCCF5DD),
    secondary = BbmGold,
    onSecondary = BbmNavyDark,
    secondaryContainer = Color(0xFF3A2C12),
    onSecondaryContainer = Color(0xFFFDE6B3),
    tertiary = BbmGold,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.6f),
    error = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF4C1414),
    onError = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFEE2E2),
)

val BbmShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun BbmProfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BbmTypography,
            shapes = BbmShapes,
            content = content,
        )
    }
}
