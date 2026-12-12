package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.filled.SearchOff
import com.greenaltambe.folium.data.parser.normalizeForSearch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
internal fun ReaderHighlightList(
    highlights: List<Highlight>,
    colors: List<Int>,
    chapterTitle: (Int) -> String,
    onSelected: (Highlight) -> Unit,
    onDelete: (Highlight) -> Unit,
) {
    if (highlights.isEmpty()) {
        SavedEmpty(
            icon = Icons.Outlined.BorderColor,
            title = "No highlights yet",
            hint = "Long-press some text while reading",
        )
        return
    }

    var query by remember { mutableStateOf("") }
    // looks in the highlighted text, the note and the chapter name
    val wanted = normalizeForSearch(query).trim()
    val shown = if (wanted.isEmpty()) highlights else highlights.filter {
        it.text.contains(wanted, ignoreCase = true) ||
                normalizeForSearch(it.note.orEmpty()).contains(wanted, ignoreCase = true) ||
                normalizeForSearch(chapterTitle(it.chapterIndex)).contains(wanted, ignoreCase = true)
    }

    SheetSearchField(query, { query = it }, "Search highlights and notes")
    if (shown.isEmpty()) {
        SavedEmpty(Icons.Default.SearchOff, "No highlights match")
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(shown, key = { it.id }) { highlight ->
            SavedRow(
                place = chapterTitle(highlight.chapterIndex),
                createdAt = highlight.createdAt,
                onClick = { onSelected(highlight) },
                onDelete = { onDelete(highlight) },
                deleteLabel = "Delete highlight",
                modifier = Modifier.animateItem(),
            ) {
                val color = colors[highlight.color.coerceIn(colors.indices)]
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(background = Color(color))) { append(highlight.text) }
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                )
                highlight.note?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
