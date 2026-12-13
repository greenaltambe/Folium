package com.greenaltambe.folium.ui.folders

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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

    val addFolder = rememberFolderPicker(folders::addDirectory)

    val contents = remember(books, open, down) {
        if (open == null) null else {
            val treeId = DocumentsContract.getTreeDocumentId(open.uri.toUri())
            contentsOf(
                books.filter { it.book.directoryUri == open.uri }.map {
                    it to subfolders(treeId, DocumentsContract.getDocumentId(it.book.uri.toUri()))
                },
                path,
            )
        }
    }

    Scaffold(
        bottomBar = navigationBar,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = path.lastOrNull() ?: open?.displayName ?: "Folders",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (open != null) Box(Modifier.padding(start = 8.dp, end = 4.dp)) {
                        BouncyToolbarButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Up one folder",
                            onClick = ::up,
                        )
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        BouncyToolbarButton(
                            icon = Icons.Default.Refresh,
                            contentDescription = "Scan folders for books",
                            onClick = folders::scanAllDirectories,
                        )
                        BouncyToolbarButton(
                            icon = Icons.Default.CreateNewFolder,
                            contentDescription = "Add a folder",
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
            if (picked?.isScanningForBooks == true) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(
                // flat rows parted by thin lines, like the reader's list of chapters
                contentPadding = PaddingValues(
                    top = 8.dp, bottom = 8.dp + paddingValues.calculateBottomPadding(),
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                picked?.lastScanResult?.let { result ->
                    item {
                        Note(
                            "Last scan found ${result.found} books" +
                                    if (result.failed > 0) ", ${result.failed} couldn't be read" else ""
                        )
                    }
                }
                if (contents == null) {
                    val roots = picked?.scanDirectoryList.orEmpty()
                    if (picked != null && roots.isEmpty()) {
                        item { Note("No folders yet. Add one with the button at the top.") }
                    }
                    itemsIndexed(roots, key = { _, it -> it.uri }) { at, directory ->
                        if (at > 0) Line()
                        FolderRow(
                            name = directory.displayName,
                            books = books.count { it.book.directoryUri == directory.uri },
                            onClick = {
                                root = directory.uri
                                down = ""
                            },
                        ) {
                            IconButton({ removing = directory }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Remove ${directory.displayName}",
                                )
                            }
                        }
                    }
                } else {
                    if (contents.folders.isEmpty() && contents.books.isEmpty()) {
                        item { Note("No books here. Scan to look again.") }
                    }
                    itemsIndexed(
                        contents.folders, key = { _, it -> "folder:${it.name}" },
                    ) { at, folder ->
                        if (at > 0) Line()
                        FolderRow(folder.name, folder.books, onClick = {
                            down = (path + folder.name).joinToString("/")
                        })
                    }
                    itemsIndexed(contents.books, key = { _, it -> it.book.uri }) { at, it ->
                        if (at > 0 || contents.folders.isNotEmpty()) Line()
                        LibraryListItem(shelved = it, onClick = onBookClick, flat = true)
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
private fun rememberFolderPicker(onPicked: (uri: String, name: String) -> Unit): () -> Unit {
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

// the folder's mark in a soft tile, as wide as a cover, so names line up with the books'
@Composable
private fun FolderRow(
    name: String,
    books: Int,
    onClick: () -> Unit,
    action: @Composable () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp),
                ),
        ) {
            Icon(
                Icons.Default.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (books == 1) "1 book" else "$books books",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        action()
    }
}
