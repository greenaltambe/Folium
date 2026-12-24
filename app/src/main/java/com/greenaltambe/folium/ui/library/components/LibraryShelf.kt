package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.theme.Motion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import com.greenaltambe.folium.data.preferences.ShelfStyle
import com.greenaltambe.folium.FoliumApplication
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import kotlin.math.ceil
import kotlin.math.log10
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.border
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import com.greenaltambe.folium.R
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.Section
import com.greenaltambe.folium.ui.library.ShelfEntry
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.theme.Ribbon
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.drawscope.Stroke

private val SIDE = 26.dp // from the screen's edges to the books, clear of the bookcase's sides
private val GAP = 20.dp // between one book and the next
private val NARROWEST = 92.dp // a book is never narrower than this

private val HEADROOM = 32.dp // above the books in each compartment
private val DEPTH = 22.dp // how much of a board's top is seen
private val STAND = 13.dp // how far forward of the back wall the books stand
private val LIP = 13.dp // the front edge of a board
private val WALL = 15.dp // how much of the bookcase's side walls is seen
internal const val TURN = 10f // degrees a held book turns
internal const val OPENING = 24f // degrees the cover of a held book opens

/**
 * What the bookcase is made of: the wall behind, the darker sides and the boards, which is not all
 * one stuff even in one material.
 */
private class Wood(
    val back: Brush,
    val side: Brush,
    val board: Brush,
    val backShade: Color, // laid over the wall, and over the sides, to set them back
    val sideShade: Color,
    val boardTint: Color, // and over the boards, to set them apart
)

// by night the same case with the lamps down
@Composable
private fun rememberWood(chosen: ShelfStyle, dark: Boolean): Wood {
    val style = if (chosen != ShelfStyle.AUTO) chosen
    else if (dark) ShelfStyle.DARK_WOOD else ShelfStyle.WOOD
    val oak = ImageBitmap.imageResource(R.drawable.wood_oak)
    val walnut = ImageBitmap.imageResource(R.drawable.wood_walnut)
    val scale = LocalDensity.current.density / 2.75f // the grain is the same size on any screen
    return remember(style, oak, walnut, scale, dark) {
        fun grain(tile: ImageBitmap, up: Boolean) = ShaderBrush(
            BitmapShader(tile.asAndroidBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                .apply {
                    setLocalMatrix(Matrix().apply {
                        setScale(scale, scale)
                        if (up) postRotate(90f)
                    })
                }
        )
        fun black(alpha: Float) = Color.Black.copy(alpha = alpha)
        when (style) {
            ShelfStyle.DARK_WOOD -> Wood(
                back = grain(walnut, up = true),
                side = grain(walnut, up = true),
                board = grain(walnut, up = false),
                backShade = black(if (dark) 0.5f else 0.3f),
                sideShade = black(if (dark) 0.55f else 0.35f),
                boardTint = black(if (dark) 0.4f else 0.15f),
            )
            else -> Wood(
                back = grain(if (dark) walnut else oak, up = true),
                side = grain(walnut, up = true),
                board = grain(oak, up = false),
                backShade = black(if (dark) 0.2f else 0.1f),
                sideShade = black(if (dark) 0.4f else 0f),
                boardTint = if (dark) black(0.5f) else Color.White.copy(alpha = 0.08f),
            )
        }
    }
}

/** A corner of the bookcase in [style], to choose by. */
@Composable
internal fun ShelfSample(style: ShelfStyle, dark: Boolean, modifier: Modifier = Modifier) {
    val wood = rememberWood(style, dark)
    Box(modifier.background(wood.back).background(wood.backShade)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
        ) {
            listOf(Ribbon to 30.dp, Color(0xFF2E5E6E) to 36.dp, Color(0xFFB98B3E) to 27.dp)
                .forEach { (cover, tall) -> Box(Modifier.size(10.dp, tall).background(cover)) }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(10.dp)
                .background(wood.board).background(wood.boardTint)
        )
    }
}

