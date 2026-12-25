package com.silkworm.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MulberryGreen = Color(0xFF2F6B4F)
private val MulberryGreenLight = Color(0xFF8CD3AD)
private val SilkSurface = Color(0xFFF6F8F6)
private val SilkCard = Color(0xFFFFFFFF)
private val InkDark = Color(0xFF17201B)
private val InkMuted = Color(0xFF56635B)

private val LightColors = lightColorScheme(
    primary = MulberryGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EEDD),
    onPrimaryContainer = Color(0xFF103725),
    secondary = Color(0xFF4B6356),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8E0),
    onSecondaryContainer = Color(0xFF162B20),
    background = SilkSurface,
    onBackground = InkDark,
    surface = SilkSurface,
    onSurface = InkDark,
    surfaceVariant = Color(0xFFE7EFEA),
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = SilkCard,
    surfaceContainerLow = Color(0xFFF0F4F1),
    surfaceContainer = Color(0xFFEBF0EC),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = MulberryGreenLight,
    onPrimary = Color(0xFF0A3823),
    primaryContainer = Color(0xFF1F513A),
    onPrimaryContainer = Color(0xFFD5EEDD),
    secondary = Color(0xFFB3CCB9),
    onSecondary = Color(0xFF1E3529),
    secondaryContainer = Color(0xFF344B3E),
    onSecondaryContainer = Color(0xFFDCE8E0),
    background = Color(0xFF101512),
    onBackground = Color(0xFFE1E8E3),
    surface = Color(0xFF101512),
    onSurface = Color(0xFFE1E8E3),
    surfaceVariant = Color(0xFF1E2722),
    onSurfaceVariant = Color(0xFFAAB8AF),
    surfaceContainerLowest = Color(0xFF161D19),
    surfaceContainerLow = Color(0xFF1A221E),
    surfaceContainer = Color(0xFF1F2823)
)

@Composable
fun SilkwormTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
