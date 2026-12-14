package com.greenaltambe.folium.ui.discover

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.dropShadow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.download.coverOf
import com.greenaltambe.folium.data.download.epubOf
import com.greenaltambe.folium.data.download.safeName
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.FRONT
import com.greenaltambe.folium.ui.library.components.LIFT
import java.util.Locale
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SheetTitle

/** A book from the catalogue: what it is, where it would be saved, and the button that does it. */
@Composable
internal fun BookSheet(discover: DiscoverViewModel, onRead: (String) -> Unit) {
    val open = discover.chosen
    // kept while the sheet slides away
    var last by remember { mutableStateOf(open) }
    if (open != null) last = open
    val chosen = last ?: return

    val context = LocalContext.current
    var changing by remember(chosen) { mutableStateOf(false) } // where it goes
    var named by remember(chosen) { mutableStateOf("") } // a new folder
    val booksFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { if (it != null) discover.useBooksFolder(it) }
    val otherFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) {
        if (it != null) {
            discover.useOtherFolder(it)
            changing = false
        }
    }

    ReaderSheet(
        visible = open != null,
        onDismiss = discover::close,
        heightFraction = 0.92f,
        header = { SheetTitle(if (changing) "Save to" else "About this book") },
    ) {
        val destination = chosen.destination
        val epub = epubOf(chosen.book)
        BackHandler(changing) { changing = false }
        val padded = Modifier.padding(horizontal = 16.dp)
        if (changing && destination != null) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = padded
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                fun to(folder: String) {
                    chosen.destination = destination.copy(folder = folder)
                    changing = false
                }
                TextField(
                    value = named,
                    onValueChange = { named = it },
                    singleLine = true,
                    placeholder = { Text("New folder, such as a series") },
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (safeName(named).isNotEmpty()) BouncyChip(
                    onClick = { to(safeName(named)) }, selected = true,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Use “${safeName(named)}”") }
                RowGroup(destination.rootName) {
                    ActionRow("No folder of its own", Ph.Books, onClick = { to("") })
                    chosen.folders.forEach { name ->
                        ActionRow(name, Ph.Folder, onClick = { to(name) })
                    }
                }
                RowGroup {
                    ActionRow(
                        "Another folder…", Ph.FolderOpen, detail = "Anywhere else on the phone",
                        onClick = { otherFolder.launch(null) },
                    )
                }
            }
            return@ReaderSheet
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = padded
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            val book = chosen.book
            // its room is kept while the picture comes, so nothing moves
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(width = 112.dp, height = 168.dp).dropShadow(FRONT, LIFT)) {
                    Cover(
                        book.title, chosen.author, chosen.picture ?: remoteCover(coverOf(book)),
                        Modifier.fillMaxSize(), shape = FRONT,
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        book.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (chosen.authors.isNotEmpty()) Text(
                        chosen.authors.joinToString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val facts = listOfNotNull(
                        book.language.takeIf { it.isNotEmpty() }
                            ?.let { Locale.forLanguageTag(it).displayLanguage },
                        epub?.bytes?.takeIf { it > 0 }
                            ?.let { Formatter.formatShortFileSize(context, it) },
                        "EPUB".takeIf { epub != null },
                    )
                    Text(
                        facts.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (discover.has(book.title, chosen.author)) Text(
                        "Already in your library",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (book.summary.isNotEmpty()) Text(book.summary, style = MaterialTheme.typography.bodyLarge)
        }

        // always in the same place, under whatever is being read
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = padded.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
        ) {
            if (epub == null) {
                Text("This one has no EPUB, so it can't be read here.")
                return@Column
            }
            if (destination != null) RowGroup {
                ActionRow(
                    destination.shown, Ph.Folder, detail = "Save to · tap to change",
                    trailing = Ph.CaretRight,
                    enabled = chosen.progress == null,
                    onClick = { changing = true },
                )
            }
            chosen.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            val progress = chosen.progress
            if (progress != null) LinearProgressIndicator(
                progress = { progress }, modifier = Modifier.fillMaxWidth(),
            )
            val waiting = chosen.placing && destination == null
            val fetching = progress != null && !chosen.writing
            val read = chosen.saved
            BouncyChip(
                onClick = {
                    when {
                        read != null -> {
                            discover.close()
                            onRead(read)
                        }

                        chosen.done -> discover.close()
                        fetching -> discover.cancel(chosen)
                        progress != null || waiting -> Unit
                        destination == null -> booksFolder.launch(null)
                        else -> discover.download()
                    }
                },
                selected = progress == null && !waiting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        read != null -> "Read now"
                        chosen.done -> "Saved · Close"
                        fetching -> "Cancel download"
                        chosen.adding -> "Adding to your library…"
                        progress != null -> "Saving…"
                        waiting -> "Looking at your folders…"
                        destination == null -> "Choose your books folder"
                        else -> if (chosen.file != null) "Save" else "Download"
                    },
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
