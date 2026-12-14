package com.greenaltambe.folium.ui.library.components

import androidx.compose.runtime.LaunchedEffect
import com.greenaltambe.folium.ui.theme.togetherWith
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.MaterialTheme
import com.greenaltambe.folium.ui.library.ShelfEntry
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.ReadStatus
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.firstAuthor
import com.greenaltambe.folium.ui.library.usualSpelling
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import com.greenaltambe.folium.ui.reader.components.cardInset

/** What can be done with several books at once. */
internal class BulkActions(
    val setStatus: (List<ShelvedBook>, ReadStatus) -> Unit,
    val editSeries: (List<ShelvedBook>) -> Unit,
    val removeSeries: (List<ShelvedBook>) -> Unit,
    val resetSeries: (List<ShelvedBook>) -> Unit,
    val collect: (List<ShelvedBook>) -> Unit, // the collections sheet
    val setAuthor: (List<ShelvedBook>, String?) -> Unit,
    val startOver: (List<ShelvedBook>) -> Unit,
    val remove: (List<ShelvedBook>) -> Unit,
    val open: (String) -> Unit = {}, // a series' own shelf
    val read: (String) -> Unit = {},
    val rename: (List<ShelvedBook>, String) -> Unit = { _, _ -> },
    val pick: (List<ShelvedBook>) -> Unit = {},
)

private enum class BulkAsk { START_OVER, REMOVE }

private enum class Naming { NONE, AUTHOR, SERIES }

