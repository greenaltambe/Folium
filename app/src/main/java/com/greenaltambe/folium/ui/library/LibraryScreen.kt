package com.greenaltambe.folium.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalFocusManager
import com.greenaltambe.folium.ui.library.components.SearchSuggestions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.ui.library.components.BookSheet
import com.greenaltambe.folium.ui.library.components.LibraryTopBar
import com.greenaltambe.folium.ui.library.components.NoBooks
import com.greenaltambe.folium.ui.library.components.ArrangeSheet
import com.greenaltambe.folium.ui.library.components.SeriesSheet
import com.greenaltambe.folium.ui.library.components.FilterSheet
import com.greenaltambe.folium.ui.library.components.LibraryList
import com.greenaltambe.folium.ui.library.components.LibraryShelf
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.library.components.arriving
import com.greenaltambe.folium.ui.library.components.rearranging

@Composable
fun LibraryScreen(
    onBookClick: (String) -> Unit,
    navigationBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
) {
    val uiState = viewModel.uiState

    val opening = LocalBookOpening.current

    val library = (uiState as? LibraryUiState.Success)?.library.orEmpty()
    val found = remember(library, viewModel.query, viewModel.sort) {
        arrange(library, viewModel.query.orEmpty(), viewModel.sort)
    }
    val chosenBooks = viewModel.only?.let { only -> found.filter { it.status == only } } ?: found
    val sections = layOut(chosenBooks, viewModel.group, viewModel.openSeries)
    // a new choice or order comes in softly; typing a search answers at once
    val moving = rearranging(
        listOf(viewModel.only, viewModel.sort, viewModel.group, viewModel.openSeries), sections,
    )
    val shown = moving.items
    val selected = viewModel.selected
    var editing by remember { mutableStateOf<List<String>?>(null) } // whose series is being set
    var next by remember { mutableStateOf<String?>(null) } // to be edited once the menu is away
    LaunchedEffect(next) {
        val uri = next ?: return@LaunchedEffect
        delay(320)
        editing = listOf(uri)
        next = null
    }
    var sorting by remember { mutableStateOf(false) }
    var filtering by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<String?>(null) } // the book whose menu is open
    var typing by remember { mutableStateOf(false) } // in the search field
    val focusManager = LocalFocusManager.current
    val suggestions = remember(library, viewModel.query) {
        suggest(library, viewModel.query.orEmpty())
    }

    // the last to be composed answers first: picking, then search, then the series
    BackHandler(enabled = viewModel.openSeries != null) { viewModel.openSeries = null }
    BackHandler(enabled = viewModel.query != null) { viewModel.query = null }
    BackHandler(enabled = selected != null) { viewModel.selected = null }

    Scaffold(
        modifier = modifier, bottomBar = navigationBar, topBar = {
            Box {
                // keeps the status bar readable over books scrolling beneath it
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                )
                LibraryTopBar(
                    count = chosenBooks.size,
                    filtered = viewModel.only?.label,
                    onFilter = { filtering = true },
                    query = viewModel.query,
                    onQueryChange = {
                        viewModel.query = it
                        if (it == null) typing = false // the field leaves without saying
                    },
                    onSearchFocus = { typing = it },
                    onSort = { sorting = true },
                    series = viewModel.openSeries,
                    onCloseSeries = { viewModel.openSeries = null },
                    picked = selected?.size,
                    onStopPicking = { viewModel.selected = null },
                    onSetSeries = { editing = selected },
                )
            }
        }) { paddingValues ->
        Box(modifier = modifier) {
            val over = paddingValues.calculateTopPadding()
            val under = paddingValues.calculateBottomPadding()
            when (uiState) {
                is LibraryUiState.Loading -> CircularProgressIndicator()
                is LibraryUiState.Error -> Text(
                    text = "Error, Failed to fetch library"
                )

                is LibraryUiState.Success -> {
                    when (viewModel.asList) {
                        true -> LibraryList(
                            sections = shown,
                            top = over,
                            bottom = under,
                            onBookClick = {
                                if (selected != null) viewModel.toggle(it) else {
                                    opening.forget()
                                    onBookClick(it)
                                }
                            },
                            onBookHeld = { if (selected == null) viewModel.selected = listOf(it) },
                            onBookMore = { chosen = it },
                            onOpenSeries = { viewModel.openSeries = it },
                            selected = selected,
                            numbered = viewModel.openSeries != null,
                            booksShown = moving.shown,
                        )
                        false -> LibraryShelf(
                            sections = shown,
                            top = over,
                            bottom = under,
                            onTake = opening::take,
                            onHeld = { if (selected == null) viewModel.selected = listOf(it) },
                            onMore = { chosen = it },
                            onOpenSeries = { viewModel.openSeries = it },
                            selected = selected,
                            onPick = viewModel::toggle,
                            numbered = viewModel.openSeries != null,
                            booksShown = moving.shown,
                        )
                        null -> Unit // a frame or two, while the choice is read
                    }
                    if (shown.isEmpty() && library.isNotEmpty()) {
                        // whichever is hiding them is the thing to offer to undo
                        val query = viewModel.query.orEmpty().trim()
                        val only = viewModel.only
                        NoBooks(
                            message = when {
                                query.isEmpty() -> "No books here"
                                found.isEmpty() -> "No books match “$query”"
                                else -> "Matches for “$query” are hidden"
                            },
                            action = when {
                                found.isEmpty() -> "Clear search".takeIf { query.isNotEmpty() }
                                chosenBooks.isEmpty() && only != null -> "Show all books"
                                viewModel.openSeries != null -> "Search all books"
                                else -> null
                            },
                            onAction = {
                                when {
                                    found.isEmpty() -> viewModel.query = ""
                                    chosenBooks.isEmpty() && only != null -> viewModel.only = null
                                    else -> viewModel.openSeries = null
                                }
                            },
                            modifier = Modifier.align(Alignment.Center).arriving(moving.shown),
                        )
                    }
                }
            }
            // kept while the island folds away, when there is nothing to suggest any more
            var offered by remember { mutableStateOf(suggestions) }
            if (suggestions.isNotEmpty()) offered = suggestions
            AnimatedVisibility(
                visible = typing && selected == null && suggestions.isNotEmpty(),
                // unfolds from under the field, and folds back into it
                enter = expandVertically(tween(280), expandFrom = Alignment.Top) + fadeIn(tween(280)),
                exit = shrinkVertically(tween(240), shrinkTowards = Alignment.Top) + fadeOut(tween(200)),
                modifier = Modifier
                    .padding(top = over, bottom = under)
                    .imePadding(),
            ) { SearchSuggestions(
                offered,
                viewModel.query.orEmpty(),
                onPick = { picked ->
                    focusManager.clearFocus()
                    when (picked) {
                        is Suggestion.OfBook -> {
                            opening.forget()
                            onBookClick(picked.shelved.book.uri)
                        }
                        is Suggestion.OfSeries -> {
                            viewModel.query = null
                            typing = false
                            viewModel.openSeries = picked.name
                        }
                        is Suggestion.OfAuthor -> viewModel.query = picked.name
                    }
                },
                // inside what unfolds, so that its shadow is not cut off
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            ) }
        }
    }

    FilterSheet(
        visible = filtering,
        books = found,
        selected = viewModel.only,
        onSelect = { viewModel.only = it },
        onDismiss = { filtering = false },
    )
    ArrangeSheet(
        visible = sorting,
        asList = viewModel.asList == true,
        onShowAsList = viewModel::showAsList,
        group = viewModel.group,
        onGroup = viewModel::groupBy,
        sort = viewModel.sort,
        onSort = viewModel::sortBy,
        onDismiss = { sorting = false },
    )
    SeriesSheet(
        books = editing?.mapNotNull { uri -> library.find { it.book.uri == uri } },
        library = library,
        onSave = viewModel::setSeries,
        onDismiss = { editing = null },
    )
    BookSheet(
        book = library.find { it.book.uri == chosen },
        onStatus = viewModel::setStatus,
        onSeries = {
            next = it
            chosen = null
        },
        onPick = {
            viewModel.selected = listOf(it)
            chosen = null
        },
        onDismiss = { chosen = null },
    )
}

