package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A footnote that was tapped: its text, and where it lives in the book. */
data class Footnote(val text: String, val href: String, val fragment: String?)

/** Shows a footnote over the page, so the reader does not lose their place. */
@Composable
internal fun ReaderNotePopup(
    visible: Boolean,
    note: Footnote?,
    onGoToNote: (Footnote) -> Unit,
    onDismiss: () -> Unit,
) {
    ReaderPopup(visible = visible, originX = 0.5f, onDismiss = onDismiss) {
        if (note == null) return@ReaderPopup

        Column(modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 12.dp, bottom = 8.dp)) {
            Text(text = "Note", style = MaterialTheme.typography.titleMedium)

            // long notes scroll; the buttons stay put
            Text(
                text = note.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, end = 8.dp),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = { onGoToNote(note) }) { Text("Go to note") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }
}
