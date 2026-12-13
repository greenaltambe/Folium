package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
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
import com.greenaltambe.folium.ui.library.LibrarySort
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.reader.components.ReaderSheet

/** Which books to show, each choice saying how many it holds. */
@Composable
internal fun StatusChips(
    books: List<ShelvedBook>,
    selected: ReadStatus?,
    onSelect: (ReadStatus?) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        @Composable
        fun chip(label: String, on: Boolean, onClick: () -> Unit) {
            BouncyChip(onClick, selected = on, horizontalPadding = 16.dp, minHeight = 40.dp) {
                Text(label, style = MaterialTheme.typography.titleSmall)
            }
        }
        chip("All ${books.size}", selected == null) { onSelect(null) }
        ReadStatus.entries.forEach { status ->
            val count = books.count { it.status == status }
            // setting books aside is not for everyone: the chip comes with the first one
            if (status == ReadStatus.SET_ASIDE && count == 0 && selected != status) return@forEach
            chip("${status.label} $count", selected == status) {
                onSelect(status.takeIf { it != selected })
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
private fun Choice(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    BouncyChip(
        onClick = onClick,
        selected = selected,
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.titleSmall)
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

@Composable
internal fun SortSheet(
    visible: Boolean,
    sort: LibrarySort,
    onSort: (LibrarySort) -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.5f,
        header = { SheetTitle("Sort by") },
    ) {
        Choices {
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
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(book) }
    if (book != null) last = book
    val shown = last ?: return

    ReaderSheet(
        visible = book != null,
        onDismiss = onDismiss,
        heightFraction = 0.55f,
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
        }
    }
}