/** Whether a book answers a held finger by being drawn out. */
val LocalHoldMotion = compositionLocalOf { true }

// 0 at rest, 1 drawn out, turned and open: all of it moves together
@Composable
internal fun heldStage(held: Boolean): Pair<Animatable<Float, AnimationVector1D>, Float> {
    val stage = remember { Animatable(0f) }
    val out = held && LocalHoldMotion.current && Motion.extras
    LaunchedEffect(out) { stage.animateTo(if (out) 1f else 0f, tween(if (out) 280 else 240)) }
    return stage to stage.value
}

/** A book taken off the shelf to be opened: where it stood, and how far it was already open. */
data class TakenBook(
    val book: Book,
    val bounds: Rect,
    val stage: Float,
    val mark: Float? = null, // see [Cover]
    val copy: String = "", // which of its places on the shelves it was taken from
    val spined: Boolean = true, // false for a cover from the grid, which shows no spine
)

// Share the loaded material across status pages and grouping changes.
@Composable
internal fun rememberShelfStyle(): ShelfStyle {
    val preferences = (LocalContext.current.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val style by remember(preferences) { preferences.shelfStyleFlow }
        .collectAsState(ShelfStyle.WOOD)
    return style
}

/** The library as a bookcase: books standing in rows, each row on its own board. */
@Composable
internal fun LibraryShelf(
    style: ShelfStyle,
    page: String?, // null for the whole library
    sections: List<Section>,
    top: Dp, // room for what floats over the first
    bottom: Dp, // room to scroll the last shelf clear of what floats over it
    onTake: (TakenBook) -> Unit,
    onMore: (String) -> Unit,
    onHeld: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onSeriesMore: (String) -> Unit,
    onPickAll: (List<String>) -> Unit, // every book of a series
    countPlates: Boolean,
    groupPlates: Boolean,
    selected: List<String>?, // the books picked, while picking
    onPick: (String) -> Unit,
    numbered: Boolean, // whether to say which volume each is
    modifier: Modifier = Modifier,
    booksShown: () -> Float = { 1f },
    caseShown: () -> Float = { 1f },
) {
    val wood = rememberWood(style, dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f)

    BoxWithConstraints(
        modifier.fillMaxSize().clipToBounds().background(wood.back).background(wood.backShade)
    ) {
        // as many to a shelf as the screen has room for, never fewer than three
        val across = ((maxWidth - SIDE * 2 + GAP) / (NARROWEST + GAP)).toInt().coerceAtLeast(3)
        // a heading goes over the first shelf of its section
        val shelves = remember(sections, across) {
            sections.flatMap { section ->
                // a book may stand in several collections or genres: each of its places has a name
                val copy = section.key.takeIf {
                    it.startsWith("collection:") || it.startsWith("genre:")
                }.orEmpty()
                section.entries.chunked(across).mapIndexed { at, row ->
                    Triple(section.heading.takeIf { at == 0 }, row, copy)
                }
            }
        }
        // empty boards carry the bookcase on to the foot of the screen
        val slot = (maxWidth - SIDE * 2 - GAP * (across - 1)) / across
        // Headings and empty rows reserve equal space on both sides of a swipe.
        val above = if (groupPlates) maxOf(HEADROOM, with(LocalDensity.current) { 16.sp.toDp() } + 16.dp)
        else HEADROOM
        val tall = above + slot * 1.5f + LIP + DEPTH - STAND
        val boards = maxOf(shelves.size, ceil(maxHeight / tall).toInt())

        // a book coming back may have moved along: its shelf has to be in sight to take it
        val library = rememberLazyListState()
        val opened = rememberSaveable(page, saver = LazyListState.Saver) { LazyListState() }
        val rows = if (page == null) library else opened
        val returning = LocalBookOpening.current.from
        ReportScroll(rows)
        LaunchedEffect(rows, shelves, returning?.book?.uri, returning?.copy) {
            val row = shelves.indexOfFirst { (_, entries, copy) ->
                copy == returning?.copy &&
                        entries.any { entry -> entry.books.any { it.book.uri == returning.book.uri } }
            }
            val seen = rows.layoutInfo.visibleItemsInfo
            if (row >= 0 && seen.isNotEmpty() && seen.none { it.index == row + 1 }) rows.scrollToItem(row + 1) // past the top board
        }

        LazyColumn(
            Modifier.fillMaxSize().graphicsLayer { alpha = caseShown() },
            state = rows,
            contentPadding = PaddingValues(bottom = bottom),
        ) {
            item { Spacer(Modifier.fillMaxWidth().height(top).drawBehind { header(wood) }) }
            items(boards) { index ->
                val (named, entries, copy) =
                    shelves.getOrNull(index) ?: Triple(null, emptyList<ShelfEntry>(), "")
                val heading = named.takeIf { groupPlates }
                Box(Modifier.height(tall).drawBehind { shelf(wood, index) }) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(GAP),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxSize()
                            // the whole row fades as one, after the wood: a part-faded layer is cut
                            // off at its edges, which for a single book loses its shadow and the
                            // volumes behind it until the fade ends
                            .arriving(booksShown)
                            .padding(
                                start = SIDE, end = SIDE,
                                top = above, bottom = LIP + DEPTH - STAND,
                            ),
                    ) {
                        entries.forEach { entry ->
                            val place = Modifier.weight(1f)
                            key(entry.key) {
                                when (entry) {
                                    is ShelfEntry.One -> ShelfBook(
                                        entry.shelved, onTake, onHeld, place,
                                        onMore = onMore,
                                        picking = selected != null,
                                        picked = selected?.indexOf(entry.shelved.book.uri)
                                            ?.takeIf { it >= 0 },
                                        onPick = onPick,
                                        numbered = numbered,
                                        copy = copy,
                                    )
                                    is ShelfEntry.Stack -> ShelfStack(
                                        entry, onOpenSeries,
                                        onSeriesMore.takeIf { selected == null }, countPlates, place,
                                        picking = selected != null,
                                        picked = selected?.containsAll(entry.books.map { it.book.uri }) == true,
                                        onPickAll = onPickAll,
                                    )
                                }
                            }
                        }
                        // a part-filled shelf keeps its books the same size
                        repeat(across - entries.size) {
                            Spacer(Modifier.weight(1f).aspectRatio(2f / 3f))
                        }
                    }
                    if (heading != null) {
                        Plaque(heading, Modifier.arriving(booksShown))
                    }
                }
            }
        }
    }
}

