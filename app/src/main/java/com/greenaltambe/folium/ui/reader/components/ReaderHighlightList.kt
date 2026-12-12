package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.unit.Dp
import com.greenaltambe.folium.data.parser.normalizeForSearch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.Highlight

/** Every highlight in the book, in reading order. Tap one to go there. */
@Composable
internal fun ReaderHighlightListPopup(
    visible: Boolean,
    highlights: List<Highlight>,
    colors: List<Int>,
    chapterTitle: (Int) -> String,
    onSelected: (Highlight) -> Unit,
    onDelete: (Highlight) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // every new opening starts with an empty search
    LaunchedEffect(visible) {
        if (!visible) query = ""
    }
    // looks in the highlighted text, the note and the chapter name
    val wanted = normalizeForSearch(query).trim()
    val shown = if (wanted.isEmpty()) highlights else highlights.filter {
        it.text.contains(wanted, ignoreCase = true) ||
                normalizeForSearch(it.note.orEmpty()).contains(wanted, ignoreCase = true) ||
                normalizeForSearch(chapterTitle(it.chapterIndex)).contains(wanted, ignoreCase = true)
    }

    ReaderPopup(
        visible = visible,
        originX = 0.5f,
        onDismiss = onDismiss,
        maxHeight = Dp.Unspecified,
    ) {
        Column(modifier = Modifier.animatedCardSize()) {
            SavedHeader("Highlights", highlights.size)
            if (highlights.isEmpty()) {
                SavedEmpty("No highlights yet. Long-press some text while reading.")
            } else if (highlights.size > 4) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search highlights and notes") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
                if (shown.isEmpty()) SavedEmpty("No highlights match")
            }

            SavedList(
                items = shown,
                key = { it.id },
                chapterTitle = { chapterTitle(it.chapterIndex) },
            ) { highlight ->
                SavedCard(
                    onClick = { onSelected(highlight) },
                    onDelete = { onDelete(highlight) },
                    deleteLabel = "Delete highlight",
                    // the colour as a bar, solid so faint highlights still show
                    accent = Color(colors[highlight.color.coerceIn(colors.indices)]).copy(alpha = 1f),
                ) {
                    Text(
                        text = highlight.text,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    highlight.note?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
