package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.theme.Motion
import com.greenaltambe.folium.data.db.Book
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.getValue
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.indication
import com.greenaltambe.folium.ui.library.usualSpelling
import com.greenaltambe.folium.ui.library.looseName
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.Section
import com.greenaltambe.folium.ui.library.ShelfEntry
import com.greenaltambe.folium.ui.library.ShelvedBook
import kotlin.math.roundToInt

// a book's front: nearly square at the spine, rounded at the open side
internal val FRONT =
    RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)

// soft, and thrown downwards
internal val LIFT = Shadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.3f), offset = DpOffset(0.dp, 6.dp))

/** The key of the books in no series, when the grid is grouped by series. */
internal const val NO_SERIES = "\u0000alone"

private val ACROSS = 136.dp // a cover's width in a row that scrolls sideways
private val EDGE = 20.dp

// one group as it is shown: its name, its books, and the way to see all of them
private class Shelf(
    val key: String,
    val name: String,
    val entries: List<ShelfEntry>,
    val onAll: () -> Unit,
    val onMore: (() -> Unit)? = null, // a series has a menu of its own
    val count: Int? = null, // said under a series' name
    val start: Int = 0, // where the row first stands
)

/**
 * The library without the bookcase: large covers with their names under them. In groups, each is
 * a titled row to swipe along, or with [wrapped] a title over as many rows as it needs;
 * otherwise the books fill a grid.
 */