private val LETTERING = Color(0xFFF3E3BF) // the cream of the progress line

// A series: its next book in front, held and turned like any other, with a couple more of its
// volumes standing behind it
@Composable
private fun ShelfStack(
    stack: ShelfEntry.Stack,
    onOpen: (String) -> Unit,
    onMore: ((String) -> Unit)?,
    counted: Boolean,
    modifier: Modifier = Modifier,
    picking: Boolean = false,
    picked: Boolean = false, // all of it
    onPickAll: (List<String>) -> Unit = {},
) {
    val lead = stack.lead
    val behind = stack.books.filter { it != lead }.take(2)
    Box(modifier) {
        // the furthest first
        for (back in behind.size downTo 1) {
            Behind(behind[back - 1].book, back, Modifier.matchParentSize())
        }
        ShelfBook(
            lead, onTake = {},
            onHeld = { onPickAll(stack.books.map { it.book.uri }) },
            onPick = { onPickAll(stack.books.map { it.book.uri }) },
            picking = picking,
            picked = 0.takeIf { picked },
            series = stack, onOpenSeries = onOpen, onSeriesMore = onMore,
        )
        // on the front of the board, below the books
        if (counted) CountPlate(
            stack.books.size,
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { translationY = (DEPTH - STAND + LIP / 2).toPx() + size.height / 2 },
        )
    }
}

