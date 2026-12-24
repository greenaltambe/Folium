package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.ui.theme.StatusShade
import com.greenaltambe.folium.ui.theme.steadyStatusBars
import com.greenaltambe.folium.ui.theme.Motion
import com.greenaltambe.folium.ui.library.components.statusChoices
import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import com.greenaltambe.folium.ui.library.components.CollectionSheet
import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.ui.folders.rememberFolderPicker
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import com.greenaltambe.folium.ui.library.components.NO_SERIES
import com.greenaltambe.folium.ui.library.components.BulkActions
import com.greenaltambe.folium.ui.library.components.BulkSheet
import com.greenaltambe.folium.ui.library.components.BookActions
import com.greenaltambe.folium.ui.library.components.StatusPills
import com.greenaltambe.folium.ui.library.components.PILLS_HEIGHT
import com.greenaltambe.folium.ui.theme.slideOutVertically
import com.greenaltambe.folium.ui.theme.slideInVertically
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import com.greenaltambe.folium.ui.theme.expandVertically
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.shrinkVertically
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
import com.greenaltambe.folium.ui.library.components.LibraryGrid
import com.greenaltambe.folium.ui.library.components.rememberShelfStyle
import com.greenaltambe.folium.ui.library.components.LibraryShelf
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.library.components.LocalHoldMotion
import com.greenaltambe.folium.ui.library.components.TakenBook
import androidx.compose.runtime.CompositionLocalProvider
import com.greenaltambe.folium.ui.library.components.arriving
import com.greenaltambe.folium.ui.library.components.rearranging

