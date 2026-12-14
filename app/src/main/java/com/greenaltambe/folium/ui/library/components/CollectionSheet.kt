package com.greenaltambe.folium.ui.library.components

import androidx.compose.runtime.LaunchedEffect
import com.greenaltambe.folium.ui.theme.togetherWith
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.BookCollection
import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SheetTitle

private sealed interface Page {
    data object Choose : Page
    data object New : Page
    data object Manage : Page
    data class Edit(val collection: BookCollection) : Page
}

/** Which collections [books] are in; also where collections are made, renamed and deleted. */
@Composable
internal fun CollectionSheet(
    books: List<ShelvedBook>?,
    collections: List<BookCollection>,
    onSet: (List<ShelvedBook>, Long, Boolean) -> Unit,
    onCreate: (String, List<ShelvedBook>) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(books) }
    if (!books.isNullOrEmpty()) last = books
    val shown = last?.takeIf { it.isNotEmpty() } ?: return
    val open = !books.isNullOrEmpty()

    var page by remember { mutableStateOf<Page>(Page.Choose) }
    var deleting by remember { mutableStateOf<BookCollection?>(null) }
    // back to the start when opened, not while it slides away
    LaunchedEffect(open) {
        if (open) page = Page.Choose else deleting = null
    }
    val made = collections.filter { it.id != FAVOURITES }
    fun back() {
        page = if (page is Page.Edit) Page.Manage else Page.Choose
    }

    ReaderSheet(
        visible = open,
        onDismiss = onDismiss,
        heightFraction = 0.85f,
        header = {
            if (page != Page.Choose) {
                IconButton(onClick = ::back) {
                    Icon(Ph.ArrowLeft, contentDescription = "Back")
                }
            }
            SheetTitle(
                when (page) {
                    Page.Choose -> "Collections"
                    Page.New -> "New collection"
                    Page.Manage -> "Edit collections"
                    is Page.Edit -> "Edit collection"
                }
            )
        },
    ) {
        BackHandler(enabled = page != Page.Choose) { back() }
        AnimatedContent(
            targetState = page,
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
                when (at) {
                    Page.Choose -> {
                        RowGroup {
                            collections.forEach { collection ->
                                val count = shown.count { book ->
                                    book.collections.any { it.id == collection.id }
                                }
                                val all = count == shown.size
                                // said in words and shown by a tick, not by colour
                                ActionRow(
                                    collection.name,
                                    if (collection.id == FAVOURITES) Ph.BookmarkSimple
                                    else Ph.BookmarksSimple,
                                    when {
                                        all -> "Added"
                                        count > 0 -> "$count of ${shown.size} added"
                                        else -> null
                                    },
                                    Ph.Check.takeIf { all },
                                    action = if (all) "Remove" else "Add",
                                ) { onSet(shown, collection.id, !all) }
                            }
                        }
                        RowGroup {
                            ActionRow("New collection", Ph.Plus, trailing = Ph.CaretRight) {
                                page = Page.New
                            }
                            if (made.isNotEmpty()) {
                                ActionRow("Edit collections", Ph.PencilSimple, trailing = Ph.CaretRight) {
                                    page = Page.Manage
                                }
                            }
                        }
                    }
                    Page.New -> {
                        var name by remember { mutableStateOf("") }
                        val taken = collections.any { it.name.equals(name.trim(), ignoreCase = true) }
                        NameCard("Name", name, { name = it })
                        NameButtons(
                            enabled = name.isNotBlank() && !taken,
                            onSave = {
                                onCreate(name.trim(), shown)
                                page = Page.Choose
                            },
                            note = if (taken) "There is already one of that name"
                            else "The chosen books go into it",
                        )
                    }
                    Page.Manage -> RowGroup {
                        made.forEach { collection ->
                            ActionRow(collection.name, Ph.BookmarksSimple, trailing = Ph.CaretRight) {
                                page = Page.Edit(collection)
                            }
                        }
                    }
                    is Page.Edit -> {
                        var name by remember(at) { mutableStateOf(at.collection.name) }
                        val taken = collections.any {
                            it.id != at.collection.id && it.name.equals(name.trim(), ignoreCase = true)
                        }
                        NameCard("Name", name, { name = it })
                        NameButtons(
                            enabled = name.isNotBlank() && !taken,
                            onSave = {
                                onRename(at.collection.id, name.trim())
                                page = Page.Manage
                            },
                            note = "There is already one of that name".takeIf { taken },
                        )
                        RowGroup {
                            ActionRow("Delete collection", Ph.Trash, "Its books stay in your library") {
                                deleting = at.collection
                            }
                        }
                    }
                }
            }
        }
    }

    deleting?.let { collection ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${collection.name}?") },
            text = { Text("The books stay in your library.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    onDelete(collection.id)
                    page = Page.Choose
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}
