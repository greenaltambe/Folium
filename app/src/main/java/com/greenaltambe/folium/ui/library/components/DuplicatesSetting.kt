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
import com.greenaltambe.folium.ui.library.duplicates
import com.greenaltambe.folium.ui.library.folderName
import com.greenaltambe.folium.ui.library.folderOf
import com.greenaltambe.folium.ui.library.shelve
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.net.URLDecoder

/** Books that are there more than once; nothing at all when there are none. */
@Composable
fun DuplicatesSetting(modifier: Modifier = Modifier) {
    val books = (LocalContext.current.applicationContext as FoliumApplication)
        .container.bookRepository
    val found by remember(books) {
        combine(books.observeBooks(), books.observeStates()) { all, states ->
            duplicates(shelve(all, states, emptyList()))
        }
    }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    if (found.isEmpty()) return

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
    ) {
        found.forEachIndexed { at, copies ->
            // copies of one file share what is kept of them, so they are removed only together
            val same = copies.map { it.book.contentHash }.distinct().size == 1
            RowGroup(if (at == 0) "Duplicate books" else null) {
                copies.forEach { shelved ->
                    val book = shelved.book
                    val file = URLDecoder.decode(book.uri, "UTF-8").substringAfterLast('/')
                        .substringAfterLast(':')
                    val where = listOfNotNull(folderOf(book.uri)?.let(::folderName), file)
                        .joinToString(" / ")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(book.title, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "$where, ${"%.1f".format(book.sizeBytes / 1_000_000.0)} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val hash = book.contentHash
                        if (!same && hash != null) TextButton(
                            onClick = { scope.launch { books.setHidden(hash, true) } },
                            modifier = Modifier.semantics {
                                contentDescription = "Remove $where from the library"
                            },
                        ) { Text("Remove") }
                    }
                }
                if (same) Text(
                    "Identical files. Delete the spare one in your files app, then refresh the library.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
    }
}
