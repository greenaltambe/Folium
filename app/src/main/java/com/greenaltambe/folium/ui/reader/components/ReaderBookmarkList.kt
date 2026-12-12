package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.data.parser.normalizeForSearch
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.Bookmark

/** The saved places of the open book. Tap one to go there. */
@Composable
internal fun ReaderBookmarkList(
    bookmarks: List<Bookmark>,
    chapterTitle: (Int) -> String,
    onSelected: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    if (bookmarks.isEmpty()) {
        SavedEmpty(
            icon = Icons.Outlined.BookmarkBorder,
            title = "No bookmarks yet",
            hint = "Tap the bookmark button in the top bar",
        )
        return
    }

    var query by remember { mutableStateOf("") }
    // looks in the saved words and the chapter name
    val wanted = normalizeForSearch(query).trim()
    val shown = if (wanted.isEmpty()) bookmarks else bookmarks.filter {
        normalizeForSearch(it.snippet).contains(wanted, ignoreCase = true) ||
                normalizeForSearch(chapterTitle(it.chapterIndex)).contains(wanted, ignoreCase = true)
    }

    SheetSearchField(query, { query = it }, "Search bookmarks")
    if (shown.isEmpty()) {
        SavedEmpty(Icons.Default.SearchOff, "No bookmarks match")
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(shown, key = { it.id }) { bookmark ->
            SavedRow(
                place = chapterTitle(bookmark.chapterIndex),
                createdAt = bookmark.createdAt,
                onClick = { onSelected(bookmark) },
                onDelete = { onDelete(bookmark) },
                deleteLabel = "Delete bookmark",
                modifier = Modifier.animateItem(),
            ) {
                Text(
                    text = bookmark.snippet.ifEmpty { "Saved place" },
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