// a whole book further back on the shelf: smaller, a little to the right, and in shade
@Composable
private fun Behind(book: Book, back: Int, modifier: Modifier = Modifier) {
    val deep = thickness(book.sizeBytes)
    Box(
        modifier.graphicsLayer {
            transformOrigin = TransformOrigin(1f, 1f)
            val smaller = 1f - 0.05f * back
            scaleX = smaller
            scaleY = smaller
            translationX = (5.dp * back).toPx()
            translationY = -(2.dp * back).toPx()
        }
    ) {
        Spine(book, Modifier.width(deep).fillMaxHeight())
        Cover(
            book,
            Modifier
                .padding(end = deep)
                .fillMaxSize()
                .graphicsLayer { translationX = deep.toPx() },
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.18f * back), coverShape)
        )
    }
}

// the volume, made as the tick of a finished book is, and standing across the top from it
@Composable
private fun Badge(text: String) {
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics {}) { // the book says it
        val across = maxWidth * 0.15f // the tick's own size and inset
        val figure = with(LocalDensity.current) { (across * 0.62f).toSp() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(across * 0.3f)
                .height(across)
                .widthIn(min = across) // "10.5" draws it out into a pill
                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        ) {
            Text(
                text = text,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = figure,
                lineHeight = figure,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = across * 0.2f),
            )
        }
    }
}

private fun quad(a: Offset, b: Offset, c: Offset, d: Offset) = Path().apply {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    lineTo(d.x, d.y)
    close()
}

private fun DrawScope.header(wood: Wood) {
    drawRect(wood.board)
    drawRect(wood.boardTint)
    // rounding away at its foot, and the line where it ends
    drawRect(
        Brush.verticalGradient(
            0.75f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f),
        )
    )
    val line = 1.dp.toPx()
    drawRect(
        Color.Black.copy(alpha = 0.45f),
        Offset(0f, size.height - line), Size(size.width, line),
    )
}

// One shelf of the bookcase: the wall set back in shade, the side walls going back to it, and the
// board the books stand on seen from a little above. The case has no front frame: the screen is it
private fun DrawScope.shelf(wood: Wood, index: Int) {
    val width = size.width
    val lip = size.height - LIP.toPx()
    val back = lip - DEPTH.toPx() // the board's far edge, against the wall
    val wall = WALL.toPx()
    fun shade(alpha: Float) = Color.Black.copy(alpha = alpha)

    // the wall behind, in the shadow of the board above
    drawRect(wood.back, size = Size(width, back))
    drawRect(wood.backShade, size = Size(width, back))
    drawRect(
        Brush.verticalGradient(
            0f to shade(0.55f), 0.3f to shade(0.24f), 1f to Color.Transparent,
            startY = 0f, endY = 56.dp.toPx(),
        ),
        size = Size(width, back),
    )
    // falling away into the corners
    val fade = 34.dp.toPx()
    listOf(wall to 1f, width - wall to -1f).forEach { (from, way) ->
        drawRect(
            Brush.horizontalGradient(
                listOf(shade(0.3f), Color.Transparent), startX = from, endX = from + fade * way,
            ),
            Offset(if (way > 0) from else from - fade, 0f),
            Size(fade, back),
        )
    }

    // the board's top, darker towards the back. Each is a different length of the timber
    val along = index * 197f % 512f
    translate(left = -along) {
        val top = quad(
            Offset(wall + along, back), Offset(width - wall + along, back),
            Offset(width + along, lip), Offset(along, lip),
        )
        drawPath(top, wood.board)
        drawPath(top, wood.boardTint)
        drawPath(top, Brush.verticalGradient(listOf(shade(0.34f), Color.Transparent), back, lip))
        // and its front edge
        drawRect(wood.board, Offset(along, lip), Size(width, size.height - lip))
        drawRect(wood.boardTint, Offset(along, lip), Size(width, size.height - lip))
    }
    drawRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.08f), 0.12f to Color.Transparent,
            1f to shade(0.2f),
            startY = lip, endY = size.height,
        ),
        Offset(0f, lip), Size(width, size.height - lip),
    )
    drawRect(shade(0.45f), Offset(0f, size.height - 1.dp.toPx()), Size(width, 1.dp.toPx()))

    // the side walls, darkest where they meet the back
    listOf(false, true).forEach { right ->
        fun x(from: Float) = if (right) width - from else from
        val side = quad(
            Offset(x(0f), 0f), Offset(x(wall), 0f), Offset(x(wall), back), Offset(x(0f), lip),
        )
        drawPath(side, wood.side)
        drawPath(side, wood.sideShade)
        drawPath(
            side,
            Brush.horizontalGradient(
                listOf(Color.Transparent, shade(0.45f)), startX = x(0f), endX = x(wall),
            ),
        )
    }
}

