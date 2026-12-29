package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val FaraDarkColorScheme = darkColorScheme(
    primary = FaraSkyBlue,
    secondary = FaraViolet,
    tertiary = FaraEmerald,
    background = FaraDarkBase,
    surface = FaraSlateDark,
    onPrimary = FaraSlateDark,
    onSecondary = FaraSlateDark,
    onTertiary = FaraSlateDark,
    onBackground = FaraTextLight,
    onSurface = FaraTextLight
)

private val FaraLightColorScheme = lightColorScheme(
    primary = FaraSkyBlue,
    secondary = FaraViolet,
    tertiary = FaraEmerald,
    background = FaraLightBase,
    surface = FaraTextLight,
    onPrimary = FaraSlateDark,
    onSecondary = FaraSlateDark,
    onTertiary = FaraSlateDark,
    onBackground = FaraSlateDark,
    onSurface = FaraSlateDark
)

@Composable
fun FaraTimeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FaraDarkColorScheme else FaraLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
