package com.greenaltambe.folium.ui.reader.components

import kotlin.math.abs
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import android.os.SystemClock
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
 * Shown while a book is read in, as pages of lines being written or as leaves turning over,
 * whichever is chosen. [ink] and [paper] are the page's own, so it suits any theme.
 */
@Composable
fun BookTextLoader(ink: Color, paper: Color, modifier: Modifier = Modifier) {
    val container = (LocalContext.current.applicationContext as FoliumApplication).container
    // nothing until it is known, rather than one kind flashing before the other. Once known it
    // is remembered, as one loader takes over from another and must not blink as it does
    val turning by remember(container) {
        container.readerPreferencesRepository.turningLoaderFlow
    }.collectAsState(lastTurning)
    SideEffect { lastTurning = turning }

    // drawn about the middle of the screen wherever it is put, so that it stays still as the
    // screens beneath it change
    var shift by remember { mutableStateOf<Offset?>(null) }
    val placed = modifier.onGloballyPositioned {
        val screen = it.findRootCoordinates().size
        val at = it.positionInRoot()
        shift = Offset(
            screen.width / 2f - at.x - it.size.width / 2f,
            screen.height / 2f - at.y - it.size.height / 2f,
        )
    }
    when (turning) {
        true -> TurningPages(ink, paper, { shift }, placed)
        false -> WritingLines(ink, { shift }, placed)
        null -> Unit
    }
}

private var lastTurning: Boolean? = null

/**
 * A page of lines, with nothing to read, that ink themselves in
 * one after another. It keeps time by the clock, so that one taking over from another carries
 * on where it was.
 */
@Composable
private fun WritingLines(ink: Color, shift: () -> Offset?, modifier: Modifier = Modifier) {
    val now = frameClock()

    Canvas(modifier.fillMaxSize().semantics { contentDescription = "Opening the book" }) {
        val (dx, dy) = shift() ?: return@Canvas
        translate(dx, dy) {
            val wide = minOf(size.width - 72.dp.toPx(), 340.dp.toPx())
            val left = (size.width - wide) / 2
            val high = 6.dp.toPx()
            val apart = 22.dp.toPx()
            val between = 12.dp.toPx() // more, from one paragraph to the next
            val round = CornerRadius(high / 2)
            val tall = apart * (page.size - 1) + between * page.count { it.gap } + high

            val at = (now.value % ROUND) / ROUND.toFloat()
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
}

/** The time of the frame being drawn. */
@Composable
private fun frameClock(): State<Long> {
    // frames are timed by this same clock, so the first drawing is already in step
    val now = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { now.longValue = it }
    }
    return now
}

// gathers speed gently and keeps enough of it to start and land without creeping, which
// would shimmer where the leaf lies almost over the page beneath
private val Turning = CubicBezierEasing(0.35f, 0.15f, 0.65f, 0.85f)

private const val TURN = 1_100L // one leaf, and the rest after it
private const val MOVING = 0.85f // the share of that in which it moves

/** An open book drawn in line, its leaves going over from right to left one after another. */
@Composable
private fun TurningPages(
    ink: Color,
    paper: Color,
    shift: () -> Offset?,
    modifier: Modifier = Modifier,
) {
    val now = frameClock()

    Canvas(modifier.fillMaxSize().semantics { contentDescription = "Opening the book" }) {
        val (dx, dy) = shift() ?: return@Canvas
        translate(dx, dy) {
            // half the book: one page
            val wide = minOf(size.width / 2 - 56.dp.toPx(), 104.dp.toPx(), size.height * 0.3f)
            val high = wide * 1.25f
            val spine = size.width / 2
            val top = (size.height - high) / 2
            val foot = top + high
            val bow = 10.dp.toPx() // how the pages curve up from the spine

            // every line is the same pen, so that it reads as a drawing. The colours are solid: a
            // leaf that lands lies exactly over the page, and see-through lines would darken there
            val line = ink.copy(alpha = 0.55f).compositeOver(paper)
            val print = ink.copy(alpha = 0.3f).compositeOver(paper)
            val pen = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

            // a leaf reaching [out] sideways from the spine, its far side raised by [lift]
            fun leaf(out: Float, lift: Float) {
                val far = spine + out
                val middle = spine + out / 2
                val shape = Path().apply {
                    moveTo(spine, top)
                    quadraticTo(middle, top - bow - lift, far, top - lift)
                    lineTo(far, foot - lift)
                    quadraticTo(middle, foot - bow - lift, spine, foot)
                    close()
                }
                drawPath(shape, paper) // hides what is beneath, and nothing more
                drawPath(shape, line, style = pen)

                // a few strokes for print, which narrow with the leaf
                // faded as the leaf comes edge-on, where they would crowd into flickering dots
                val ink = lerp(paper, print, (abs(out) / wide * 3 - 0.3f).coerceIn(0f, 1f))
                repeat(4) { row ->
                    val y = top + high * (0.22f + 0.18f * row)
                    val end = if (row == 3) 0.52f else 0.8f
                    fun x(u: Float) = spine + out * u
                    fun rise(u: Float) = y - lift * u - bow * 2 * u * (1 - u)
                    drawPath(
                        Path().apply {
                            moveTo(x(0.2f), rise(0.2f))
                            val half = (0.2f + end) / 2
                            quadraticTo(
                                x(half), 2 * rise(half) - (rise(0.2f) + rise(end)) / 2,
                                x(end), rise(end),
                            )
                        },
                        ink,
                        style = pen,
                    )
                }
            }

            // the cover, one line round the sides and foot of the pages
            val rim = 7.dp.toPx()
            drawPath(
                Path().apply {
                    moveTo(spine - wide - rim, top + rim)
                    lineTo(spine - wide - rim, foot + rim)
                    quadraticTo(spine - wide / 2, foot - bow + rim, spine, foot + rim)
                    quadraticTo(spine + wide / 2, foot - bow + rim, spine + wide + rim, foot + rim)
                    lineTo(spine + wide + rim, top + rim)
                },
                line,
                style = pen,
            )
            leaf(-wide, 0f)
            leaf(wide, 0f)

            // one leaf at a time, from lying right to lying left, then a moment with the book still.
            // Landed, it is the left page itself, so it is not drawn again on top
            val gone = (now.value % TURN) / (TURN * MOVING)
            if (gone < 1f) {
                val angle = Turning.transform(gone) * PI.toFloat()
                leaf(wide * cos(angle), sin(angle) * 12.dp.toPx())
            }
        }
    }
}
