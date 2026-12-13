package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.RowGroup

/** One name to change, in a card under what it is. */
@Composable
internal fun NameCard(name: String, value: String, onChange: (String) -> Unit, lines: Int = 1) {
    RowGroup(name) {
        Field(value, onChange, "None", label = name, lines = lines)
    }
}

/** Under the cards: what else may be done, and the button that keeps the changes. */
@Composable
internal fun NameButtons(
    enabled: Boolean,
    onSave: () -> Unit,
    resetLabel: String? = null, // back to what the file says
    onReset: () -> Unit = {},
    note: String? = null,
) {
    if (note != null) {
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
    if (resetLabel != null) {
        RowGroup {
            ActionRow(resetLabel, Ph.ArrowCounterClockwise, onClick = onReset)
        }
    }
    Button(
        onClick = onSave,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) { Text("Save", style = MaterialTheme.typography.titleSmall) }
}
