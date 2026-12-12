package com.greenaltambe.folium.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = OffWhite,
    onPrimary = Color(0xFF1B1C1E),
    primaryContainer = Color(0xFF45464A),
    onPrimaryContainer = Color(0xFFF2F2F3),
    inversePrimary = Charcoal,
    secondary = Color(0xFFC6C6CA),
    onSecondary = Color(0xFF2F3033),
    secondaryContainer = Color(0xFF3D3E42),
    onSecondaryContainer = Color(0xFFE4E4E6),
    tertiary = Color(0xFFD4D4D7),
    onTertiary = Color(0xFF2F3033),
    tertiaryContainer = Color(0xFF47484C),
    onTertiaryContainer = Color(0xFFF2F2F3),
    background = Color(0xFF111214),
    onBackground = Color(0xFFE4E4E6),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFE4E4E6),
    surfaceVariant = Color(0xFF45464A),
    onSurfaceVariant = Color(0xFFC6C6CA),
    surfaceContainerLowest = Color(0xFF0C0D0E),
    surfaceContainerLow = Color(0xFF191A1C),
    surfaceContainer = Color(0xFF1D1E21),
    surfaceContainerHigh = Color(0xFF27282B),
    surfaceContainerHighest = Color(0xFF323336),
    inverseSurface = Color(0xFFE4E4E6),
    inverseOnSurface = Color(0xFF303134),
    outline = Color(0xFF909195),
    outlineVariant = Color(0xFF45464A),
)

private val LightColorScheme = lightColorScheme(
    primary = Charcoal,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCDCDF),
    onPrimaryContainer = Color(0xFF1B1C1E),
    inversePrimary = OffWhite,
    secondary = Color(0xFF5C5D61),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E0E3),
    onSecondaryContainer = Color(0xFF1B1C1E),
    tertiary = Color(0xFF47484C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8D8DB),
    onTertiaryContainer = Color(0xFF1B1C1E),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF1B1C1E),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF1B1C1E),
    surfaceVariant = Color(0xFFE4E4E6),
    onSurfaceVariant = Color(0xFF48494D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F5F6),
    surfaceContainer = Color(0xFFF0F0F1),
    surfaceContainerHigh = Color(0xFFEAEAEC),
    surfaceContainerHighest = Color(0xFFE4E4E6),
    inverseSurface = Color(0xFF303134),
    inverseOnSurface = Color(0xFFF2F2F3),
    outline = Color(0xFF77787C),
    outlineVariant = Color(0xFFC8C8CB),
)

@Composable
fun FoliumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Android 12+ can take colours from the wallpaper instead; off so the app keeps its own colour
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = Typography,
        content = content
    )
}