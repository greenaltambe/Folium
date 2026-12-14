package com.greenaltambe.folium.ui.folders

import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.indication
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.components.BookCell
import com.greenaltambe.folium.ui.library.components.Caption
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.FRONT
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.library.components.LocalHoldMotion
import com.greenaltambe.folium.ui.library.components.MoreButton
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.Role
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.data.db.ScanDirectory
import com.greenaltambe.folium.data.scanner.isLinkedFile
import com.greenaltambe.folium.ui.library.LibrarySettingsUiState
import com.greenaltambe.folium.ui.library.LibrarySettingsViewModel
import com.greenaltambe.folium.ui.library.LibraryUiState
import com.greenaltambe.folium.ui.library.LibraryViewModel
import com.greenaltambe.folium.ui.library.components.LibraryListItem
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton

/** The folders books are read from, to be walked through like any others. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    onBookClick: (String) -> Unit,
    navigationBar: @Composable () -> Unit,
    onMoved: () -> Unit = {}, // into or out of a folder
    folders: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory),
    library: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory),
) {
    val state by folders.uiState.collectAsStateWithLifecycle()
    val picked = state as? LibrarySettingsUiState.Success
    val books = (library.uiState as? LibraryUiState.Success)?.library.orEmpty()

    // the picked folder that is open, and how far down in it
    var root by rememberSaveable { mutableStateOf<String?>(null) }
    var down by rememberSaveable { mutableStateOf(emptyList<String>().joinToString("/")) }
    val path = down.split('/').filter { it.isNotEmpty() }
    val open = picked?.scanDirectoryList?.find { it.uri == root }
    var removing by remember { mutableStateOf<ScanDirectory?>(null) }

    fun up() {
        if (path.isEmpty()) root = null else down = path.dropLast(1).joinToString("/")
    }
    BackHandler(enabled = open != null) { up() }
    LaunchedEffect(root, down) { onMoved() }

    val addFolder = rememberFolderPicker(folders::addDirectory)

    // every book under the folder opened, with the folders between
    val placed = remember(books, open) {
        if (open == null) emptyList() else {
            val treeId = DocumentsContract.getTreeDocumentId(open.uri.toUri())
            books.filter { it.book.directoryUri == open.uri }.map {
                it to subfolders(treeId, DocumentsContract.getDocumentId(it.book.uri.toUri()))
            }
        }
    }
    val contents = remember(placed, open, down) {
        if (open == null) null else contentsOf(placed, path)
    }
    val opening = LocalBookOpening.current

    // said once, in passing
    val told = remember { SnackbarHostState() }
    val result = picked?.lastScanResult
    LaunchedEffect(result) {
        if (result == null) return@LaunchedEffect
        val found = if (result.found == 1) "Found 1 book" else "Found ${result.found} books"
        try {
            told.showSnackbar(
                found + if (result.failed > 0) ", ${result.failed} couldn't be read" else "",
            )
        } finally {
            folders.scanResultSeen()
        }
    }

    Scaffold(
        bottomBar = navigationBar,
        snackbarHost = { SnackbarHost(told) },
        topBar = {
            TopAppBar(
                expandedHeight = 52.dp,
                title = {
                    Text(
                        text = path.lastOrNull() ?: open?.displayName ?: "Folders",
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium,
                        overflow = TextOverflow.Ellipsis,
                        // a screen reader cannot pull, so it has the scan here
                        modifier = Modifier.semantics {
                            customActions = listOf(
                                CustomAccessibilityAction("Scan folders for books") {
                                    folders.scanAllDirectories(); true
                                }
                            )
                        },
                    )
                },
                navigationIcon = {
                    if (open != null) Box(Modifier.padding(start = 8.dp, end = 4.dp)) {
                        BouncyToolbarButton(
                            icon = Ph.ArrowLeft,
                            contentDescription = "Up one folder",
                            onClick = ::up,
                            compact = true,
                        )
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        val grid = library.foldersGrid
                        BouncyToolbarButton(
                            icon = if (grid) Ph.ListBullets else Ph.SquaresFour,
                            contentDescription = if (grid) "Show as a list" else "Show as a grid",
                            onClick = { library.showFoldersAsGrid(!grid) },
                            compact = true,
                        )
                        BouncyToolbarButton(
                            icon = Ph.FolderPlus,
                            contentDescription = "Add a folder",
                            compact = true,
                            onClick = addFolder,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            // the folders here: those picked, or those inside the one opened
            val tiles = if (contents == null) {
                // single files linked by hand are not folders to walk through
                picked?.scanDirectoryList.orEmpty()
                    .filterNot { isLinkedFile(it.uri) }
                    .map { directory ->
                        val within = books.filter { it.book.directoryUri == directory.uri }
                        Tile(
                            key = directory.uri,
                            name = directory.displayName,
                            count = within.size,
                            covers = within.take(4),
                            open = { root = directory.uri; down = "" },
                            remove = { removing = directory },
                        )
                    }
            } else contents.folders.map { folder ->
                val inside = (path + folder.name)
                Tile(
                    key = "folder:${folder.name}",
                    name = folder.name,
                    count = folder.books,
                    covers = placed.filter { (_, at) -> at.take(inside.size) == inside }
                        .take(4).map { it.first },
                    open = { down = inside.joinToString("/") },
                )
            }
            val here = contents?.books.orEmpty()
            val empty = when {
                contents == null && picked != null && tiles.isEmpty() ->
                    "No folders yet. Add one with the button at the top."
                contents != null && tiles.isEmpty() && here.isEmpty() ->
                    "No books here. Pull down to look again."
                else -> null
            }
            val bottom = paddingValues.calculateBottomPadding()

            PullToRefreshBox(
                isRefreshing = picked?.isScanningForBooks == true,
                onRefresh = folders::scanAllDirectories,
                modifier = Modifier.fillMaxSize(),
            ) {
                // each folder keeps its own place
                if (library.foldersGrid) key(root, down) {
                    // large text gets fewer, wider covers, as in the library's grid
                    val wider = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
                    CompositionLocalProvider(LocalHoldMotion provides library.holdMotion) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(96.dp * wider),
                            contentPadding = PaddingValues(
                                start = 20.dp, top = 12.dp, end = 20.dp, bottom = 16.dp + bottom,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            empty?.let {
                                item(span = { GridItemSpan(maxLineSpan) }) { Note(it) }
                            }
                            items(tiles, key = { it.key }) { FolderTile(it) }
                            items(here, key = { it.book.uri }) { shelved ->
                                BookCell(
                                    shelved,
                                    onTake = {
                                        if (library.openMotion) opening.take(it) else {
                                            opening.forget()
                                            onBookClick(it.book.uri)
                                        }
                                    },
                                    onPick = {}, onHeld = null, copy = "folders",
                                    onMore = null, picking = false, picked = null, numbered = false,
                                )
                            }
                        }
                    }
                } else key(root, down) {
                    LazyColumn(
                        // flat rows parted by thin lines, like the reader's list of chapters
                        contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp + bottom),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        empty?.let { item { Note(it) } }
                        itemsIndexed(tiles, key = { _, it -> it.key }) { at, tile ->
                            if (at > 0) Line()
                            FolderRow(tile)
                        }
                        itemsIndexed(here, key = { _, it -> it.book.uri }) { at, it ->
                            if (at > 0 || tiles.isNotEmpty()) Line()
                            LibraryListItem(
                            shelved = it,
                            onClick = { uri ->
                                opening.forget() // a row has no cover to take out
                                onBookClick(uri)
                            },
                            flat = true,
                        )
                        }
                    }
                }
            }
        }
    }

    removing?.let { directory ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${directory.displayName}?") },
            text = {
                Text(
                    "Its books leave the library. The files stay, and so do your places and " +
                            "highlights."
                )
            },
            confirmButton = {
                TextButton({
                    folders.removeDirectory(directory)
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton({ removing = null }) { Text("Cancel") } },
        )
    }
}

// asks for a folder and keeps the right to read it
@Composable
internal fun rememberFolderPicker(onPicked: (uri: String, name: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }
        val name = DocumentFile.fromTreeUri(context, uri)?.name
            ?: uri.lastPathSegment ?: "Unknown folder"
        onPicked(uri.toString(), name)
    }
    return { launcher.launch(null) }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun Line() {
    HorizontalDivider(Modifier.padding(horizontal = 24.dp))
}

// one folder as it is shown, whether picked or found inside another
private class Tile(
    val key: String,
    val name: String,
    val count: Int,
    val covers: List<ShelvedBook>, // a few of its books, to know it by
    val open: () -> Unit,
    val remove: (() -> Unit)? = null, // only a picked folder can be taken away
) {
    val said get() = if (count == 1) "1 book" else "$count books"
}

// up to four of the folder's covers, or its mark when it holds none
@Composable
private fun Preview(tile: Tile, shape: Shape, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (tile.covers.isEmpty()) {
            Icon(Ph.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        } else Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxSize().padding(5.dp),
        ) {
            for (row in 0..1) Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f),
            ) {
                for (column in 0..1) {
                    val place = Modifier.weight(1f).fillMaxHeight()
                    val book = tile.covers.getOrNull(row * 2 + column)
                    if (book == null) Spacer(place) else Cover(book.book, place)
                }
            }
        }
    }
}

// a folder among the covers: the size and corners of one, holding a few of its own
@Composable
private fun FolderTile(tile: Tile) {
    var menu by remember { mutableStateOf(false) }
    val press = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = press,
                indication = null, // drawn on the tile, which has corners of its own
                role = Role.Button, onClickLabel = "Open folder", onClick = tile.open,
            )
            .clearAndSetSemantics {
                contentDescription = "Folder ${tile.name}, ${tile.said}"
                role = Role.Button
                onClick("Open folder") { tile.open(); true }
                tile.remove?.let { remove ->
                    customActions = listOf(
                        CustomAccessibilityAction("Remove folder") { remove(); true }
                    )
                }
            }
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            // edged rather than lifted: a shadow is heavy round so pale a tile
            Preview(
                tile, FRONT,
                Modifier
                    .fillMaxSize()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, FRONT),
            )
            Box(Modifier.fillMaxSize().clip(FRONT).indication(press, ripple()))
            tile.remove?.let { remove ->
                Box(Modifier.align(Alignment.BottomEnd)) {
                    MoreButton({ menu = true })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Remove folder") },
                            leadingIcon = { Icon(Ph.Trash, contentDescription = null) },
                            onClick = { menu = false; remove() },
                        )
                    }
                }
            }
        }
        Caption(tile.name, tile.said)
    }
}

// in the list, the preview is as wide as a cover, so names line up with the books'
@Composable
private fun FolderRow(tile: Tile) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = tile.open)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Preview(tile, RoundedCornerShape(12.dp), Modifier.size(width = 56.dp, height = 84.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = tile.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tile.said,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        tile.remove?.let { remove ->
            IconButton(remove) {
                Icon(Ph.Trash, contentDescription = "Remove ${tile.name}")
            }
        }
    }
}