@Composable
fun LibraryGrid(
    sections: List<Section>,
    bySeries: Boolean,
    bottom: Dp,
    onTake: (TakenBook) -> Unit,
    onPick: (String) -> Unit,
    onBookHeld: (String) -> Unit,
    onBookMore: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onSeriesMore: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    selected: List<String>?,
    numbered: Boolean, // whether to say which volume each is
    page: String?, // the series or group opened; null for the whole library
    modifier: Modifier = Modifier,
    wrapped: Boolean = false,
    top: Dp = 0.dp, // room for what floats over the first
    booksShown: () -> Float = { 1f },
) {
    // large text gets fewer, wider covers
    val wider = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val cell: @Composable (ShelvedBook, Boolean, String, Modifier) -> Unit = { shelved, volumes, copy, place ->
        BookCell(
            shelved, onTake, onPick, onBookHeld, copy,
            onMore = onBookMore.takeIf { selected == null },
            picking = selected != null,
            picked = selected?.indexOf(shelved.book.uri)?.takeIf { it >= 0 },
            numbered = volumes,
            modifier = place,
        )
    }
    // by series, every series is a group of its own, and the rest make up the last
    val shelves = if (bySeries) {
        // by each book's own series: a series showing only one book just now is still one
        val byName = sections.flatMap { it.entries }.flatMap { it.books }
            .groupBy { it.series?.let(::looseName) }
        val series = byName.filterKeys { it != null }.map { (key, books) ->
            val name = usualSpelling(books.map { it.series!! })
            val volumes = books.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
            val lead = ShelfEntry.Stack(name, volumes).lead
            Shelf(
                key!!,
                name,
                volumes.map { ShelfEntry.One(it) },
                onAll = { onOpenSeries(name) },
                onMore = { onSeriesMore(name) },
                count = volumes.size,
                // at the one being read, or next to be
                start = volumes.indexOf(lead).coerceAtLeast(0),
            )
        }
        val alone = byName[null].orEmpty().map { ShelfEntry.One(it) }
        if (series.isEmpty() || alone.isEmpty()) series
        else series + Shelf(
            NO_SERIES, "Not in a series", alone, onAll = { onOpenGroup(NO_SERIES) },
        )
    } else {
        sections.mapNotNull { section ->
            section.heading?.let {
                Shelf(section.key, it, section.entries, onAll = { onOpenGroup(section.key) })
            }
        }
    }
    val rows = rememberLazyListState()
    // the whole library keeps its place; an opened page starts at its own top
    val whole = rememberLazyGridState()
    val opened = rememberSaveable(page, saver = LazyGridState.Saver) { LazyGridState() }

    // a book coming back may have moved along: its place has to be in sight to take it
    val returning = LocalBookOpening.current.from
    val grid = if (page == null) whole else opened
    ReportScroll(if (shelves.isNotEmpty() && !wrapped) rows else grid)
    LaunchedEffect(sections, wrapped, returning?.book?.uri, returning?.copy) {
        val back = returning ?: return@LaunchedEffect
        fun isIt(shelved: ShelvedBook) = shelved.book.uri == back.book.uri
        if (shelves.isNotEmpty() && !wrapped) {
            val row = shelves.indexOfFirst { it.key == back.copy }
            if (row >= 0 && rows.layoutInfo.visibleItemsInfo.none { it.index == row }) {
                rows.scrollToItem(row)
            }
            return@LaunchedEffect
        }
        val at = if (shelves.isEmpty()) {
            sections.flatMap { it.entries }.flatMap { it.books }.indexOfFirst(::isIt)
        } else {
            val shelf = shelves.indexOfFirst { it.key == back.copy }
            val within = shelves.getOrNull(shelf)?.entries?.flatMap { it.books }
                ?.indexOfFirst(::isIt) ?: -1
            // each title and each book before it is an item
            if (within < 0) -1 else shelves.take(shelf)
                .sumOf { 1 + it.entries.sumOf { entry -> entry.books.size } } + 1 + within
        }
        val seen = grid.layoutInfo.visibleItemsInfo
        if (at >= 0 && seen.isNotEmpty() && seen.none { it.index == at }) grid.scrollToItem(at)
    }

    if (shelves.isNotEmpty() && !wrapped) LazyColumn(
        state = rows,
        contentPadding = PaddingValues(top = 12.dp + top, bottom = 16.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(shelves, key = { it.key }) { shelf ->
            Column(Modifier.arriving(booksShown)) {
                ShelfTitle(
                    shelf, picking = selected != null, seeAll = shelf.entries.size > 2,
                    modifier = Modifier.padding(start = EDGE, end = 8.dp),
                )
                val along = rememberLazyListState(shelf.start)
                LaunchedEffect(returning?.book?.uri, shelf.entries) {
                    if (returning?.copy != shelf.key) return@LaunchedEffect
                    val at = shelf.entries.flatMap { it.books }
                        .indexOfFirst { it.book.uri == returning.book.uri }
                    if (at >= 0 && along.layoutInfo.visibleItemsInfo.none { it.index == at }) {
                        along.scrollToItem(at)
                    }
                }
                LazyRow(
                    state = along,
                    contentPadding = PaddingValues(start = EDGE, end = EDGE, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(shelf.entries.flatMap { it.books }, key = { it.book.uri }) {
                        cell(it, shelf.count != null, shelf.key, Modifier.width(ACROSS * wider))
                    }
                }
            }
        }
    } else LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(96.dp * wider),
        contentPadding = PaddingValues(start = EDGE, top = 12.dp + top, end = EDGE, bottom = 16.dp + bottom),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        if (shelves.isEmpty()) {
            val books = sections.flatMap { it.entries }.flatMap { it.books }
            gridItems(books, key = { it.book.uri }) {
                cell(it, numbered, "", Modifier.arriving(booksShown))
            }
        } else shelves.forEach { shelf ->
            item(key = shelf.key, span = { GridItemSpan(maxLineSpan) }) {
                // everything is on show, so there is nothing more to see all of
                ShelfTitle(
                    shelf, picking = selected != null, seeAll = false,
                    modifier = Modifier.arriving(booksShown),
                )
            }
            // a book may stand under several titles, so each place has a name of its own
            gridItems(
                shelf.entries.flatMap { it.books },
                key = { "${shelf.key}\n${it.book.uri}" },
            ) {
                cell(it, shelf.count != null, shelf.key, Modifier.arriving(booksShown))
            }
        }
    }
}

@Composable
private fun ShelfTitle(
    shelf: Shelf,
    picking: Boolean,
    seeAll: Boolean, // only where there is more than a screen shows
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Text(
                text = shelf.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (shelf.count != null) Text(
                text = "${shelf.count} books",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (seeAll) TextButton(
            onClick = shelf.onAll,
            modifier = Modifier.semantics { contentDescription = "See all in ${shelf.name}" },
        ) { Text("See all") }
        if (shelf.onMore != null) {
            // fades out while picking but keeps its place, so nothing beside it moves
            val there by animateFloatAsState(if (picking) 0f else 1f, label = "dots")
            IconButton(
                onClick = shelf.onMore,
                enabled = !picking,
                modifier = Modifier
                    .alpha(there)
                    .then(if (picking) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                Icon(Ph.DotsThreeVerticalBold, contentDescription = "Options for ${shelf.name}")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookCell(
    shelved: ShelvedBook,
    onTake: (TakenBook) -> Unit,
    onPick: (String) -> Unit,
    onHeld: ((String) -> Unit)?, // null where books cannot be picked
    copy: String, // which of its places this is
    onMore: ((String) -> Unit)?,
    picking: Boolean,
    picked: Int?,
    numbered: Boolean,
    modifier: Modifier = Modifier,
) {
    val book = shelved.book
    val mark = when (shelved.status) {
        ReadStatus.READING -> (shelved.fraction ?: 0f).coerceAtMost(0.99f)
        ReadStatus.FINISHED -> 1f
        else -> null
    }
    val number = shelved.seriesIndex?.takeIf { numbered }?.let { "Book ${volume(it)}" }
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val (stage, out) = heldStage(pressed)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = press,
                indication = null, // drawn on the cover, which has corners of its own
                onClickLabel = "Open",
                onLongClickLabel = onHeld?.let { "Select" },
                onLongClick = onHeld?.let { held -> { held(book.uri) } },
                onClick = {
                    if (picking) onPick(book.uri)
                    else onTake(TakenBook(book, bounds, stage.value, mark, copy, spined = false))
                },
            )
            .semantics {
                contentDescription = listOfNotNull(book.title, book.author).joinToString(", by ")
                stateDescription = listOfNotNull(
                    shelved.status.label,
                    mark?.takeIf { it > 0f && it < 1f }?.let { "${(it * 100).roundToInt()}% read" },
                    number,
                    picked?.let { "picked, number ${it + 1}" },
                ).joinToString()
                if (picking) selected = picked != null
                if (onMore != null) customActions = listOf(
                    CustomAccessibilityAction("Options") { onMore(book.uri); true }
                )
            }
    ) {
        HeldCover(
            book, mark, copy, press, out, onBounds = { bounds = it },
            Modifier.fillMaxWidth().aspectRatio(2f / 3f),
        ) { front ->
            if (picked != null) {
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    front
                        .background(accent.copy(alpha = 0.35f), FRONT)
                        .border(3.dp, accent, FRONT)
                )
            }
            // fades away as the book moves, which it would not move with
            if (onMore != null) {
                MoreButton(
                    { onMore(book.uri) },
                    Modifier
                        .align(Alignment.BottomEnd)
                        .graphicsLayer { alpha = (1f - out * 4f).coerceAtLeast(0f) },
                )
            }
        }
        Caption(book.title, number ?: book.author.orEmpty())
    }
}

/**
 * A grid cover that draws out, turns and opens a little while held: [out] is how far, from 0 to 1.
 * It reports where it stands through [onBounds], so that opening the book can start from there.
 * [over] is laid on top, with [front] to make something swing with the cover.
 */
@Composable
internal fun HeldCover(
    book: Book,
    mark: Float?,
    copy: String,
    press: MutableInteractionSource,
    out: Float,
    onBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    over: @Composable BoxScope.(front: Modifier) -> Unit = {},
) {
    val opening = LocalBookOpening.current
    HeldFront(
        press, out,
        // before the book is moved
        modifier.onGloballyPositioned {
            val bounds = Rect(it.positionInRoot(), it.size.toSize())
            onBounds(bounds)
            opening.placed(book.uri, copy, bounds)
        },
        gone = { opening.emptied(book.uri, copy) },
        over = over,
    ) { front -> Cover(book, front, mark = mark, shape = FRONT) }
}

/** The motion by itself, for any [cover]: a book in the library, or one only offered. */
@Composable
internal fun HeldFront(
    press: MutableInteractionSource,
    out: Float,
    modifier: Modifier = Modifier,
    gone: () -> Boolean = { false }, // away from its place, being opened
    over: @Composable BoxScope.(front: Modifier) -> Unit = {},
    cover: @Composable (front: Modifier) -> Unit,
) {
    Box(
        modifier
            .graphicsLayer {
                alpha = if (gone()) 0f else 1f
                translationY = -6.dp.toPx() * out
                scaleX = 1f + 0.04f * out
                scaleY = 1f + 0.04f * out
                rotationY = -TURN * out
                cameraDistance = 14f * density
            }
            .dropShadow(FRONT, LIFT)
    ) {
        // a grid cover has no spine: what shows as it opens is the first page, a little
        // within the cover's edges and rounded as it is
        if (out > 0f) Box(
            Modifier
                .fillMaxSize()
                .padding(top = 2.dp, bottom = 2.dp, end = 2.dp)
                .clip(FRONT)
                .background(PAPER)
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.35f), 0.35f to Color.Transparent,
                    )
                )
        )
        // the cover and whatever is laid on it swing as one
        val front = Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin(0f, 0.5f) // hinged at the spine
            rotationY = -OPENING * out
            cameraDistance = 14f * density
        }
        cover(front)
        // without the motion, a ripple says that the finger is felt
        if (!LocalHoldMotion.current || !Motion.extras) {
            Box(Modifier.fillMaxSize().clip(FRONT).indication(press, ripple()))
        }
        over(front)
    }
}

// the name in bold, and who wrote it in grey
@Composable
internal fun Caption(title: String, detail: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        // always two lines high, so a row does not change height as it is swiped
        minLines = 2,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 10.dp),
    )
    Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        minLines = 1,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
