package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.ShelfEntry
import com.greenaltambe.folium.ui.library.ShelvedBook

private val CARD = RoundedCornerShape(24.dp) // as the reader's cards of rows

/** One book in the list: its cover, what it is, and how the reading stands. */
@Composable
fun LibraryListItem(
    shelved: ShelvedBook,
    onClick: (String) -> Unit,
    onHeld: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    picked: Int? = null, // its place among the books picked
    numbered: Boolean = false,
    onMore: ((String) -> Unit)? = null,
    flat: Boolean = false, // a bare row, for a list parted by lines
) {
    val book = shelved.book
    Surface(
        shape = if (flat) RectangleShape else CARD,
        color = if (flat) Color.Transparent
        else if (picked != null) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .clip(if (flat) RectangleShape else CARD)
                .combinedClickable(
                    onClick = { onClick(book.uri) },
                    onLongClick = onHeld?.let { held -> { held(book.uri) } },
                    onLongClickLabel = onHeld?.let { "Select" },
                )
                .padding(horizontal = if (flat) 24.dp else 12.dp, vertical = 12.dp),
        ) {
            Cover(
                book, Modifier.size(width = 56.dp, height = 84.dp),
                mark = when (shelved.status) {
                    ReadStatus.READING -> (shelved.fraction ?: 0f).coerceAtMost(0.99f)
                    ReadStatus.FINISHED -> 1f
                    else -> null
                },
            )
            Column(Modifier.weight(1f)) {
                if (numbered) shelved.seriesIndex?.let {
                    Text("Book ${volume(it)}", style = MaterialTheme.typography.labelSmall)
                }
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
                val percent = shelved.fraction?.let { (it * 100).toInt() } // never rounds up to done
                Text(
                    text = if (shelved.status == ReadStatus.READING && percent != null) {
                        "${shelved.status.label} · $percent%"
                    } else if (picked != null) "Selected, ${picked + 1}" else shelved.status.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (onMore != null) BouncyToolbarButton(
                icon = Ph.DotsThreeVerticalBold,
                contentDescription = "Options for ${book.title}",
                onClick = { onMore(book.uri) },
            )
        }
    }
}

/** A series in the list, opening onto its volumes. */
@Composable
fun SeriesListItem(
    stack: ShelfEntry.Stack,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    onMore: ((String) -> Unit)? = null,
) {
    Surface(
        onClick = { onOpen(stack.name) },
        shape = CARD,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Cover(stack.lead.book, Modifier.size(width = 56.dp, height = 84.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stack.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${stack.books.size} books",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onMore != null) BouncyToolbarButton(
                icon = Ph.DotsThreeVerticalBold,
                contentDescription = "Options for ${stack.name}",
                onClick = { onMore(stack.name) },
            )
        }
    }
}
