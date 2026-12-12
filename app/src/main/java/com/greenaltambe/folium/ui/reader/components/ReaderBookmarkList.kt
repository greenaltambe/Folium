package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.Bookmark

/** The saved places of the open book. Tap one to go there. */
@Composable
private fun ReaderBookmarkList(
    bookmarks: List<Bookmark>,
    chapterTitle: (Int) -> String,
    onSelected: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (bookmarks.isEmpty()) {
        Text(
            text = "No bookmarks yet. Tap the bookmark button in the top bar while reading.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = modifier.padding(horizontal = 24.dp, vertical = 24.dp),
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(bookmarks, key = { it.id }) { bookmark ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelected(bookmark) }
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chapterTitle(bookmark.chapterIndex),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (bookmark.snippet.isNotEmpty()) {
                        Text(
                            text = bookmark.snippet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = { onDelete(bookmark) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete bookmark")
                }
            }
        }
    }
}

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
    ReaderPopup(visible = visible, originX = 0.5f, onDismiss = onDismiss) {
        Column {
            Text(
                text = "Bookmarks",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
            ReaderBookmarkList(bookmarks, chapterTitle, onSelected, onDelete)
        }
    }
}