// a longer book is a little thicker, going by the size of its file
internal fun thickness(bytes: Long): Dp =
    (3f + (log10(bytes.coerceAtLeast(1).toFloat()) - 5f).coerceIn(0f, 2f)).dp

// A book facing out, with its spine just showing on the left. Held, it is drawn out from the
// shelf, turning a little to the left as its cover opens; tapped, it is taken down to be read
@Composable
private fun ShelfBook(
    shelved: ShelvedBook,
    onTake: (TakenBook) -> Unit,
    onHeld: (String) -> Unit,
    modifier: Modifier = Modifier,
    picking: Boolean = false,
    picked: Int? = null, // its place among the books picked
    onPick: (String) -> Unit = {},
    numbered: Boolean = false,
    onMore: (String) -> Unit = {},
    series: ShelfEntry.Stack? = null, // standing for a whole series, which a tap opens
    onOpenSeries: (String) -> Unit = {},
    onSeriesMore: ((String) -> Unit)? = null,
    copy: String = "", // which of its places on the shelves this is
) {
    val book = shelved.book
    val mark = if (series != null) null else shelved.progressMark
    val press = remember { MutableInteractionSource() }
    val held by press.collectIsPressedAsState()
    // 0 at rest, 1 drawn out, turned and open: all of it moves together
    val (stage, out) = heldStage(held)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val opening = LocalBookOpening.current
    val deep = thickness(book.sizeBytes)

    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            // before the book is moved; the whole of it, though part may be off the screen
            .onGloballyPositioned {
                bounds = Rect(it.positionInRoot(), it.size.toSize())
                opening.placed(book.uri, copy, bounds)
            }
            .graphicsLayer {
                // gone from the shelf while it is being opened
                alpha = if (opening.emptied(book.uri, copy)) 0f else 1f
                translationY = -6.dp.toPx() * out
                scaleX = 1f + 0.04f * out
                scaleY = 1f + 0.04f * out
                rotationY = -TURN * out // the right side comes forward, turning it to the left
                cameraDistance = 14f * density
            }
            .drawBehind { shade() }
            // the whole book answers the finger, not the cover, which moves away from it
            .combinedClickable(
                interactionSource = press, indication = null,
                onClickLabel = when {
                    picking -> "Select"
                    series != null -> "Open series"
                    else -> "Open"
                },
                onLongClickLabel = "Select",
                onLongClick = { onHeld(book.uri) },
            ) {
                when {
                    picking -> onPick(book.uri)
                    series != null -> onOpenSeries(series.name)
                    else -> onTake(TakenBook(book, bounds, stage.value, mark, copy))
                }
            }
            .semantics {
                if (series != null) {
                    contentDescription = "${series.name}, series of ${series.books.size} books"
                    if (picking) selected = picked != null
                    // how far the series has been read, which the covers show by their marks
                    stateDescription = listOfNotNull(
                        series.books.count { it.status == ReadStatus.FINISHED }
                            .takeIf { it > 0 }?.let { "$it finished" },
                        series.books.count { it.status == ReadStatus.READING }
                            .takeIf { it > 0 }?.let { "$it being read" },
                    ).joinToString().ifEmpty { "none started" }
                    if (!picking && onSeriesMore != null) customActions = listOf(
                        CustomAccessibilityAction("Options") { onSeriesMore(series.name); true }
                    )
                    return@semantics
                }
                contentDescription = listOfNotNull(book.title, book.author).joinToString(", by ")
                stateDescription = listOfNotNull(
                    shelved.status.label,
                    mark?.takeIf { it > 0f && it < 1f }?.let { "${(it * 100).roundToInt()}% read" },
                    shelved.seriesIndex?.takeIf { numbered }?.let { "book ${volume(it)}" },
                    picked?.let { "picked, number ${it + 1}" },
                ).joinToString()
                if (picking) selected = picked != null
                if (!picking) customActions = listOf(
                    CustomAccessibilityAction("Options") { onMore(book.uri); true }
                )
            },
    ) {
        Spine(book, Modifier.width(deep).fillMaxHeight())
        // the first page, under the cover
        Box(
            Modifier
                .padding(end = deep)
                .fillMaxSize()
                .graphicsLayer {
                    translationX = deep.toPx()
                    alpha = if (out > 0f) 1f else 0f
                }
                .clip(coverShape)
                .background(PAPER)
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.35f), 0.35f to Color.Transparent,
                    )
                )
        )
        // where the cover is, and whatever is laid on it: the two swing as one
        val front = Modifier
            .padding(end = deep)
            .fillMaxSize()
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0.5f) // hinged at the spine
                translationX = deep.toPx()
                rotationY = -OPENING * out // the far side comes forward
                cameraDistance = 14f * density
            }
        Cover(book, front, mark = mark)
        // a picked book is washed in the app's colour and ringed with it. The spine, filled, is
        // the ring's left side; the other three swing with the cover
        if (picked != null) {
            val accent = MaterialTheme.colorScheme.primary
            Box(Modifier.width(deep).fillMaxHeight().background(accent, spineShape))
            Box(
                front
                    .background(accent.copy(alpha = 0.35f), coverShape)
                    .drawBehind { openRing(accent, 3.dp.toPx(), 3.dp.toPx()) }
            )
        }
        if (numbered) shelved.seriesIndex?.let { Badge(volume(it)) }
        // put away while the book is moving, which it would not move with
        val more: (() -> Unit)? = when {
            series != null -> onSeriesMore?.let { { it(series.name) } }
            picking -> null
            else -> ({ onMore(book.uri) })
        }
        if (more != null && out == 0f) {
            MoreButton(more, Modifier.align(Alignment.BottomEnd))
        }
    }
}

