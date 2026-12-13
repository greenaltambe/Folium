package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/** Which books are showing, standing where a title would; tapping it offers the others. */
@Composable
internal fun FilterTitle(books: List<ShelvedBook>, selected: ReadStatus?, onClick: () -> Unit) {
    val label = selected?.label ?: "All"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = "Choose which books to show", role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 8.dp, end = 4.dp),
    ) {
        val count = countOf(books, selected)
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        // how many, set apart from the name: smaller, and in a badge of its own
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .semantics { contentDescription = "$count books" },
        )
        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
    }
}

/** Which books to show, each choice saying how many it holds. */
@Composable
internal fun FilterSheet(
    visible: Boolean,
    books: List<ShelvedBook>,
    selected: ReadStatus?,
    onSelect: (ReadStatus?) -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.6f,
        header = { SheetTitle("Show") },
    ) {
        Choices {
            (listOf<ReadStatus?>(null) + ReadStatus.entries).forEach { status ->
                val count = countOf(books, status)
                // setting books aside is not for everyone: the choice comes with the first one
                if (status == ReadStatus.SET_ASIDE && count == 0 && selected != status) return@forEach
                Choice(
                    label = status?.label ?: "All",
                    detail = "$count",
                    icon = status?.icon ?: Icons.Default.GridView,
                    selected = selected == status,
                ) {
                    onSelect(status)
                    onDismiss()
                }
            }
        }
    }
}

/** Said over the empty shelves when a search or a choice leaves nothing. */
@Composable
internal fun NoBooks(modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Text("No books here", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    }
}

// one of the choices in a sheet: the reader's own pill, filled when it is the one
@Composable
private fun Choice(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    detail: String? = null, // at the far end, quieter than the label
    onClick: () -> Unit,
) {
    BouncyChip(
        onClick = onClick,
        selected = selected,
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (detail != null) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    // the pill's own text colour, faded: it changes when the pill fills
                    color = LocalContentColor.current.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun Choices(content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        content = content,
    )
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp),
    )
}

private val LibrarySort.icon
    get() = when (this) {
        LibrarySort.RECENT -> Icons.Default.History
        LibrarySort.TITLE -> Icons.Default.SortByAlpha
        LibrarySort.AUTHOR -> Icons.Default.Person
        LibrarySort.ADDED -> Icons.Default.NewReleases
    }

private val ReadStatus.icon
    get() = when (this) {
        ReadStatus.READING -> Icons.AutoMirrored.Filled.MenuBook
        ReadStatus.UNREAD -> Icons.Default.BookmarkBorder
        ReadStatus.FINISHED -> Icons.Default.Check
        ReadStatus.SET_ASIDE -> Icons.Default.Pause
    }

/** How the books are set out: what stands together, and in what order. */
@Composable
internal fun ArrangeSheet(
    visible: Boolean,
    asList: Boolean,
    onShowAsList: (Boolean) -> Unit,
    group: LibraryGroup,
    onGroup: (LibraryGroup) -> Unit,
    sort: LibrarySort,
    onSort: (LibrarySort) -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.85f,
        header = { SheetTitle("Arrange") },
    ) {
        Choices {
            Heading("View")
            SlidingTabs(
                titles = listOf("Shelf", "List"),
                selected = if (asList) 1 else 0,
                onSelected = { onShowAsList(it == 1) },
                icons = listOf(Icons.Default.GridView, Icons.AutoMirrored.Filled.ViewList),
            )
            Heading("Group by")
            SlidingTabs(
                titles = LibraryGroup.entries.map { it.label },
                selected = group.ordinal,
                onSelected = { onGroup(LibraryGroup.entries[it]) },
            )
            Heading("Sort by")
            LibrarySort.entries.forEach {
                Choice(it.label, it.icon, it == sort) { onSort(it) }
            }
        }
    }
}

/** What can be said of one book, opened by holding it. */
@Composable
internal fun BookSheet(
    book: ShelvedBook?,
    onStatus: (ShelvedBook, ReadStatus) -> Unit,
    onSeries: (String) -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(book) }
    if (book != null) last = book
    val shown = last ?: return

    ReaderSheet(
        visible = book != null,
        onDismiss = onDismiss,
        heightFraction = 0.75f,
        // headed like the reader's own sheet about the book
        header = {
            Cover(
                shown.book,
                Modifier.size(width = 48.dp, height = 72.dp),
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = shown.book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = shown.book.author.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Choices {
            ReadStatus.entries.forEach { status ->
                Choice(status.label, status.icon, shown.status == status) {
                    onStatus(shown, status)
                }
            }
            Heading("Organise")
            Choice("Set series", Icons.Default.CollectionsBookmark, false) {
                onSeries(shown.book.uri)
            }
            Choice("Select several", Icons.Default.Checklist, false) { onPick(shown.book.uri) }
        }
    }
}
