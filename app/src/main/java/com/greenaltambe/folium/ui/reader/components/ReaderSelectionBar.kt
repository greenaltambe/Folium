package com.greenaltambe.folium.ui.reader.components

import android.graphics.Rect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

internal enum class SelectionAction(val label: String, val icon: ImageVector) {
    DEFINE("Define", Icons.AutoMirrored.Filled.MenuBook),
    HIGHLIGHT("Highlight", Icons.Default.BorderColor),
    COPY("Copy", Icons.Default.ContentCopy),
    SEARCH("Search", Icons.Default.Search),
    SEND("Send to", Icons.Default.Share),
}

/**
 * The actions for selected text, floating above it, or below when there is no room. [selection]
 * is in pixels of the area this fills.
 */
@Composable
internal fun ReaderSelectionBar(selection: Rect, onAction: (SelectionAction) -> Unit) {
    Layout(
        content = {
            Surface(shape = RoundedCornerShape(24.dp), shadowElevation = 8.dp) {
                Row(Modifier.padding(4.dp)) {
                    SelectionAction.entries.forEach { action ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(role = Role.Button) { onAction(action) }
                                .widthIn(min = 64.dp)
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                        ) {
                            Icon(action.icon, contentDescription = null)
                            Text(action.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val bar = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val edge = 8.dp.roundToPx()
            val gap = 16.dp.roundToPx()
            val top = 48.dp.roundToPx() // clear of the screen's top
            val above = selection.top - gap - bar.height
            // below, the selection's handles need room too
            val y = if (above >= top) above
            else (selection.bottom + 56.dp.roundToPx())
                .coerceAtMost((constraints.maxHeight - bar.height - edge).coerceAtLeast(0))
            val x = (selection.centerX() - bar.width / 2)
                .coerceIn(edge, (constraints.maxWidth - bar.width - edge).coerceAtLeast(edge))
            bar.place(x, y)
        }
    }
}