internal val PAPER = Color(0xFFEFE8D8)
private val spineShape = GenericShape { size, _ ->
    val drop = size.width * 0.45f // how much shorter the far edge is, at each end
    moveTo(0f, drop)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height - drop)
    close()
}
internal val coverShape =
    RoundedCornerShape(topStart = 1.dp, bottomStart = 1.dp, topEnd = 3.dp, bottomEnd = 3.dp)

// a border [wide] along the top, right and foot, with [corner]s on the right
private fun DrawScope.openRing(color: Color, wide: Float, corner: Float) {
    val inset = wide / 2
    val right = size.width - inset
    val foot = size.height - inset
    val ring = Path().apply {
        moveTo(0f, inset)
        lineTo(size.width - corner, inset)
        quadraticTo(right, inset, right, corner)
        lineTo(right, size.height - corner)
        quadraticTo(right, foot, size.width - corner, foot)
        lineTo(0f, foot)
    }
    drawPath(ring, color, style = Stroke(wide))
}

/** The front of a book: its picture, or its name where it has none. */
@Composable
internal fun Cover(
    book: Book,
    modifier: Modifier = Modifier,
    mark: Float? = null,
    shape: Shape = coverShape,
    onPicture: () -> Unit = {}, // once the picture is there, or is not coming
) = Cover(book.title, book.author, book.coverPath, modifier, mark, shape, onPicture)

