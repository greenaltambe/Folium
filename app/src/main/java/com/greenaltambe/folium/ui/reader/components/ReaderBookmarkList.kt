package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.folium.data.db.Bookmark

/** The saved places of the open book. Tap one to go there. */
/** The bookmark list as a card that pops out of its toolbar button. */
@Composable
internal fun ReaderBookmarkPopup(
    visible: Boolean,
    bookmarks: List<Bookmark>,
    chapterTitle: (Int) -> String,
    onSelected: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderPopup(visible = visible, originX = 0.4f, onDismiss = onDismiss) {
        Column(modifier = Modifier.animatedCardSize()) {
            SavedHeader("Bookmarks", bookmarks.size)
            if (bookmarks.isEmpty()) {
                SavedEmpty("No bookmarks yet. Tap the bookmark button in the top bar while reading.")
            }
            SavedList(
                items = bookmarks,
                key = { it.id },
                chapterTitle = { chapterTitle(it.chapterIndex) },
            ) { bookmark ->
                SavedCard(
                    onClick = { onSelected(bookmark) },
                    onDelete = { onDelete(bookmark) },
                    deleteLabel = "Delete bookmark",
                ) {
                    Text(
                        text = bookmark.snippet.ifEmpty { "Saved place" },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
