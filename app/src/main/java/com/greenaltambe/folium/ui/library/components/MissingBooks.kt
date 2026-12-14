package com.greenaltambe.folium.ui.library.components

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.OtherBook
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.ui.reader.components.RowGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What can be done about a missing book, and how the last attempt went. */
private class MissingActions(
    val find: (Book) -> Unit,
    val remove: (Book) -> Unit,
    val busy: Boolean,
    val said: String?,
)

@Composable
private fun rememberMissingActions(
    onRelinked: (String) -> Unit = {},
    onRemoved: () -> Unit = {},
): MissingActions {
    val container = (LocalContext.current.applicationContext as FoliumApplication).container
    val files = container.libraryFiles
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    // kept while the file picker is up, which may take the app's page with it
    var finding by rememberSaveable { mutableStateOf<String?>(null) }
    // the book asked about, and every one that is missing
    var asked by remember { mutableStateOf<Pair<Book, List<Book>>?>(null) }

    // [work] gives back what to do next, which is only done if this page is still here
    fun run(failed: String, work: suspend () -> () -> Unit) {
        busy = true
        said = null
        scope.launch {
            try {
                // once begun it is finished, though the page be left
                val then = withContext(NonCancellable) { work() }
                ensureActive()
                said = null
                then()
            } catch (e: CancellationException) {
                throw e
            } catch (_: OtherBook) {
                said = "That is a different file. Pick the same book."
            } catch (e: Exception) {
                Log.w("MissingBooks", failed, e)
                said = failed
            }
            busy = false
        }
    }

    fun remove(books: List<Book>) = run("Could not remove it") {
        files.remove(books)
        onRemoved
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val wanted = finding
        if (uri == null || wanted == null) return@rememberLauncherForActivityResult
        run("Could not use that file") {
            val found = container.bookRepository.getBook(wanted)?.let { files.relink(it, uri) }
            val then = { if (found != null) onRelinked(found) }
            then
        }
        said = "Looking for the book\u2026"
    }

    asked?.let { (book, missing) ->
        AlertDialog(
            onDismissRequest = { asked = null },
            title = { Text("Remove missing books?") },
            text = {
                val others = missing.size - 1
                Text(
                    (if (others == 1) "1 other book is" else "$others other books are") +
                            " also missing. Reading places and notes are kept either way."
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton({ asked = null; remove(missing) }) {
                        Text("Remove all ${missing.size}")
                    }
                    TextButton({ asked = null; remove(listOf(book)) }) { Text("Only this one") }
                    TextButton({ asked = null }) { Text("Cancel") }
                }
            },
        )
    }

    return MissingActions(
        find = {
            finding = it.uri
            picker.launch(arrayOf("*/*"))
        },
        remove = { book ->
            scope.launch {
                val missing = files.observeMissing().first()
                if (missing.any { it.uri != book.uri }) {
                    asked = book to (missing.filterNot { it.uri == book.uri } + book)
                } else remove(listOf(book))
            }
        },
        busy = busy,
        said = said,
    )
}

@Composable
private fun Said(text: String?, modifier: Modifier = Modifier) {
    if (text != null) Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Shown in place of a book whose file is no longer where it was. */
@Composable
fun MissingBookPage(
    book: Book,
    onRelinked: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = rememberMissingActions(onRelinked, onRemoved = onClose)
    Surface(modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp),
        ) {
            Text(
                "This book is no longer available",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "The file for \u201c${book.title}\u201d was moved or deleted.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button({ actions.find(book) }, enabled = !actions.busy) { Text("Find the file") }
            OutlinedButton({ actions.remove(book) }, enabled = !actions.busy) {
                Text("Remove from library")
            }
            TextButton(onClose) { Text("Back to library") }
            Said(actions.said)
        }
    }
}

/** Every book whose file has gone; nothing at all when there are none. */
@Composable
fun MissingBooksSetting(modifier: Modifier = Modifier) {
    val files = (LocalContext.current.applicationContext as FoliumApplication).container.libraryFiles
    val missing by remember(files) { files.observeMissing() }.collectAsState(emptyList())
    val actions = rememberMissingActions()
    if (missing.isEmpty()) return

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
    ) {
        RowGroup("Missing books") {
            missing.forEach { book ->
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp)) {
                    Text(book.title, style = MaterialTheme.typography.bodyLarge)
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(
                            onClick = { actions.find(book) },
                            enabled = !actions.busy,
                            modifier = Modifier.semantics {
                                contentDescription = "Find the file of ${book.title}"
                            },
                        ) { Text("Find") }
                        TextButton(
                            onClick = { actions.remove(book) },
                            enabled = !actions.busy,
                            modifier = Modifier.semantics {
                                contentDescription = "Remove ${book.title} from the library"
                            },
                        ) { Text("Remove") }
                    }
                }
            }
        }
        Said(actions.said, Modifier.padding(horizontal = 20.dp))
    }
}