/** The same for a book known only by its name and [picture], if it has one. */
@Composable
internal fun Cover(
    title: String,
    author: String?,
    picture: Any?,
    modifier: Modifier = Modifier,
    mark: Float? = null,
    shape: Shape = coverShape,
    onPicture: () -> Unit = {},
) {
    var unreadable by remember(picture) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .drawWithContent {
                drawContent()
                finish()
                if (mark != null) mark(mark)
            }
    ) {
        if (picture == null || unreadable) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
                author?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        } else {
            AsyncImage(
                model = picture,
                contentDescription = null, // the book says which it is
                contentScale = ContentScale.Crop,
                onSuccess = { onPicture() },
                onError = {
                    unreadable = true
                    onPicture()
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// How the reading stands: how far in, or a tick once finished
private fun DrawScope.mark(read: Float) {
    if (read >= 1f) {
        // small and smoky: there when looked for, without shouting over the cover
        val radius = size.width * 0.075f
        val centre = Offset(size.width - radius * 1.6f, radius * 1.6f)
        drawCircle(Color.Black.copy(alpha = 0.45f), radius, centre)
        drawCircle(Color.White.copy(alpha = 0.55f), radius, centre, style = Stroke(1.dp.toPx()))
        val tick = Path().apply {
            moveTo(centre.x - radius * 0.45f, centre.y)
            lineTo(centre.x - radius * 0.1f, centre.y + radius * 0.33f)
            lineTo(centre.x + radius * 0.48f, centre.y - radius * 0.3f)
        }
        drawPath(tick, Color.White.copy(alpha = 0.9f), style = Stroke(radius * 0.18f))
        return
    }
    // a fine line along the very foot, clipped to the cover's corners; its dark track keeps it
    // readable on a pale cover without shading the picture
    val high = 3.dp.toPx()
    val top = size.height - high
    drawRect(Color.Black.copy(alpha = 0.5f), Offset(0f, top), Size(size.width, high))
    // a book barely begun still shows a little of it
    val done = (size.width * read).coerceAtLeast(high * 2)
    drawRect(LETTERING, Offset(0f, top), Size(done, high))
}

// The shade the book throws: on the board under it, and on the wall behind to the right
internal fun DrawScope.shade(box: Size = size, strength: Float = 1f) {
    val foot = box.height
    scale(1f, 0.1f, pivot = Offset(box.width / 2, foot)) {
        drawCircle(
            Brush.radialGradient(
                0.6f to Color.Black.copy(alpha = 0.5f), 1f to Color.Transparent,
                center = Offset(box.width / 2, foot), radius = box.width * 0.66f,
            ),
            radius = box.width * 0.66f,
            center = Offset(box.width / 2, foot),
            alpha = strength,
        )
    }
    val reach = 9.dp.toPx()
    val from = box.width - 4.dp.toPx()
    drawRect(
        Brush.horizontalGradient(
            listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent),
            startX = from, endX = from + reach,
        ),
        topLeft = Offset(from, 6.dp.toPx()),
        size = Size(reach, foot - 6.dp.toPx()),
        alpha = strength,
    )
}

// The side of the book, narrowing as it goes back. It takes its colours from the cover's own
// left edge, in shade
@Composable
internal fun Spine(book: Book, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(spineShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
    ) {
        if (book.coverPath != null) {
            AsyncImage(
                model = book.coverPath,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.65f),
                        0.6f to Color.Black.copy(alpha = 0.25f),
                        1f to Color.Black.copy(alpha = 0.45f),
                    )
                )
        )
    }
}

// Over the cover: a faint crease where it hinges, and a soft sheen
private fun DrawScope.finish() {
    val hinge = size.width * 0.1f
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.14f),
            0.5f to Color.Transparent,
            0.72f to Color.Black.copy(alpha = 0.1f),
            0.86f to Color.White.copy(alpha = 0.07f),
            1f to Color.Transparent,
            startX = 0f, endX = hinge,
        ),
        size = Size(hinge, size.height),
    )
    drawRect(
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.07f),
            0.45f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.12f),
            start = Offset.Zero, end = Offset(size.width, size.height),
        )
    )
}
