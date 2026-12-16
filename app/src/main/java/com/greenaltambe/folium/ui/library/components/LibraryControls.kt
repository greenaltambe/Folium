package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.graphics.vector.ImageVector
import com.greenaltambe.folium.ui.reader.components.cardInset
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.MenuRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.TextButton
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.LibraryGroup
import com.greenaltambe.folium.ui.library.LibrarySort
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.reader.components.ReaderSheet

private fun countOf(books: List<ShelvedBook>, status: ReadStatus?) =
    if (status == null) books.size else books.count { it.status == status }

/** How tall [StatusPills] stand: their 48dp of touch. */
internal val PILLS_HEIGHT = 48.dp

/** What can be shown, in the order of the pills: all, then each kind. */
internal fun statusChoices(books: List<ShelvedBook>, only: ReadStatus?): List<ReadStatus?> =
    (listOf<ReadStatus?>(null) + ReadStatus.entries).filter {
        // setting books aside is not for everyone: the choice comes with the first one
        it != ReadStatus.SET_ASIDE || only == it || countOf(books, it) > 0
    }

/** Which books to show, by how the reading of them stands: a row of small pills, always to hand. */
@Composable
internal fun StatusPills(
    books: List<ShelvedBook>,
    only: ReadStatus?, // the only kind showing; null for all
    onOnly: (ReadStatus?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        statusChoices(books, only).forEach { status ->
            InSight(only == status) {
                CountPill(
                    label = status?.label ?: "All",
                    icon = status?.icon ?: Ph.SquaresFour,
                    count = countOf(books, status),
                    selected = only == status,
                    onClick = { onOnly(status) },
                )
            }
        }
    }
}

/** Scrolls its row to show the whole of [content] while it is [chosen]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun InSight(chosen: Boolean, content: @Composable () -> Unit) {
    val inSight = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // with the row's own margin beside it, so that at either end the row goes all the way
    val margin = with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(chosen, size) {
        if (chosen && size != IntSize.Zero) inSight.bringIntoView(
            Rect(-margin, 0f, size.width + margin, size.height.toFloat()),
        )
    }
    Box(Modifier.bringIntoViewRequester(inSight).onSizeChanged { size = it }) { content() }
}

/** One of a row of small pills: what it shows, and how many there are. */
@Composable
internal fun CountPill(
    label: String,
    icon: ImageVector,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val chosen = selected
    // drawn small; the chip itself still takes 48dp of touch
    BouncyChip(
        onClick = onClick,
        selected = chosen,
        minHeight = 32.dp,
        horizontalPadding = 14.dp,
        // the floating bars' own colour, above and below
        restColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.semantics { this.selected = chosen },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
            // set apart in the grey of a button at rest, as in the bar at the foot; on the
            // filled pill, in a shade of the pill's own colour
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelMedium,
                color = if (chosen) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(
                        if (chosen) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        CircleShape,
                    )
                    .widthIn(min = 20.dp)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

/** Said over the empty shelves when a search or a choice leaves nothing, with the way out. */
@Composable
internal fun NoBooks(
    message: String,
    action: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.padding(horizontal = 24.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(message, textAlign = TextAlign.Center)
            if (action != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}




internal val LibrarySort.icon
    get() = when (this) {
        LibrarySort.RECENT -> Ph.ClockCounterClockwise
        LibrarySort.TITLE -> Ph.SortAscending
        LibrarySort.AUTHOR -> Ph.User
        LibrarySort.SERIES -> Ph.Bookmarks
        LibrarySort.PROGRESS -> Ph.Gauge
        LibrarySort.ADDED -> Ph.SealWarning
    }

internal val ReadStatus.icon
    get() = when (this) {
        ReadStatus.READING -> Ph.BookOpen
        ReadStatus.UNREAD -> Ph.BookmarkSimple
        ReadStatus.FINISHED -> Ph.Check
        ReadStatus.SET_ASIDE -> Ph.PauseFill
    }

private val LibraryGroup.icon
    get() = when (this) {
        LibraryGroup.NONE -> Ph.SquaresFour
        LibraryGroup.SERIES -> Ph.Bookmarks
        LibraryGroup.COLLECTION -> Ph.BookmarksSimple
        LibraryGroup.AUTHOR -> Ph.User
        LibraryGroup.STATUS -> Ph.ChartDonut
        LibraryGroup.GENRE -> Ph.Palette
        LibraryGroup.LANGUAGE -> Ph.Globe
        LibraryGroup.PUBLISHER -> Ph.House
        LibraryGroup.YEAR -> Ph.Clock
        LibraryGroup.FOLDER -> Ph.Folder
    }

/** How the books are set out: what stands together, and in what order. */
@Composable
internal fun ArrangeSheet(
    visible: Boolean,
    group: LibraryGroup,
    statusGroup: Boolean, // whether grouping by status is offered
    onGroup: (LibraryGroup) -> Unit,
    sort: LibrarySort,
    onSort: (LibrarySort) -> Unit,
    reversed: Boolean,
    onReverse: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.5f,
        header = { SheetTitle("View options") },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            // each a line saying what is chosen, which opens the choices
            RowGroup("Order") {
                MenuRow(
                    label = "Sort by",
                    options = LibrarySort.entries,
                    selected = sort,
                    name = { it.label },
                    icon = { it.icon },
                    leading = sort.icon,
                    onSelected = onSort,
                )
                // which way round, said in the words of what is sorted by
                Box(Modifier.cardInset()) {
                    SlidingTabs(
                        titles = listOf(sort.forward, sort.backward),
                        selected = if (reversed) 1 else 0,
                        onSelected = { onReverse(it == 1) },
                    )
                }
                MenuRow(
                    label = "Group by",
                    options = LibraryGroup.entries.filter {
                        statusGroup || it != LibraryGroup.STATUS
                    },
                    selected = group,
                    name = { it.label },
                    icon = { it.icon },
                    leading = group.icon,
                    onSelected = onGroup,
                )
            }
        }
    }
}
