package com.greenaltambe.folium.ui.library.components

import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.greenaltambe.folium.ui.reader.components.BookTextLoader
import com.greenaltambe.folium.ui.reader.components.rememberPageColors
import kotlin.math.pow
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val SWUNG_OPEN = 100f // degrees the cover ends at, past upright and out of sight
private const val LONGEST_WAIT = 4_000L // the cover opens by then, ready or not

/** The book being opened or put back, if one is. It outlives the library, which the reader replaces. */
@Stable
class BookOpeningState {
    var taken by mutableStateOf<TakenBook?>(null)
        private set
    var ready by mutableStateOf(false) // the reader has its first page up
        private set
    var lifted by mutableStateOf<String?>(null) // the book whose place on the shelf is empty

    var closing by mutableStateOf(false) // on its way back to the shelf
        private set
    var readerGone by mutableStateOf(false) // and the shelf is all there is beneath
        private set

    // the book that was last read from the shelf, and so can go back to its place there
    var from by mutableStateOf<TakenBook?>(null)
        private set

    // where its place on the shelf is now, which sorting may have moved
    var spot by mutableStateOf<Rect?>(null)
        private set

    fun placed(uri: String, copy: String, bounds: Rect) {
        if (uri == from?.book?.uri && copy == from?.copy) spot = bounds
    }

    /** Whether this place on the shelf stands empty, its book being out. */
    fun emptied(uri: String, copy: String) = lifted == uri && (from?.copy ?: copy) == copy

    fun take(book: TakenBook) {
        spot = null
        ready = false
        closing = false
        from = book
        taken = book
    }

    fun pageShown() {
        ready = true
    }

    /** The reader is being left: the book it came from goes back, if it came from the shelf. */
    fun close() {
        val book = from ?: return
        closing = true
        readerGone = false
        lifted = book.book.uri
        taken = book.copy(stage = 0f)
    }

    /** A book opened some other way has no place on the shelf to go back to. */
    fun forget() {
        from = null
    }

    fun readerLeft() {
        readerGone = true
    }

    fun hide(uri: String) {
        lifted = uri
    }

    /** The book is back in place: the real one may show beneath the one that brought it. */
    fun land() {
        lifted = null
    }

    fun done() {
        closing = false
        lifted = null
        taken = null
    }
}

val LocalBookOpening = staticCompositionLocalOf { BookOpeningState() }

/**
 * The book taken off the shelf, over everything else. It grows to fill the screen as its cover
 * swings open onto a page being written, which stays until the reader has the real one ready.
 */
