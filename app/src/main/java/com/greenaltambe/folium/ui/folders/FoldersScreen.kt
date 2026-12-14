package com.greenaltambe.folium.ui.folders

import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.folium.ui.navigation.Page
import com.greenaltambe.folium.ui.navigation.FoldersSwitch
import com.greenaltambe.folium.ui.navigation.SettingsButton
import com.greenaltambe.folium.ui.library.components.ReportScroll
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.greenaltambe.folium.ui.library.components.rearranging
import com.greenaltambe.folium.ui.library.components.arriving
import com.greenaltambe.folium.ui.library.components.islandComes
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
import com.greenaltambe.folium.ui.reader.components.cardInset
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.MenuRow
import com.greenaltambe.folium.ui.library.components.icon
import com.greenaltambe.folium.ui.library.components.TitleIsland
import com.greenaltambe.folium.ui.library.components.Island
import com.greenaltambe.folium.ui.library.arrange
import com.greenaltambe.folium.ui.library.LibrarySort
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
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
    var sorting by remember { mutableStateOf(false) }
    val offTop = remember { mutableStateOf(false) } // for the islands' shadows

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
            Box {
                // keeps the status bar readable over what scrolls beneath it
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                )
                val inside = books.count { it.book.directoryUri == open?.uri }
                val count = when {
                    open == null -> picked?.scanDirectoryList.orEmpty()
                        .count { !isLinkedFile(it.uri) }
                    path.isEmpty() -> inside
                    else -> placed.count { (_, at) -> at.take(path.size) == path }
                }
                val what = if (open == null) "folder" else "book"
                // the islands change hands as the library's do on entering a group
                CompositionLocalProvider(LocalScrolled provides offTop) {
                    AnimatedContent(
                        targetState = Heading(
                            place = open?.let { "${it.uri}\n$down" },
                            title = path.lastOrNull() ?: open?.displayName ?: "Folders",
                            detail = if (count == 1) "1 $what" else "$count ${what}s",
                        ),
                        contentKey = { it.place },
                        transitionSpec = {
                            EnterTransition.None togetherWith
                                    ExitTransition.KeepUntilTransitionsFinished using
                                    SizeTransform(clip = false) // the islands' shadows stay whole
                        },
                        label = "bar",
                        modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                    ) { at ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            var choosing by remember { mutableStateOf(false) }
                            val top = at.place == null
                            TitleIsland(
                                title = at.title,
                                detail = at.detail,
                                modifier = islandComes(0f),
                                // a screen reader cannot pull, so it has the scan here
                                // at the top, the name leads back to all the books
                                caret = top,
                                open = choosing,
                                words = (if (top) Modifier.clip(RoundedCornerShape(16.dp)).clickable(
                                    onClickLabel = "Books or folders", role = Role.Button,
                                ) { choosing = true } else Modifier).semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Scan folders for books") {
                                            folders.scanAllDirectories(); true
                                        }
                                    )
                                },
                            ) {
                                if (at.place != null) {
                                    BouncyToolbarButton(
                                        Ph.ArrowLeft, "Up one folder", ::up, compact = true,
                                    )
                                } else Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            onClickLabel = "Books or folders", role = Role.Button,
                                        ) { choosing = true },
                                ) {
                                    Icon(Ph.Folder, contentDescription = null)
                                    FoldersSwitch(choosing, Page.FOLDERS, offset = (-2).dp) {
                                        choosing = false
                                    }
                                }
                            }
                            Island(islandComes(1f)) {
                                val grid = library.foldersGrid
                                BouncyToolbarButton(
                                    Ph.SlidersHorizontal, "Sort", { sorting = true }, compact = true,
                                )
                                BouncyToolbarButton(
                                    icon = if (grid) Ph.ListBullets else Ph.SquaresFour,
                                    contentDescription = if (grid) "Show as a list"
                                    else "Show as a grid",
                                    onClick = { library.showFoldersAsGrid(!grid) },
                                    compact = true,
                                )
                                SettingsButton()
                            }
                        }
                    }
                }
            }
        },
    ) { paddingValues ->
        val over = paddingValues.calculateTopPadding()
        Box(Modifier.fillMaxSize()) {
            // the folders here: those picked, or those inside the one opened
            val unordered = if (contents == null) {
                // single files linked by hand are not folders to walk through
                picked?.scanDirectoryList.orEmpty()
                    .filterNot { isLinkedFile(it.uri) }
                    .map { directory ->
                        val within = books.filter { it.book.directoryUri == directory.uri }
                        Tile(
                            key = directory.uri,
                            name = directory.displayName,
                            count = within.size,
                            covers = arrange(within, "", library.folderSort, library.folderReversed)
                                .take(4),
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
                    covers = arrange(
                        placed.filter { (_, at) -> at.take(inside.size) == inside }.map { it.first },
                        "", library.folderSort, library.folderReversed,
                    ).take(4),
                    open = { down = inside.joinToString("/") },
                )
            }
            val tiles = inOrder(unordered, library.folderOrder, { it.name }, { it.count })
            val here = arrange(
                contents?.books.orEmpty(), "", library.folderSort, library.folderReversed,
            )
            val empty = when {
                contents == null && picked != null && tiles.isEmpty() ->
                    "No folders yet."
                contents != null && tiles.isEmpty() && here.isEmpty() ->
                    "No books here. Pull down to look again."
                else -> null
            }
            val bottom = paddingValues.calculateBottomPadding()

            // what was here goes out before what is here comes in, as the library's books do
            val moving = rearranging(
                listOf(
                    root, down, library.foldersGrid, library.folderSort,
                    library.folderReversed, library.folderOrder,
                ),
                Listing(root, down, library.foldersGrid, tiles, here, empty),
            )
            val drawn = moving.items
            val pull = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = picked?.isScanningForBooks == true,
                onRefresh = folders::scanAllDirectories,
                state = pull,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    // below what floats over the folders
                    PullToRefreshDefaults.Indicator(
                        state = pull,
                        isRefreshing = picked?.isScanningForBooks == true,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = over),
                    )
                },
            ) {
                // each folder keeps its own place
                if (drawn.grid) key(drawn.root, drawn.down) {
                    // large text gets fewer, wider covers, as in the library's grid
                    val wider = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
                    val state = rememberLazyGridState()
                    ReportScroll(state, offTop)
                    CompositionLocalProvider(LocalHoldMotion provides library.holdMotion) {
                        LazyVerticalGrid(
                            state = state,
                            columns = GridCells.Adaptive(96.dp * wider),
                            contentPadding = PaddingValues(
                                start = 20.dp, top = over + 12.dp, end = 20.dp, bottom = 16.dp + bottom,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxSize().arriving(moving.shown),
                        ) {
                            drawn.empty?.let {
                                item(span = { GridItemSpan(maxLineSpan) }) { Note(it) }
                            }
                            items(drawn.tiles, key = { it.key }) { FolderTile(it) }
                            items(drawn.books, key = { it.book.uri }) { shelved ->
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
                            if (drawn.root == null) item(key = "add") { AddFolderTile(addFolder) }
                        }
                    }
                } else key(drawn.root, drawn.down) {
                    val state = rememberLazyListState()
                    ReportScroll(state, offTop)
                    CompositionLocalProvider(LocalHoldMotion provides library.holdMotion) {
                    LazyColumn(
                        state = state,
                        // flat rows parted by thin lines, like the reader's list of chapters
                        contentPadding = PaddingValues(top = over + 8.dp, bottom = 8.dp + bottom),
                        modifier = Modifier.fillMaxSize().arriving(moving.shown),
                    ) {
                        drawn.empty?.let { item { Note(it) } }
                        itemsIndexed(drawn.tiles, key = { _, it -> it.key }) { at, tile ->
                            if (at > 0) Line()
                            FolderRow(tile)
                        }
                        itemsIndexed(drawn.books, key = { _, it -> it.book.uri }) { at, it ->
                            if (at > 0 || drawn.tiles.isNotEmpty()) Line()
                            LibraryListItem(
                                shelved = it,
                                onClick = { uri ->
                                    opening.forget() // a row has no cover to take out
                                    onBookClick(uri)
                                },
                                flat = true,
                                onTake = {
                                    if (library.openMotion) opening.take(it) else {
                                        opening.forget()
                                        onBookClick(it.book.uri)
                                    }
                                },
                            )
                        }
                        if (drawn.root == null) item(key = "add") {
                            if (drawn.tiles.isNotEmpty()) Line()
                            AddFolderRow(addFolder)
                        }
                    }
                    }
                }
            }
        }
    }

    ReaderSheet(
        visible = sorting,
        onDismiss = { sorting = false },
        heightFraction = 0.5f,
        header = { SheetTitle("Sort") },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            RowGroup("Books") {
                val sort = library.folderSort
                MenuRow(
                    label = "Sort by",
                    options = LibrarySort.entries,
                    selected = sort,
                    name = { it.label },
                    icon = { it.icon },
                    leading = sort.icon,
                    onSelected = library::sortFolderBooks,
                )
                Box(Modifier.cardInset()) {
                    SlidingTabs(
                        titles = listOf(sort.forward, sort.backward),
                        selected = if (library.folderReversed) 1 else 0,
                        onSelected = { library.reverseFolderBooks(it == 1) },
                    )
                }
            }
            RowGroup("Folders") {
                Box(Modifier.cardInset()) {
                    SlidingTabs(
                        titles = FolderOrder.entries.map { it.label },
                        selected = library.folderOrder.ordinal,
                        onSelected = { library.orderFolders(FolderOrder.entries[it]) },
                    )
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

// what is on show in one place
private class Listing(
    val root: String?,
    val down: String,
    val grid: Boolean,
    val tiles: List<Tile>,
    val books: List<ShelvedBook>,
    val empty: String?, // said when there is nothing
)

// what the top bar says of where we are; [place] is null at the top
private data class Heading(val place: String?, val title: String, val detail: String)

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

// the place for one more folder, after the last
@Composable
private fun AddFolderTile(onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = press,
                indication = null, // drawn on the tile, as on a folder's
                role = Role.Button, onClick = onClick,
            )
            .semantics(mergeDescendants = true) {},
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, FRONT),
        ) {
            Box(Modifier.fillMaxSize().clip(FRONT).indication(press, ripple()))
            Icon(Ph.FolderPlus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Caption("Add folder", "")
    }
}

@Composable
private fun AddFolderRow(onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = press, indication = ripple(),
                role = Role.Button, onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 80.dp, height = 120.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, FRONT),
        ) {
            Icon(Ph.FolderPlus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text("Add folder", style = MaterialTheme.typography.titleMedium)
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
    val press = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = press, indication = ripple(),
                role = Role.Button, onClick = tile.open,
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Box(Modifier.size(width = 80.dp, height = 120.dp)) {
            Preview(
                tile, FRONT,
                Modifier
                    .fillMaxSize()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, FRONT),
            )
        }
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
