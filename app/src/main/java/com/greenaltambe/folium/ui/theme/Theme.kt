package com.greenaltambe.folium.ui.theme

import com.greenaltambe.folium.data.preferences.AppTheme
import com.greenaltambe.folium.data.preferences.AppColours
import com.greenaltambe.folium.data.preferences.AppPalette
import android.content.Context
import androidx.compose.runtime.SideEffect
import kotlin.math.PI
import androidx.compose.material3.ColorScheme
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.greenaltambe.folium.FoliumApplication
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val MonochromeDark = darkColorScheme(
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

private val MonochromeLight = lightColorScheme(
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

private val BookDark = darkColorScheme(
    primary = BookBlueLight,
    onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF0C5368),
    onPrimaryContainer = Color(0xFFC6EEFA),
    inversePrimary = BookBlue,
    secondary = Color(0xFFB2CBD3),
    onSecondary = Color(0xFF1D343B),
    secondaryContainer = Color(0xFF344A52),
    onSecondaryContainer = Color(0xFFCEE7EF),
    tertiary = RibbonLight,
    onTertiary = Color(0xFF5F1606),
    tertiaryContainer = Color(0xFF7F2C18),
    onTertiaryContainer = Color(0xFFFFDBD2),
    background = Color(0xFF0F1416),
    onBackground = Color(0xFFDFE4E6),
    surface = Color(0xFF0F1416),
    onSurface = Color(0xFFDFE4E6),
    surfaceVariant = Color(0xFF40494C),
    onSurfaceVariant = Color(0xFFC0C9CC),
    surfaceContainerLowest = Color(0xFF0A0F11),
    surfaceContainerLow = Color(0xFF171D1F),
    surfaceContainer = Color(0xFF1B2123),
    surfaceContainerHigh = Color(0xFF252B2E),
    surfaceContainerHighest = Color(0xFF303639),
    inverseSurface = Color(0xFFDFE4E6),
    inverseOnSurface = Color(0xFF2C3133),
    outline = Color(0xFF8A9396),
    outlineVariant = Color(0xFF40494C),
)

private val BookLight = lightColorScheme(
    primary = BookBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBFEAF6),
    onPrimaryContainer = Color(0xFF062F3B),
    inversePrimary = BookBlueLight,
    secondary = Color(0xFF4A626B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E7ED),
    onSecondaryContainer = Color(0xFF0F252D),
    tertiary = Ribbon,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBD2),
    onTertiaryContainer = Color(0xFF3B0A01),
    background = Color(0xFFF7FAFB),
    onBackground = Color(0xFF171D1F),
    surface = Color(0xFFF7FAFB),
    onSurface = Color(0xFF171D1F),
    surfaceVariant = Color(0xFFDCE5E8),
    onSurfaceVariant = Color(0xFF40494C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6F7),
    surfaceContainer = Color(0xFFEBF1F3),
    surfaceContainerHigh = Color(0xFFE5ECEE),
    surfaceContainerHighest = Color(0xFFDFE7E9),
    inverseSurface = Color(0xFF2C3133),
    inverseOnSurface = Color(0xFFECF2F3),
    outline = Color(0xFF70797C),
    outlineVariant = Color(0xFFC0C9CC),
)

// the choice made in the library's settings, followed wherever the theme is used. The last one
// seen is kept, so that a screen made anew does not show the usual colours first
private var lastColours = AppColours()

@Composable
private fun chosenColours(): AppColours {
    val app = LocalContext.current.applicationContext as? FoliumApplication ?: return lastColours
    val flow = remember(app) { app.container.readerPreferencesRepository.appColoursFlow }
    val colours = flow.collectAsState(initial = lastColours).value
    SideEffect { lastColours = colours }
    return colours
}

@Composable
private fun appTheme(): AppTheme {
    val app = LocalContext.current.applicationContext as? FoliumApplication
        ?: return AppTheme.SYSTEM
    val flow = remember(app) { app.container.readerPreferencesRepository.appThemeFlow }
    return flow.collectAsState(initial = AppTheme.SYSTEM).value
}

