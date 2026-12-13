package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The way back for books taken out of the library; nothing at all when there are none. */
@Composable
fun RemovedBooksSetting(modifier: Modifier = Modifier) {
    val books = (LocalContext.current.applicationContext as FoliumApplication)
        .container.bookRepository
    val removed by remember(books) {
        combine(books.observeBooks(), books.observeStates()) { all, states ->
            val hidden = states.filter { it.hidden }.associateBy { it.bookHash }
            all.mapNotNull { book ->
                hidden[book.contentHash]?.let { it.bookHash to (it.title ?: book.title) }
            }.distinctBy { it.first }
        }
    }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    if (removed.isEmpty()) return

    Column(modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp)) {
        RowGroup("Removed books") {
            removed.forEach { (hash, title) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TextButton(
                        onClick = { scope.launch { books.setHidden(hash, false) } },
                        modifier = Modifier.semantics { contentDescription = "Restore $title" },
                    ) { Text("Restore") }
                }
            }
        }
    }
}