/**
 * The below code is for testing, learning only
 */

//@Composable
//fun EpubManualOpenScreen() {
//    val context = LocalContext.current
//    val scope = rememberCoroutineScope()
//
//    var lines by remember { mutableStateOf(listOf("String")) }
//    var message by remember { mutableStateOf("") }
//
//    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
//        if (uri != null) scope.launch {
//            message = try {
//                "Saved ${importBook(context, uri.toString()).name}"
//            } catch (e: CancellationException) {
//                throw e                      // never swallow cancellation
//            } catch (e: IOException) {
//                "Could not import: ${e.message}"
//            } catch (e: SecurityException) {
//                "No permission to read that file"
//            }
//
//            lines = withContext(Dispatchers.IO) {
//                runCatching {
//                    listEntries(context.contentResolver, uri.toString())
//                }.getOrElse {
//                    listOf("Error: ${it.message}")
//                }
//            }
//        }
//    }
//
//    Column() {
//        Text(message)
//        Button(onClick = {
//            picker.launch(
//                arrayOf("application/epub+zip")
//            )
//
//        }) {
//            Text("Choose epub")
//        }
//
//        LazyColumn() {
//            items(lines) {
//                Text(it)
//            }
//        }
//    }
//}
//
//// This function takes input uri as a string, returns the list of all available files in the epub archive
//fun listEntries(contentResolver: ContentResolver, uri: String): List<String> {
//    val file = contentResolver.openInputStream(uri.toUri())
//        ?: error("Cannot open file") // the files provided by android are in form of uri
//    // content resolver allows opening the file as a input stream
//
//    // zip input stream takes input of a input stream
//    return ZipInputStream(file.buffered()).use { it ->
//        generateSequence { // generate sequence calls next entry until it returns null (better than using while loop)
//            it.nextEntry
//        }.map {
//            it.name
//        }.toList() // return as list
//    }
//}
//
//data class DocumentInfo(
//    val name: String?, val size: Long?
//)
//
//// document name, and size
//fun documentInfo(contentResolver: ContentResolver, uri: String): DocumentInfo {
//    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
//
//    contentResolver.query(uri.toUri(), columns, null, null, null)?.use { cursor ->
//        if (cursor.moveToFirst()) {
//            val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
//            val size = cursor.getColumnIndex(OpenableColumns.SIZE)
//
//            return DocumentInfo(
//                if (name >= 0 && !cursor.isNull(name)) cursor.getString(name) else null,
//                if (size >= 0 && !cursor.isNull(size)) cursor.getLong(size) else null
//            )
//        }
//    }
//
//    return DocumentInfo(null, null)
//}
//
//suspend fun importBook(context: Context, uri: String) : File = withContext(Dispatchers.IO) {
//    val folder =
//        File(context.filesDir, "books")// the folder in apps possession for storing imported books
//    if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Failed to create folder")
//
//    val target = File(folder, "${UUID.randomUUID()}}.epub")
//
//    try {
//        val input = context.contentResolver.openInputStream(uri.toUri())
//            ?: throw IOException("Cannot open file")
//        input.use { inputStream ->
//            target.outputStream().use { outputStream ->
//                inputStream.copyTo(outputStream)
//            }
//        }
//    } catch (e: Throwable) {
//        target.delete() // delete if failed
//        throw e
//    }
//    target
//}