/** Whether the app is dark: as chosen, or as the phone is. */
@Composable
fun appDark(): Boolean = when (appTheme()) {
    AppTheme.SYSTEM -> isSystemInDarkTheme()
    AppTheme.LIGHT -> false
    AppTheme.DARK, AppTheme.BLACK -> true
}

/** Whether this phone can take colours from its wallpaper. */
val hasWallpaperColours = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

private fun grown(seed: Int, dark: Boolean): ColorScheme {
    val (hue, strength) = hueAndStrength(seed)
    val main = strength.coerceAtMost(56.0) // a grey stays grey
    fun a(l: Int) = Color(tone(hue, main, l.toDouble()))
    fun b(l: Int) = Color(tone(hue, main / 3, l.toDouble()))
    fun c(l: Int) = Color(tone(hue + PI / 3, main / 2, l.toDouble()))
    fun n(l: Int) = Color(tone(hue, minOf(main, 5.0), l.toDouble()))
    fun v(l: Int) = Color(tone(hue, minOf(main, 10.0), l.toDouble()))
    return if (dark) darkColorScheme(
        primary = a(80), onPrimary = a(20), primaryContainer = a(30), onPrimaryContainer = a(90),
        inversePrimary = a(40),
        secondary = b(80), onSecondary = b(20), secondaryContainer = b(30),
        onSecondaryContainer = b(90),
        tertiary = c(80), onTertiary = c(20), tertiaryContainer = c(30), onTertiaryContainer = c(90),
        background = n(6), onBackground = n(90), surface = n(6), onSurface = n(90),
        surfaceVariant = v(30), onSurfaceVariant = v(80),
        surfaceContainerLowest = n(4), surfaceContainerLow = n(10), surfaceContainer = n(12),
        surfaceContainerHigh = n(17), surfaceContainerHighest = n(22),
        inverseSurface = n(90), inverseOnSurface = n(20), outline = v(60), outlineVariant = v(30),
    ) else lightColorScheme(
        primary = a(40), onPrimary = a(100), primaryContainer = a(90), onPrimaryContainer = a(10),
        inversePrimary = a(80),
        secondary = b(40), onSecondary = b(100), secondaryContainer = b(90),
        onSecondaryContainer = b(10),
        tertiary = c(40), onTertiary = c(100), tertiaryContainer = c(90), onTertiaryContainer = c(10),
        background = n(98), onBackground = n(10), surface = n(98), onSurface = n(10),
        surfaceVariant = v(90), onSurfaceVariant = v(30),
        surfaceContainerLowest = n(100), surfaceContainerLow = n(96), surfaceContainer = n(94),
        surfaceContainerHigh = n(92), surfaceContainerHighest = n(90),
        inverseSurface = n(20), inverseOnSurface = n(95), outline = v(50), outlineVariant = v(80),
    )
}

/** The app's colours, for the theme itself and for showing what a choice would look like. */
fun appColors(context: Context, colours: AppColours, dark: Boolean, black: Boolean): ColorScheme {
    val palette = colours.palette
    val scheme = when {
        palette == AppPalette.MONOCHROME -> if (dark) MonochromeDark else MonochromeLight
        palette == AppPalette.CUSTOM -> grown(colours.custom, dark)
        palette.seed != null -> grown(palette.seed, dark)
        palette == AppPalette.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> BookDark
        else -> BookLight
    }
    // the raised surfaces stay a little lighter, so cards can still be told apart
    return if (!dark || !black) scheme else scheme.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0B0B0C),
        surfaceContainer = Color(0xFF101112),
        surfaceContainerHigh = Color(0xFF191A1C),
        surfaceContainerHighest = Color(0xFF242528),
    )
}

@Composable
fun FoliumTheme(
    darkTheme: Boolean = appDark(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colours = chosenColours()
    val black = appTheme() == AppTheme.BLACK
    // growing a scheme is some work, and the theme is read all over
    val colorScheme = remember(context, colours, darkTheme, black) {
        appColors(context, colours, darkTheme, black)
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.standard(),
        typography = Typography,
        content = content
    )
}
