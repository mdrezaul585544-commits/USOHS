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

private val LightColorScheme = lightColorScheme(
    primary = PulseBluePrimary,
    onPrimary = Color.White,
    primaryContainer = PulseSoftBlueContainer,
    onPrimaryContainer = PulseOnSoftBlue,
    secondary = PulseCyanAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F5FF),
    onSecondaryContainer = Color(0xFF003549),
    tertiary = PulseOnlineGreen,
    onTertiary = Color.White,
    background = PulseLightBackground,
    onBackground = PulseLightTextPrimary,
    surface = PulseLightBackground,
    onSurface = PulseLightTextPrimary,
    surfaceVariant = PulseLightSurfaceVariant,
    onSurfaceVariant = PulseLightTextSecondary,
    surfaceContainerLow = PulseIceSurface,
    surfaceContainer = PulseLightSurfaceVariant,
    outline = PulseLightOutline,
    outlineVariant = Color(0xFFE6ECF5),
    error = PulseUnreadRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = PulseBluePrimaryDark,
    onPrimary = Color(0xFF00245E),
    primaryContainer = PulseSoftBlueContainerDark,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = PulseCyanAccent,
    onSecondary = Color(0xFF003548),
    secondaryContainer = Color(0xFF0B3A52),
    onSecondaryContainer = Color(0xFFC3EDFF),
    tertiary = PulseOnlineGreen,
    onTertiary = Color(0xFF003915),
    background = PulseDarkBackground,
    onBackground = PulseDarkTextPrimary,
    surface = PulseDarkSurface,
    onSurface = PulseDarkTextPrimary,
    surfaceVariant = PulseDarkSurfaceVariant,
    onSurfaceVariant = PulseDarkTextSecondary,
    surfaceContainerLow = PulseDarkSurface,
    surfaceContainer = PulseDarkSurfaceVariant,
    outline = PulseDarkOutline,
    outlineVariant = Color(0xFF222B3B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val PulseShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content
    )
}