@Composable
fun LibraryScreen(
    onBookClick: (String) -> Unit,
    navigationBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onCovering: (Boolean) -> Unit = {}, // the cover viewer needs the whole screen
    onMoved: () -> Unit = {}, // to other books, which may be too few to scroll
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
) {
    val uiState = viewModel.uiState

    val opening = LocalBookOpening.current
    val offTop = remember { mutableStateOf(false) } // for the islands' shadows
    LaunchedEffect(viewModel.openSeries, viewModel.openGroup, viewModel.only) { onMoved() }
    // with the animation off, a book simply opens
    val take: (TakenBook) -> Unit = {
        if (viewModel.openMotion && Motion.extras) opening.take(it) else {
            opening.forget()
            onBookClick(it.book.uri)
        }
    }

    val library = (uiState as? LibraryUiState.Success)?.library.orEmpty()
    val found = remember(library, viewModel.query, viewModel.sort, viewModel.reversed) {
        arrange(library, viewModel.query.orEmpty(), viewModel.sort, viewModel.reversed)
    }
    // the pills are how a status is chosen: without them none is, and shelves by status are
    // offered instead. With them, those shelves would say the same thing twice
    val only = viewModel.only.takeIf { viewModel.statusPills }
    val group = viewModel.group.takeUnless { viewModel.statusPills && it == LibraryGroup.STATUS }
        ?: LibraryGroup.NONE
    // on a series' own shelf everything, the pills' counts too, is about that series
    val inSeries = viewModel.openSeries?.let { name ->
        found.filter { it.series?.let(::looseName) == looseName(name) }
    } ?: found
    // and so with one group of the grid, opened to see all of it
    val openGroup = viewModel.openGroup.takeIf {
        viewModel.asGrid == true && viewModel.openSeries == null
    }
    // the grid puts its groups of one together. Which those are does not hang on the pill chosen,
    // so that a group opened holds what its row did
    val groups = if (viewModel.asGrid == true && group != LibraryGroup.SERIES) {
        remember(library, group) { layOut(library, group, null) }
    } else emptyList()
    // a collection of one is still a collection
    val small = groupsToGather(group, groups)
    val opened = openGroup?.let { name -> gather(groups, small).firstOrNull { it.key == name } }
    val here = when {
        openGroup == null -> inSeries
        // those in no series are not a group the shelves know of
        openGroup == NO_SERIES -> inSeries.filter { it.series == null }
        else -> withinCategory(inSeries, opened)
    }
    val openName = openGroup?.let {
        if (it == NO_SERIES) "Not in a series" else opened?.heading ?: "Books"
    }
    // a group whose last book has left has no page to stay on
    val emptied = openGroup != null && uiState is LibraryUiState.Success &&
            (if (openGroup == NO_SERIES) library.none { it.series == null } else opened == null)
    LaunchedEffect(openGroup, emptied) { if (emptied) viewModel.openGroup = null }
    // the books of one choice of the pills, and how they are set out
    fun chosenFor(kind: ReadStatus?) = kind?.let { here.filter { it.status == kind } } ?: here
    fun sectionsFor(books: List<ShelvedBook>) = gather(
        layOut(books, if (openGroup != null) LibraryGroup.NONE else group, viewModel.openSeries),
        small.takeIf { openGroup == null && viewModel.openSeries == null }.orEmpty(),
    )
    val chosenBooks = chosenFor(only)
    val sections = sectionsFor(chosenBooks)
    val selected = viewModel.selected
    var editing by remember { mutableStateOf<List<String>?>(null) } // whose series is being set
    var next by remember { mutableStateOf<List<String>?>(null) } // to be edited once the menu is away
    LaunchedEffect(next) {
        val uris = next ?: return@LaunchedEffect
        delay(320)
        editing = uris
        next = null
    }
    var seriesMenu by remember { mutableStateOf<String?>(null) } // the series whose menu is open
    var collecting by remember { mutableStateOf<List<String>?>(null) } // whose collections are being set
    var collectNext by remember { mutableStateOf<List<String>?>(null) } // once the menu is away
    LaunchedEffect(collectNext) {
        val uris = collectNext ?: return@LaunchedEffect
        delay(320)
        collecting = uris
        collectNext = null
    }
    var sorting by remember { mutableStateOf(false) }
    var acting by remember { mutableStateOf(false) } // on the picked books
    var chosen by remember { mutableStateOf<String?>(null) } // the book whose menu is open
    var typing by remember { mutableStateOf(false) } // in the search field
    val focusManager = LocalFocusManager.current
    val matches = remember(library, viewModel.query) {
        suggest(library, viewModel.query.orEmpty())
    }
    // a book already standing by itself below is not offered a second time
    val alone = sections.flatMap { it.entries }
        .mapNotNull { (it as? ShelfEntry.One)?.shelved?.book?.uri }.toSet()
    val suggestions = matches.filterNot { it is Suggestion.OfBook && it.shelved.book.uri in alone }

    // the last to be composed answers first: picking, then search, then the series
    BackHandler(enabled = openGroup != null) { viewModel.openGroup = null }
    BackHandler(enabled = viewModel.openSeries != null) { viewModel.openSeries = null }
    BackHandler(enabled = viewModel.query != null) { viewModel.query = null }
    BackHandler(enabled = selected != null) { viewModel.selected = null }

    // the pills stay through a search, narrowing what it found, and while
    // picking, to narrow down what "Select all" takes
    val pills = viewModel.statusPills && library.isNotEmpty()
    // out of the way while going down the shelves, back on the way up. Not from under a finger
    // that is exploring the screen, though
    val context = LocalContext.current
    var scrolledAway by remember { mutableStateOf(false) }
    // a shelf just opened, or left, starts with its pills in sight
    LaunchedEffect(viewModel.openSeries, openGroup, viewModel.query == null) { scrolledAway = false }
    val scrolls = remember {
        val spoken = context.getSystemService(AccessibilityManager::class.java)
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset, available: Offset, source: NestedScrollSource,
            ): Offset {
                if (consumed.y < -2f) scrolledAway = !spoken.isTouchExplorationEnabled
                else if (consumed.y > 2f) scrolledAway = false
                return Offset.Zero
            }
        }
    }

    val addFolder = rememberFolderPicker(viewModel::addFolder)
    // offered once no sheet is in the way of seeing it
    val undoHost = remember { SnackbarHostState() }
    val covered = acting || collecting != null || collectNext != null || seriesMenu != null || editing != null || next != null || chosen != null
    LaunchedEffect(viewModel.change, covered) {
        val change = viewModel.change ?: return@LaunchedEffect
        if (covered) return@LaunchedEffect
        val answer = undoHost.showSnackbar(change.message, "Undo", duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) viewModel.undo() else viewModel.keepChange()
    }

    LaunchedEffect(viewModel.unread) {
        val folders = viewModel.unread ?: return@LaunchedEffect
        undoHost.showSnackbar(
            "Could not read $folders. Add it again in Folders.",
            duration = SnackbarDuration.Long,
        )
        viewModel.unread = null
    }

    // the choices lie side by side, to be swiped between
    val choices = if (pills) statusChoices(here, only) else listOf(null)
    val pager = rememberPagerState(choices.indexOf(only).coerceAtLeast(0)) { choices.size }
    val shelfMode = viewModel.asGrid == false
    val shelfStyle = rememberShelfStyle()
    LaunchedEffect(only, choices, shelfMode) {
        val at = choices.indexOf(only)
        if (at >= 0 && at != pager.targetPage) {
            if (shelfMode && !Motion.extras) pager.scrollToPage(at)
            else pager.animateScrollToPage(at)
        }
    }
    val latest by rememberUpdatedState(choices)
    LaunchedEffect(pager) {
        // the first is only where it started
        snapshotFlow { pager.settledPage }.drop(1).collect { at ->
            latest.getOrNull(at).let { if (viewModel.statusPills) viewModel.only = it }
        }
    }
    // a swipe brings the pills back, to show where it has got to
    LaunchedEffect(pager.targetPage) { scrolledAway = false }

    Scaffold(
        modifier = modifier, bottomBar = navigationBar,
        snackbarHost = { SnackbarHost(undoHost) },
        topBar = {
            Box {
                // keeps the status bar readable over books scrolling beneath it
                StatusShade()
                CompositionLocalProvider(LocalScrolled provides offTop) {
                    LibraryTopBar(
                        count = chosenBooks.size,
                        query = viewModel.query,
                        onQueryChange = {
                            viewModel.query = it
                            if (it == null) typing = false // the field leaves without saying
                        },
                        onSearchFocus = { typing = it },
                        onOptions = { sorting = true },
                        series = viewModel.openSeries ?: openName,
                        onCloseSeries = {
                            if (viewModel.openSeries != null) viewModel.openSeries = null
                            else viewModel.openGroup = null
                        },
                        picked = selected?.size,
                        onStopPicking = { viewModel.selected = null },
                        onSetSeries = { editing = selected },
                        // all that are showing, added to those already picked
                        onSelectAll = {
                            viewModel.selected = (selected.orEmpty() +
                                    sections.flatMap { it.entries }.flatMap { entry ->
                                        when (entry) {
                                            is ShelfEntry.One -> listOf(entry.shelved)
                                            is ShelfEntry.Stack -> entry.books
                                        }
                                    }.map { it.book.uri }).distinct().ifEmpty { null }
                        },
                        onPickedOptions = { acting = true },
                        onSearch = { viewModel.query = "" },
                        onSeriesOptions = viewModel.openSeries?.let { name -> { seriesMenu = name } },
                    )
                }
            }
        }) { paddingValues ->
        Box(modifier = modifier.nestedScroll(scrolls)) {
            val bar = paddingValues.calculateTopPadding()
            // the pills' room stays while they are scrolled away, so the books never jump
            val over = bar + if (pills) PILLS_HEIGHT else 0.dp
            val under = paddingValues.calculateBottomPadding()
            when (uiState) {
                is LibraryUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is LibraryUiState.Error -> Text(
                    text = "Could not load your library",
                    modifier = Modifier.align(Alignment.Center),
                )

                is LibraryUiState.Success -> {
                    val pull = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = viewModel.scanning,
                        onRefresh = viewModel::rescan,
                        state = pull,
                        modifier = Modifier.fillMaxSize(),
                        indicator = {
                            // below what floats over the books
                            PullToRefreshDefaults.Indicator(
                                state = pull,
                                isRefreshing = viewModel.scanning,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = over),
                            )
                        },
                    ) {
                        CompositionLocalProvider(LocalHoldMotion provides viewModel.holdMotion) {
                            HorizontalPager(
                                state = pager,
                                key = { choices.getOrNull(it)?.name ?: "all" },
                                modifier = Modifier.fillMaxSize(),
                            ) { at ->
                                val kind = choices.getOrNull(at)
                                val books = chosenFor(kind)
                                // a new order comes in softly; typing a search answers at once.
                                val page = viewModel.openSeries ?: openGroup
                                val moving = rearranging(
                                    listOf(
                                        viewModel.sort, viewModel.reversed, group,
                                        viewModel.openSeries, openGroup,
                                    ),
                                    page = if (shelfMode) group.name to page else null,
                                    // what page it is goes out and comes in with its books
                                    items = Drawn(
                                        group = group,
                                        page = page,
                                        bySeries = group == LibraryGroup.SERIES &&
                                                openGroup == null && viewModel.openSeries == null,
                                        numbered = viewModel.openSeries != null,
                                        sections = sectionsFor(books),
                                    ),
                                )
                                val drawn = moving.items
                                val shown = drawn.sections
                                // each keeps its own place; the bar above goes by the one in view
                                val scrolled = remember { mutableStateOf(false) }
                                LaunchedEffect(pager.currentPage == at, scrolled.value) {
                                    if (pager.currentPage == at) offTop.value = scrolled.value
                                }
                                Box(Modifier.fillMaxSize()) {
                                    CompositionLocalProvider(LocalScrolled provides scrolled) {
                                        key(drawn.group) {
                                            when (viewModel.asGrid) {
                                                true -> LibraryGrid(
                                                    sections = shown,
                                                    bySeries = drawn.bySeries,
                                                    wrapped = viewModel.gridWrap,
                                                    page = drawn.page,
                                                    onOpenGroup = { viewModel.openGroup = it },
                                                    top = over,
                                                    bottom = under,
                                                    onPick = viewModel::toggle,
                                                    onTake = take,
                                                    onBookHeld = { if (selected == null) viewModel.selected = listOf(it) },
                                                    onBookMore = { chosen = it },
                                                    onOpenSeries = { viewModel.openSeries = it },
                                                    onSeriesMore = { seriesMenu = it },
                                                    selected = selected,
                                                    numbered = drawn.numbered,
                                                    booksShown = moving.shown,
                                                )
                                                false -> LibraryShelf(
                                                    style = shelfStyle,
                                                    page = drawn.page,
                                                    countPlates = viewModel.countPlates,
                                                    groupPlates = viewModel.groupPlates,
                                                    sections = shown,
                                                    top = over,
                                                    bottom = under,
                                                    onTake = take,
                                                    onHeld = { if (selected == null) viewModel.selected = listOf(it) },
                                                    onMore = { chosen = it },
                                                    onOpenSeries = { viewModel.openSeries = it },
                                                    onSeriesMore = { seriesMenu = it },
                                                    onPickAll = viewModel::toggleAll,
                                                    selected = selected,
                                                    onPick = viewModel::toggle,
                                                    numbered = drawn.numbered,
                                                    booksShown = if (moving.changingPage) ({ 1f }) else moving.shown,
                                                    caseShown = if (moving.changingPage) moving.shown else ({ 1f }),
                                                )
                                                null -> Unit // a frame or two, while the choice is read
                                            }
                                        }
                                    }
                                    if (shown.isEmpty() && library.isNotEmpty()) {
                                        // whichever is hiding them is the thing to offer to undo
                                        val query = viewModel.query.orEmpty().trim()
                                        val clearSearch = here.isEmpty() && query.isNotEmpty()
                                        NoBooks(
                                            message = when {
                                                clearSearch -> "No matches for “$query” here"
                                                kind != null -> "No books marked “${kind.label}” here"
                                                else -> "No books here"
                                            },
                                            action = when {
                                                clearSearch -> "Clear search"
                                                kind != null -> "Show all statuses"
                                                viewModel.openSeries != null -> "Leave series"
                                                openGroup != null -> "Leave group"
                                                else -> null
                                            },
                                            onAction = {
                                                when {
                                                    clearSearch -> viewModel.query = ""
                                                    kind != null -> viewModel.only = null
                                                    viewModel.openSeries != null -> viewModel.openSeries = null
                                                    else -> viewModel.openGroup = null
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.Center)
                                                .arriving(moving.shown),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (library.isEmpty()) {
                        NoBooks(
                            message = if (viewModel.scanning) "Looking for books…" else "No books yet",
                            action = when {
                                viewModel.scanning -> null
                                viewModel.hasFolders -> "Look for books"
                                else -> "Add a folder"
                            },
                            onAction = {
                                if (viewModel.hasFolders) viewModel.rescan() else addFolder()
                            },
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = pills && !scrolledAway,
                // slides away up under the bar
                enter = slideInVertically(tween(180)) { -it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(150)) { -it } + fadeOut(tween(100)),
                modifier = Modifier.padding(top = bar),
            ) {
                // the one being swiped to is marked as the swipe goes
                StatusPills(here, choices.getOrNull(pager.targetPage), onOnly = { viewModel.only = it })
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
                    // from under the field, over the pills
                    .padding(top = bar, bottom = under)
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
                            viewModel.only = null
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

    ArrangeSheet(
        visible = sorting,
        group = group,
        statusGroup = !viewModel.statusPills,
        onGroup = viewModel::groupBy,
        sort = viewModel.sort,
        onSort = viewModel::sortBy,
        reversed = viewModel.reversed,
        onReverse = viewModel::reverse,
        onDismiss = { sorting = false },
    )
    BulkSheet(
        visible = acting,
        books = selected.orEmpty().mapNotNull { uri -> library.find { it.book.uri == uri } },
        actions = BulkActions(
            setStatus = viewModel::setStatuses,
            editSeries = { books ->
                acting = false
                next = books.map { it.book.uri }
            },
            removeSeries = viewModel::removeSeries,
            resetSeries = viewModel::resetSeries,
            collect = { books ->
                acting = false
                collectNext = books.map { it.book.uri }
            },
            setAuthor = viewModel::setAuthor,
            startOver = { books -> books.forEach(viewModel::startOver) },
            remove = { books ->
                books.forEach(viewModel::remove)
                viewModel.selected = null
            },
        ),
        onDismiss = { acting = false },
    )
    BulkSheet(
        visible = seriesMenu != null,
        series = seriesMenu,
        inside = viewModel.openSeries != null,
        books = seriesMenu?.let { name ->
            library.filter { it.series?.let(::looseName) == looseName(name) }
                .sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
        }.orEmpty(),
        actions = BulkActions(
            setStatus = viewModel::setStatuses,
            editSeries = { books ->
                seriesMenu = null
                next = books.map { it.book.uri }
            },
            removeSeries = { books ->
                viewModel.removeSeries(books)
                viewModel.openSeries = null // there is no series to be in any more
            },
            resetSeries = { books ->
                viewModel.resetSeries(books)
                viewModel.openSeries = null
            },
            collect = { books ->
                seriesMenu = null
                collectNext = books.map { it.book.uri }
            },
            setAuthor = viewModel::setAuthor,
            startOver = { books -> books.forEach(viewModel::startOver) },
            remove = { books ->
                books.forEach(viewModel::remove)
                viewModel.openSeries = null
            },
            open = { viewModel.openSeries = it },
            read = {
                opening.forget()
                onBookClick(it)
            },
            rename = { books, name ->
                viewModel.renameSeries(books, name)
                // its own page goes with it
                if (viewModel.openSeries != null) viewModel.openSeries = name
            },
            pick = { books -> viewModel.selected = books.map { it.book.uri } },
        ),
        onDismiss = { seriesMenu = null },
    )
    CollectionSheet(
        books = collecting?.mapNotNull { uri -> library.find { it.book.uri == uri } },
        collections = viewModel.collections,
        onSet = viewModel::setCollected,
        onCreate = viewModel::createCollection,
        onRename = viewModel::renameCollection,
        onDelete = viewModel::deleteCollection,
        onDismiss = { collecting = null },
    )
    SeriesSheet(
        books = editing?.mapNotNull { uri -> library.find { it.book.uri == uri } },
        library = library,
        onSave = viewModel::setSeries,
        onDismiss = { editing = null },
    )
    BookSheet(
        book = library.find { it.book.uri == chosen },
        actions = BookActions(
            open = {
                opening.forget()
                onBookClick(it)
            },
            setStatus = viewModel::setStatus,
            // the series sheet comes once this one is away
            editSeries = {
                next = listOf(it)
                chosen = null
            },
            removeSeries = { viewModel.removeSeries(listOf(it)) },
            resetSeries = { viewModel.resetSeries(listOf(it)) },
            favourite = { book, inIt -> viewModel.setCollected(listOf(book), FAVOURITES, inIt) },
            collect = {
                collectNext = listOf(it)
                chosen = null
            },
            openSeries = {
                viewModel.query = null
                viewModel.only = null
                viewModel.openSeries = it
                chosen = null
            },
            byAuthor = {
                viewModel.openSeries = null
                viewModel.query = it
                chosen = null
            },
            pick = {
                viewModel.selected = listOf(it)
                chosen = null
            },
            setNames = viewModel::setNames,
            startOver = viewModel::startOver,
            remove = viewModel::remove,
            details = viewModel::detailsOf,
            cover = viewModel::coverOf,
            covering = onCovering,
        ),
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

// what the books' area is drawing, all of one moment
private data class Drawn(
    val group: LibraryGroup,
    val page: String?,
    val bySeries: Boolean,
    val numbered: Boolean,
    val sections: List<Section>,
)
