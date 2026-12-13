package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.ShelvedBook
import kotlin.math.roundToInt

private val CARD = RoundedCornerShape(24.dp) // as the reader's cards of rows

/** One book in the list: its cover, what it is, and how the reading stands. */
@Composable
fun LibraryListItem(
    shelved: ShelvedBook,
    onClick: (String) -> Unit,
    onHeld: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val book = shelved.book
    Surface(
        shape = CARD,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .clip(CARD)
                .combinedClickable(
                    onClick = { onClick(book.uri) }, onLongClick = { onHeld(book.uri) },
                )
                .padding(12.dp),
        ) {
            Cover(book, Modifier.size(width = 56.dp, height = 84.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                book.author?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val percent = shelved.fraction?.let { (it * 100).roundToInt() }
                Text(
                    text = if (shelved.status == ReadStatus.READING && percent != null) {
                        "${shelved.status.label} · $percent%"
                    } else shelved.status.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
