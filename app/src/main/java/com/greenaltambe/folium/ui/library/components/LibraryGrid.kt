package com.greenaltambe.folium.ui.library.components

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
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
private val FRONT =
    RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)

// soft, and thrown downwards
private val LIFT = Shadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.3f), offset = DpOffset(0.dp, 6.dp))

private val ACROSS = 136.dp // a cover's width in a row that scrolls sideways
private val EDGE = 20.dp

// one group as it is shown: its name, its books, and the way to see all of them
private class Shelf(
    val name: String,
    val entries: List<ShelfEntry>,
    val onAll: () -> Unit,
    val onMore: (() -> Unit)? = null, // a series has a menu of its own
)

/**
 * The library without the bookcase: large covers with their names under them. In groups, each is
 * a titled row to swipe along; otherwise the books fill a grid.
 */
@Composable
fun LibraryGrid(
    sections: List<Section>,
    bySeries: Boolean,
    bottom: Dp,
    onBookClick: (String) -> Unit,
    onBookHeld: (String) -> Unit,
    onBookMore: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onSeriesMore: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    selected: List<String>?,
    numbered: Boolean, // whether to say which volume each is
    counted: Boolean, // whether to say how many books a series has
    modifier: Modifier = Modifier,
    top: Dp = 0.dp, // room for what floats over the first
    booksShown: () -> Float = { 1f },
) {
    val cell: @Composable (ShelfEntry, Modifier) -> Unit = { entry, place ->
        when (entry) {
            is ShelfEntry.One -> BookCell(
                entry.shelved, onBookClick, onBookHeld,
                onMore = onBookMore.takeIf { selected == null },
                picking = selected != null,
                picked = selected?.indexOf(entry.shelved.book.uri)?.takeIf { it >= 0 },
                numbered = numbered,
                modifier = place,
            )
            is ShelfEntry.Stack -> SeriesCell(
                entry, onOpenSeries,
                onMore = onSeriesMore.takeIf { selected == null },
                counted = counted,
                modifier = place,
            )
        }
    }
    // by series, every series is a group of its own, and the rest make up the last
    val shelves = if (bySeries) {
        // by each book's own series: a series showing only one book just now is still one
        val byName = sections.flatMap { it.entries }.flatMap { it.books }
            .groupBy { it.series?.let(::looseName) }
        val series = byName.filterKeys { it != null }.values.map { books ->
            val name = usualSpelling(books.map { it.series!! })
            Shelf(
                name,
                books.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }.map { ShelfEntry.One(it) },
                onAll = { onOpenSeries(name) },
                onMore = { onSeriesMore(name) },
            )
        }
        val alone = byName[null].orEmpty().map { ShelfEntry.One(it) }
        if (series.isEmpty() || alone.isEmpty()) series
        else series + Shelf("Not in a series", alone, onAll = { onOpenGroup("Not in a series") })
    } else {
        sections.mapNotNull { section ->
            section.heading?.let { Shelf(it, section.entries, onAll = { onOpenGroup(it) }) }
        }
    }
    val rows = rememberLazyListState()
    val grid = rememberLazyGridState()

    if (shelves.isNotEmpty()) LazyColumn(
        state = rows,
        contentPadding = PaddingValues(top = 12.dp + top, bottom = 16.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(shelves, key = { it.name }) { shelf ->
            Column(Modifier.arriving(booksShown)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(start = EDGE, end = 8.dp),
                ) {
                    Text(
                        text = shelf.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    // only where there is more than a screen shows
                    if (shelf.entries.size > 2) TextButton(
                        onClick = shelf.onAll,
                        modifier = Modifier.semantics {
                            contentDescription = "See all in ${shelf.name}"
                        },
                    ) { Text("See all") }
                    if (shelf.onMore != null) {
                        // fades out while picking but keeps its place, so nothing beside it moves
                        val there by animateFloatAsState(if (selected == null) 1f else 0f, label = "dots")
                        IconButton(
                            onClick = shelf.onMore,
                            enabled = selected == null,
                            modifier = Modifier
                                .alpha(there)
                                .then(if (selected == null) Modifier else Modifier.clearAndSetSemantics {}),
                        ) {
                            Icon(Ph.DotsThreeVerticalBold, contentDescription = "Options for ${shelf.name}")
                        }
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(start = EDGE, end = EDGE, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(shelf.entries, key = { it.key }) { cell(it, Modifier.width(ACROSS)) }
                }
            }
        }
    } else LazyVerticalGrid(
        state = grid,
        columns = GridCells.Adaptive(96.dp),
        contentPadding = PaddingValues(start = EDGE, top = 12.dp + top, end = EDGE, bottom = 16.dp + bottom),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        gridItems(sections.flatMap { it.entries }, key = { it.key }) {
            cell(it, Modifier.arriving(booksShown))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCell(
    shelved: ShelvedBook,
    onClick: (String) -> Unit,
    onHeld: (String) -> Unit,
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
    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = press,
                indication = null, // drawn on the cover, which has corners of its own
                onClickLabel = "Open",
                onLongClickLabel = "Select",
                onLongClick = { onHeld(book.uri) },
                onClick = { onClick(book.uri) },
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
            }
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).dropShadow(FRONT, LIFT)) {
            Cover(book, Modifier.fillMaxSize(), mark = mark, shape = FRONT)
            Box(Modifier.fillMaxSize().clip(FRONT).indication(press, ripple()))
            if (picked != null) {
                val accent = MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(accent.copy(alpha = 0.35f), FRONT)
                        .border(3.dp, accent, FRONT)
                )
            }
            if (onMore != null) {
                MoreButton(book.title, { onMore(book.uri) }, Modifier.align(Alignment.BottomEnd))
            }
        }
        Caption(book.title, number ?: book.author.orEmpty())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SeriesCell(
    stack: ShelfEntry.Stack,
    onOpen: (String) -> Unit,
    onMore: ((String) -> Unit)?,
    counted: Boolean,
    modifier: Modifier = Modifier,
) {
    val press = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = press, indication = null,
                onClickLabel = "Open series", onClick = { onOpen(stack.name) },
            )
            .semantics {
                contentDescription = "${stack.name}, series of ${stack.books.size} books"
            }
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            // the edges of the books behind say there is more than one
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, bottom = 12.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, FRONT)
            )
            Cover(
                stack.lead.book,
                Modifier.fillMaxSize().padding(end = 6.dp, top = 6.dp).dropShadow(FRONT, LIFT),
                shape = FRONT,
            )
            Box(
                Modifier.fillMaxSize().padding(end = 6.dp, top = 6.dp).clip(FRONT)
                    .indication(press, ripple())
            )
            if (onMore != null) {
                MoreButton(stack.name, { onMore(stack.name) }, Modifier.align(Alignment.BottomEnd))
            }
        }
        Caption(stack.name, if (counted) "${stack.books.size} books" else "Series")
    }
}

// the name in bold, and who wrote it in grey
@Composable
private fun Caption(title: String, detail: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 10.dp),
    )
    Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
