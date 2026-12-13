package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import com.greenaltambe.folium.data.preferences.ReaderThemes
import com.greenaltambe.folium.data.preferences.ThemeMode

private const val ROUND = 2_800L // one writing of the page

/** The colours a page is read in: its paper, and its ink. */
@Composable
fun rememberPageColors(): Pair<Color, Color> {
    val container = (LocalContext.current.applicationContext as FoliumApplication).container
    val preferences by remember(container) {
        container.readerPreferencesRepository.preferencesFlow
    }.collectAsState(ReaderPreferences())
    val themes by remember(container) {
        container.readerThemeRepository.observeThemes()
    }.collectAsState(ReaderThemes.builtIn)
    val dark = when (preferences.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val id = if (dark) preferences.darkThemeId else preferences.lightThemeId
    val theme = themes.firstOrNull { it.id == id } ?: ReaderThemes.find(id)
    // the book's own colours are not known before it is open: ordinary paper stands in
    return Color(theme.backgroundColor ?: android.graphics.Color.WHITE) to
            Color(theme.textColor ?: android.graphics.Color.BLACK)
}

/** One line of the page: where it begins and ends, as shares of the column. */
private class Line(val from: Float, val to: Float, val gap: Boolean = false)

// Three justified paragraphs: each starts in from the margin and stops short of it, and every
// line between runs the whole measure
private val page = buildList {
    listOf(4 to 0.62f, 5 to 0.38f, 3 to 0.74f).forEachIndexed { paragraph, (full, last) ->
        add(Line(0.08f, 1f, gap = paragraph > 0))
        repeat(full - 1) { add(Line(0f, 1f)) }
        add(Line(0f, last))
    }
}
private val written = page.map { it.to - it.from }.sum()

/**
 * Shown while a book is read in: a page of lines, with nothing to read, that ink themselves in
 * one after another. It keeps time by the clock, so that one taking over from another carries
 * on where it was.
 */
@Composable
fun BookTextLoader(ink: Color, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { now = it }
    }

    Canvas(modifier.fillMaxSize().semantics { contentDescription = "Opening the book" }) {
        val wide = minOf(size.width - 72.dp.toPx(), 340.dp.toPx())
        val left = (size.width - wide) / 2
        val high = 6.dp.toPx()
        val apart = 22.dp.toPx()
        val between = 12.dp.toPx() // more, from one paragraph to the next
        val round = CornerRadius(high / 2)
        val tall = apart * (page.size - 1) + between * page.count { it.gap } + high

        val at = (now % ROUND) / ROUND.toFloat()
        var pen = (at / 0.82f).coerceAtMost(1f) * written // then a rest with the page full
        val leaving = ((at - 0.88f) / 0.12f).coerceIn(0f, 1f) // and it fades to start again

        var y = (size.height - tall) / 2
        page.forEachIndexed { index, line ->
            if (line.gap) y += between
            val start = left + wide * line.from
            val length = wide * (line.to - line.from)
            drawRoundRect(ink.copy(alpha = 0.07f), Offset(start, y), Size(length, high), round)

            val done = pen / (line.to - line.from)
            if (done > 0f) {
                // the newest of the ink is still coming through
                val soft = 36.dp.toPx()
                val tip = start + (length + soft) * done.coerceAtMost(1f)
                val shade = ink.copy(alpha = 0.2f * (1f - leaving))
                drawRoundRect(
                    Brush.horizontalGradient(
                        listOf(shade, shade.copy(alpha = 0f)), startX = tip - soft, endX = tip,
                    ),
                    Offset(start, y), Size(length, high), round,
                )
            }
            pen -= line.to - line.from
            y += apart
        }
    }
}