@Composable
fun BookOpening(state: BookOpeningState, onOpen: (String) -> Unit) {
    val taken = state.taken ?: return
    val (paper, ink) = rememberPageColors()
    val closing = state.closing
    // going back runs the same way in reverse, from the open end
    val grow = remember(taken, closing) { Animatable(if (closing) 1f else 0f) }
    val veil = remember(taken, closing) { Animatable(if (closing) 0f else 1f) } // the page's
    var asked by remember(taken) { mutableStateOf(false) } // the reader has been sent for
    var landed by remember(taken, closing) { mutableStateOf(false) }
    // until its picture is there, the book taken up is only a blank: the one on the shelf stays
    var pictured by remember(taken.book.uri) { mutableStateOf(taken.book.coverPath == null) }
    val handOver = remember(taken, closing) { Animatable(1f) } // this layer's, at the very end
    var origin by remember { mutableStateOf(Offset.Zero) }
    var screen by remember { mutableStateOf(IntSize.Zero) }
    val open by rememberUpdatedState(onOpen)

    LaunchedEffect(taken, closing) {
        if (closing) {
            veil.animateTo(1f, tween(120)) // over the page that was being read
            // only once that is off the screen may the page shrink, or it shows around it
            withTimeoutOrNull(700) { snapshotFlow { state.readerGone }.first { it } }
            grow.animateTo(0f, tween(620, easing = FastOutSlowInEasing))
            // one gives way to the other, so that nothing jumps where they differ
            landed = true
            state.land()
            handOver.animateTo(0f, tween(160))
            state.done()
            return@LaunchedEffect
        }
        withTimeoutOrNull(250) { snapshotFlow { pictured }.first { it } }
        pictured = true // long enough: it comes as it is
        grow.animateTo(1f, tween(720, easing = FastOutSlowInEasing))
        asked = true
        open(taken.book.uri)
        withTimeoutOrNull(LONGEST_WAIT) { snapshotFlow { state.ready }.first { it } }
        delay(80) // for the page to be drawn
        veil.animateTo(0f, tween(450))
        state.done()
    }
    // once the reader is on its way, Back is the reader's to deal with
    BackHandler(enabled = !asked && !closing, onBack = state::done)

    val density = LocalDensity.current
    // where the whole book stood, spine and all, within this layer
    val from = (state.spot ?: taken.bounds).translate(-origin.x, -origin.y)
    val deep = thickness(taken.book.sizeBytes)
    val spine = if (taken.spined) with(density) { deep.toPx() } else 0f
    val cover = Rect(from.left + spine, from.top, from.right, from.bottom) // and its front

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (closing || pictured) handOver.value else 0f }
            .onGloballyPositioned {
                origin = it.positionInRoot()
                screen = it.size
            }
            .pointerInput(Unit) { // nothing under it may be touched
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
    ) {
        if (screen == IntSize.Zero) return@Box
        // only now that there is a book here to see may the one on the shelf go
        SideEffect { if (!landed && (closing || pictured)) state.hide(taken.book.uri) }
        // the shelf's shadow under the book, which comes back as it lands: the real one is not
        // there to cast it until the hand-over, and appearing all at once would show
        if (closing && taken.spined) Box(
            Modifier.fillMaxSize().drawBehind {
                val strength = (1f - grow.value / 0.35f).coerceIn(0f, 1f)
                if (strength > 0f) translate(from.left, from.top) {
                    shade(Size(from.width, from.height), strength)
                }
            }
        )
        // the page, full size from the start, seen through a window the size of the book
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = grow.value
                    val full = Rect(0f, 0f, size.width, size.height)
                    val window = lerp(cover, full, p)
                    clip = true
                    shape = object : Shape {
                        override fun createOutline(
                            size: Size, layoutDirection: LayoutDirection, density: Density,
                        ): Outline {
                            if (taken.spined) return Outline.Rectangle(window)
                            // rounded as the grid cover is, squaring off as it fills the screen
                            fun corner(dp: Int) =
                                CornerRadius(with(density) { dp.dp.toPx() } * (1f - p))
                            return Outline.Rounded(
                                RoundRect(window, corner(4), corner(12), corner(12), corner(4))
                            )
                        }
                    }
                    alpha = veil.value
                }
                .background(paper)
        ) {
            // nothing is loading on the way back: the page is simply blank
            if (!closing) BookTextLoader(ink, paper)
        }

        // a cover the width of the screen, so that its picture stays sharp as it grows
        val wide = screen.width.toFloat()
        // the shape of the front on the shelf, which a spine makes narrower than the grid's 2:3, so
        // that the picture is cropped the same and not squeezed to fit
        val high = if (cover.width > 0f) wide * cover.height / cover.width else wide * 1.5f
        val coverSize = with(density) { Modifier.size(wide.toDp(), high.toDp()) }
        // shrunk onto the shelf to begin with, then stretched to the whole screen
        Box(
            coverSize.graphicsLayer {
                val p = grow.value
                val lifted = 1f + 0.04f * taken.stage * (1f - p)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = lerp(cover.width / wide, 1f, p) * lifted
                scaleY = lerp(cover.height / high, screen.height / high, p) * lifted
                translationX = lerp(cover.left, 0f, p)
                translationY = lerp(cover.top, 0f, p)
            }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = grow.value
                        // it opens as it comes, slowly at first; shutting, it goes evenly
                        val swung = if (closing) p else p.pow(1.5f)
                        transformOrigin = TransformOrigin(0f, 0.5f) // hinged at the spine
                        // shutting, it starts from upright: any further and its edge alone flashes
                        val furthest = if (closing) 90f else SWUNG_OPEN
                        rotationY = -lerp(OPENING * taken.stage, furthest, swung)
                        cameraDistance = 40f * density.density
                        // coming back it shows sooner, rather than appearing all at once
                        alpha = ((1f - p) / if (closing) 0.45f else 0.2f).coerceIn(0f, 1f)
                    }
            ) {
                // a grid cover's corners, made large so that they are right once shrunk
                val shape = if (taken.spined) coverShape else with(wide / cover.width) {
                    RoundedCornerShape(
                        topStart = 4.dp * this, bottomStart = 4.dp * this,
                        topEnd = 12.dp * this, bottomEnd = 12.dp * this,
                    )
                }
                Cover(
                    taken.book, Modifier.fillMaxSize(), mark = taken.mark, shape = shape,
                    onPicture = { pictured = true },
                )
                // the spine goes wherever the front does
                val across = wide * spine / cover.width
                if (taken.spined) Spine(
                    taken.book,
                    Modifier
                        .offset { IntOffset(-across.roundToInt(), 0) }
                        .size(with(density) { across.toDp() }, with(density) { high.toDp() }),
                )
            }
        }
    }
}