/** The menu of several books: those picked, or the whole of a [series]. */
@Composable
internal fun BulkSheet(
    visible: Boolean,
    books: List<ShelvedBook>,
    actions: BulkActions,
    onDismiss: () -> Unit,
    series: String? = null,
    inside: Boolean = false, // already on the series' own page
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(books) }
    var lastSeries by remember { mutableStateOf(series) }
    if (visible) {
        last = books
        lastSeries = series
    }
    var naming by remember { mutableStateOf(Naming.NONE) } // on a page of its own
    var asking by remember { mutableStateOf<BulkAsk?>(null) }
    // back to the start when opened, not while it slides away
    LaunchedEffect(visible) {
        if (visible) naming = Naming.NONE else asking = null
    }
    val context = LocalContext.current
    val count = if (last.size == 1) "1 book" else "${last.size} books"

    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        header = {
            if (naming != Naming.NONE) {
                IconButton(onClick = { naming = Naming.NONE }) {
                    Icon(Ph.ArrowLeft, contentDescription = "Back to options")
                }
            }
            val title = when (naming) {
                Naming.AUTHOR -> "Set author"
                Naming.SERIES -> "Rename series"
                Naming.NONE -> lastSeries ?: "$count selected"
            }
            if (naming == Naming.NONE && lastSeries != null) {
                // a series' name may be long: it has the whole width, the count under it
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                        .semantics(mergeDescendants = true) { heading() },
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        count,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else SheetTitle(title)
        },
    ) {
        BackHandler(enabled = naming != Naming.NONE) { naming = Naming.NONE }
        AnimatedContent(
            targetState = naming,
            transitionSpec = { fadeIn(tween(220, 60)) togetherWith fadeOut(tween(120)) },
            label = "page",
        ) { at ->
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                if (at == Naming.AUTHOR) {
                    Author(last, count) {
                        actions.setAuthor(last, it)
                        naming = Naming.NONE
                    }
                    return@Column
                }
                val whole = lastSeries
                if (at == Naming.SERIES && whole != null) {
                    Rename(whole) {
                        actions.rename(last, it)
                        onDismiss()
                    }
                    return@Column
                }
                if (whole != null) {
                    // the one being read, else the next to be
                    val next = ShelfEntry.Stack(whole, last).takeIf { last.isNotEmpty() }?.lead
                    RowGroup {
                        if (next != null) {
                            ActionRow(
                                if (next.status == ReadStatus.READING) "Continue reading" else "Read next",
                                Ph.BookOpen,
                                next.book.title,
                            ) {
                                onDismiss()
                                actions.read(next.book.uri)
                            }
                        }
                        if (!inside) ActionRow("Open series", Ph.Books, trailing = Ph.CaretRight) {
                            onDismiss()
                            actions.open(whole)
                        }
                        ActionRow("Select books", Ph.ListChecks) {
                            onDismiss()
                            actions.pick(last)
                        }
                    }
                }

                RowGroup("Mark all as") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.cardInset(),
                    ) {
                        ReadStatus.entries.forEach { status ->
                            // lit only when they all have it
                            val chosen = last.isNotEmpty() && last.all { it.status == status }
                            BouncyChip(
                                onClick = { actions.setStatus(last, status) },
                                selected = chosen,
                                horizontalPadding = 16.dp,
                                minHeight = 48.dp,
                                modifier = Modifier.semantics { selected = chosen },
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        status.icon,
                                        contentDescription = null,
                                        Modifier.size(20.dp),
                                    )
                                    Text(status.label)
                                }
                            }
                        }
                    }
                }

                RowGroup("Organise") {
                    ActionRow("Add to collection", Ph.BookmarksSimple, trailing = Ph.CaretRight) {
                        actions.collect(last)
                    }
                    if (lastSeries != null) {
                        ActionRow("Rename series", Ph.PencilSimple, trailing = Ph.CaretRight) {
                            naming = Naming.SERIES
                        }
                        ActionRow("Change numbering", Ph.Bookmarks, trailing = Ph.CaretRight) {
                            actions.editSeries(last)
                        }
                        ActionRow("Ungroup series", Ph.Minus, "The books stay in your library") {
                            onDismiss()
                            actions.removeSeries(last)
                        }
                    } else {
                        ActionRow("Add to series", Ph.Bookmarks, trailing = Ph.CaretRight) {
                            actions.editSeries(last)
                        }
                        if (last.any { it.series != null }) {
                            ActionRow("Remove from series", Ph.Minus) { actions.removeSeries(last) }
                        }
                    }
                    if (last.any { it.seriesByHand }) {
                        ActionRow(
                            "Use the files' series", Ph.ArrowCounterClockwise,
                            "Undoes your series changes",
                        ) { actions.resetSeries(last) }
                    }
                    ActionRow("Set author", Ph.User, trailing = Ph.CaretRight) { naming = Naming.AUTHOR }
                    ActionRow("Share the files", Ph.ShareNetwork) { shareAll(context, last) }
                }

                RowGroup("Careful") {
                    ActionRow("Start over", Ph.ArrowCounterClockwise, "Clears your places") {
                        asking = BulkAsk.START_OVER
                    }
                    ActionRow("Remove from library", Ph.Trash, "The files stay on your phone") {
                        asking = BulkAsk.REMOVE
                    }
                }
            }
        }
    }

    asking?.let { ask ->
        val removing = ask == BulkAsk.REMOVE
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(if (removing) "Remove $count?" else "Start $count over?") },
            text = {
                Text(
                    if (removing) "The files are not deleted. You can bring the books back from Settings."
                    else "Your places will be cleared. Bookmarks and highlights stay."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    if (removing) actions.remove(last) else actions.startOver(last)
                    onDismiss()
                }) { Text(if (removing) "Remove" else "Start over") }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } },
        )
    }
}

// one author for all of them: also how two spellings of a name are made one
@Composable
private fun Author(books: List<ShelvedBook>, count: String, onSave: (String?) -> Unit) {
    var author by remember {
        val names = books.mapNotNull { firstAuthor(it.book.author) }
        mutableStateOf(if (names.isEmpty()) "" else usualSpelling(names))
    }
    NameCard("Author", author, { author = it })
    NameButtons(
        enabled = author.isNotBlank(),
        onSave = { onSave(author.trim()) },
        resetLabel = "Use the files' own",
        onReset = { onSave(null) },
        note = "Given to $count",
    )
}

@Composable
private fun Rename(series: String, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(series) }
    NameCard("Series name", name, { name = it })
    NameButtons(
        enabled = name.isNotBlank(),
        onSave = { onSave(name.trim()) },
        note = "Using another series' name joins the two",
    )
}

private fun shareAll(context: Context, books: List<ShelvedBook>) {
    val uris = ArrayList<Uri>(books.map { it.book.uri.toUri() })
    if (uris.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType("application/epub+zip")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri("Books", uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}
