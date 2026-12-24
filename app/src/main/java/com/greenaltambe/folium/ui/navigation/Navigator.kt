package com.greenaltambe.folium.ui.navigation

import androidx.compose.runtime.SideEffect
import com.greenaltambe.folium.ui.reader.LocalScreenSettled
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import com.greenaltambe.folium.ui.statistics.StatisticsScreen
import com.greenaltambe.folium.data.preferences.Place
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import com.greenaltambe.folium.FoliumApplication
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.ui.library.LibraryViewModel
import com.greenaltambe.folium.ui.library.LibraryUiState
import com.greenaltambe.folium.ui.library.ReadStatus
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import com.greenaltambe.folium.ui.theme.Glide
import com.greenaltambe.folium.ui.theme.ARRIVE
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import com.greenaltambe.folium.ui.folders.FoldersScreen
import com.greenaltambe.folium.ui.journal.JournalScreen
import com.greenaltambe.folium.ui.discover.DiscoverScreen
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.library.components.BookOpeningState
import com.greenaltambe.folium.ui.library.LibraryScreen
import com.greenaltambe.folium.ui.library.LibrarySettingsScreen
import com.greenaltambe.folium.ui.reader.ReaderScreen

/**
* Navigator for the application navigation. This is the place where the navigation is defined.
* @param navController: [NavHostController]
*/
@Composable
fun Navigator(
    navController: NavHostController,
    wordsAsked: Boolean = false,
    onWordsShown: () -> Unit = {},
) {
    val opening = LocalBookOpening.current
    val glide = tween<IntOffset>(ARRIVE, easing = Glide)
    val glideFade = tween<Float>(ARRIVE, easing = Glide)

    val openBook: (String) -> Unit = { navController.navigate(FoliumAppScreen.Reader(bookId = it)) }
    // a reminder leads to the journal, over whatever was open
    LaunchedEffect(wordsAsked) {
        if (wordsAsked) navController.navigate(FoliumAppScreen.Journal) {
            popUpTo(FoliumAppScreen.Library)
            launchSingleTop = true
        }
    }

    // the bar stands over all the pages, one and the same, so that its buttons can change
    // before your eyes; the pages only leave room for it
    val entry by navController.currentBackStackEntryAsState()
    val page = entry?.let { at -> Page.entries.find { at.destination.hasRoute(it.route::class) } }
    var lastPage by remember { mutableStateOf(Page.LIBRARY) }
    var scrolledAway by remember { mutableStateOf(false) }
    LaunchedEffect(page) {
        if (page != null && page != Page.SETTINGS) lastPage = page
        scrolledAway = false
    }
    // with a screen reader on, the bar stays where it can be found
    val context = LocalContext.current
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
    var covered by remember { mutableStateOf(false) } // by a picture filling the screen
    val away by animateFloatAsState(
        // settings is a page gone into, with its own way back
        targetValue = if (page == null && entry != null || page == Page.SETTINGS ||
            scrolledAway || covered
        ) 1f else 0f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "bar",
    )
    var barHeight by remember { mutableIntStateOf(0) }
    val room = if (barHeight == 0) 96.dp else with(LocalDensity.current) { barHeight.toDp() }
    val gap: @Composable () -> Unit = { Spacer(Modifier.fillMaxWidth().height(room)) }

    // the book to go on with: the one read most recently and not yet put down
    val library: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
    val reading = (library.uiState as? LibraryUiState.Success)?.library
        ?.filter { it.status == ReadStatus.READING && it.lastRead > 0 }
        ?.maxByOrNull { it.lastRead }

    var peeking by remember { mutableStateOf(false) } // at which book that is
    val goOn = {
        reading?.book?.uri?.let {
            peeking = false
            opening.forget() // not taken off the shelf, so nothing goes back to it
            openBook(it)
        }
        Unit
    }

    // which view of the Library was used last; null for the moment it takes to read
    val preferences = (context.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val folderView by remember(preferences) { preferences.libraryFoldersFlow }
        .collectAsState(null as Boolean?)
    val scope = rememberCoroutineScope()
    val toTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    // where the reader has put things
    val moved by remember(preferences) { preferences.placesFlow }.collectAsState(emptyMap())
    val goOnShown by remember(preferences) { preferences.showContinueFlow }.collectAsState(true)
    val places = DEFAULT_PLACES.mapValues { (at, usual) -> moved[at.name] ?: usual }
    val bar = listOf(Page.LIBRARY) + places.filterValues { it == Place.BAR }.keys
    val menu = places.filterValues { it == Place.MENU }.keys
        .let { if (it.isEmpty()) emptyList() else listOf(Page.LIBRARY) + it }
    val here = if (page == Page.LIBRARY && folderView == true) Page.FOLDERS else page

    // one of each page is kept, over the library, and comes back as it was left
    val go: (FoliumAppScreen) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(FoliumAppScreen.Library) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // the folders were gone to from the books, so Back returns to them rather than leaving
    var turned by rememberSaveable { mutableStateOf(false) }
    val show: (Page) -> Unit = { to ->
        scrolledAway = false
        if (to == Page.LIBRARY || to == Page.FOLDERS) turned = to == Page.FOLDERS
        when (to) {
            Page.SETTINGS -> navController.navigate(to.route) { launchSingleTop = true }
            Page.LIBRARY, Page.FOLDERS -> {
                scope.launch { preferences.setLibraryFolders(to == Page.FOLDERS) }
                if (page != Page.LIBRARY) go(to.route)
            }

            else -> go(to.route)
        }
    }

    CompositionLocalProvider(LocalShowPage provides show, LocalMenuPages provides menu) {
    // painted, as the window behind is white and would show through pages fading into each other
    val behind = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(behind).nestedScroll(scrolls)) {
    NavHost(
        navController = navController,
        startDestination = FoliumAppScreen.Library,
        modifier = Modifier.fillMaxSize(),
        // a page comes right across, and the one beneath drifts a little way and dims
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = glide
            ) + fadeIn(tween(240))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = glide,
                targetOffset = { it / 4 }
            ) + fadeOut(glideFade, targetAlpha = 0.5f)
        },
        // Predictive Back has separate defaults, including a scale-down on exit.
        // Match the Settings toolbar's page transition for the system gesture too.
        predictivePopEnterTransition = { edge ->
            if (initialState.destination.hasRoute<FoliumAppScreen.Settings>()) arrive()
            else DefaultNavTransitions.predictivePopEnterTransition.invoke(this, edge)
        },
        predictivePopExitTransition = { edge ->
            if (initialState.destination.hasRoute<FoliumAppScreen.Settings>()) leave()
            else DefaultNavTransitions.predictivePopExitTransition.invoke(this, edge)
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = glide,
                initialOffset = { it / 4 }
            ) + fadeIn(glideFade, initialAlpha = 0.5f)
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = glide
            ) + fadeOut(tween(ARRIVE))
        },
    ) {
        composable<FoliumAppScreen.Library>(
            enterTransition = { if (initialState.isPage()) arrive() else null },
            // a book opening has already filled the screen: the shelf stays put as the reader
            // fades in over it
            exitTransition = {
                when {
                    targetState.destination.hasRoute<FoliumAppScreen.Reader>() ->
                        ExitTransition.KeepUntilTransitionsFinished
                    targetState.isPage() -> leave()
                    else -> null
                }
            },
            // the book going back to the shelf is all the movement there is
            popEnterTransition = {
                if (returning(opening)) EnterTransition.None
                else if (initialState.isPage()) arrive() else null
            },
            popExitTransition = { if (targetState.isPage()) leave() else null },
        ) {
            // one tab with two views, each keeping its own place while the other is shown
            val held = rememberSaveableStateHolder()
            // before the views, so that going up a folder is answered first
            BackHandler(turned && folderView == true) { show(Page.LIBRARY) }
            AnimatedContent(
                targetState = folderView,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "view",
            ) { folders ->
                if (folders != null) held.SaveableStateProvider(folders) {
                    if (folders) FoldersScreen(
                        onBookClick = openBook,
                        navigationBar = gap,
                        onMoved = { scrolledAway = false },
                        toTop = toTop,
                    ) else LibraryScreen(
                        onBookClick = openBook,
                        navigationBar = gap,
                        onCovering = { covered = it },
                        onMoved = { scrolledAway = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        page<FoliumAppScreen.Journal>(opening) {
            JournalScreen(
                books = (library.uiState as? LibraryUiState.Success)?.library,
                onOpen = { route ->
                    opening.forget()
                    navController.navigate(route)
                },
                navigationBar = gap,
                showWords = wordsAsked,
                onWordsShown = onWordsShown,
            )
        }

        page<FoliumAppScreen.Statistics>(opening) {
            StatisticsScreen(
                books = (library.uiState as? LibraryUiState.Success)?.library,
                onOpen = {
                    opening.forget() // not from a shelf, so nothing goes back to it
                    openBook(it)
                },
                navigationBar = gap,
            )
        }

        page<FoliumAppScreen.Discover>(opening) {
            DiscoverScreen(
                navigationBar = gap,
                onRead = {
                    opening.forget() // not from a shelf, so nothing goes back to it
                    openBook(it)
                },
            )
        }

        composable<FoliumAppScreen.Reader>(
            enterTransition = { fadeIn(tween(240)) },
            popExitTransition = {
                // not faded at all, only held: the page comes over it, and it must not be gone
                // before then or the shelf shows through for a moment
                if (opening.from != null) fadeOut(tween(260), targetAlpha = 0.99f) else null
            },
        ) {
            backStackEntry ->
            val readerRoute = backStackEntry.toRoute<FoliumAppScreen.Reader>() // Obtain the current route
            DisposableEffect(Unit) { onDispose { opening.readerLeft() } }
            // and stays so while the screen leaves
            var settled by remember { mutableStateOf(false) }
            if (transition.currentState == transition.targetState) SideEffect { settled = true }
            CompositionLocalProvider(LocalScreenSettled provides settled) {
                ReaderScreen(
                    readerRoute.bookId,
                    spot = readerRoute.takeIf { it.chapter >= 0 },
                    modifier = Modifier.fillMaxSize(),
                    onRelinked = {
                        navController.popBackStack()
                        openBook(it)
                    },
                    onClose = { navController.popBackStack() },
                )
            }
        }

        page<FoliumAppScreen.Settings>(opening) {
            LibrarySettingsScreen(
                navigationBar = gap,
                modifier = Modifier.fillMaxSize(),
                onBack = { navController.popBackStack() },
            )
        }
    }
    if (away < 1f) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { barHeight = it.height }
                .graphicsLayer { translationY = size.height * away }
        ) {
            // folders without a button of their own count as the Library
            val at = (here ?: lastPage).let {
                if (it == Page.FOLDERS && it !in bar) Page.LIBRARY else it
            }
            FoliumNavigationBar(
                pages = bar,
                current = at,
                onSelect = { chosen ->
                    when {
                        // pressed where it already is, the button goes to the top
                        chosen == at && page != null -> toTop.tryEmit(Unit)
                        // back to whichever of its views the Library was left in
                        chosen == Page.LIBRARY && Page.FOLDERS !in bar -> go(chosen.route)
                        else -> show(chosen)
                    }
                },
                reading = reading?.book?.title.takeIf { goOnShown },
                onContinue = goOn,
                onDetails = { peeking = true },
            )
        }
    }
    }
    ContinueSheet(peeking, reading, onContinue = goOn, onDismiss = { peeking = false })
    }
}

private fun NavBackStackEntry.isPage() = Page.entries.any { destination.hasRoute(it.route::class) }

private fun NavBackStackEntry.order() =
    Page.entries.indexOfFirst { destination.hasRoute(it.route::class) }

// between pages, each moves a little the way the bar's choice did, fading
private fun AnimatedContentTransitionScope<NavBackStackEntry>.way() =
    if (targetState.order() > initialState.order()) 1 else -1

private fun AnimatedContentTransitionScope<NavBackStackEntry>.arrive(): EnterTransition {
    val way = way()
    return slideInHorizontally(tween(ARRIVE, easing = Glide)) { way * it / 6 } +
            fadeIn(tween(220, delayMillis = 60))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.leave(): ExitTransition {
    val way = way()
    return slideOutHorizontally(tween(ARRIVE, easing = Glide)) { -way * it / 6 } +
            fadeOut(tween(140))
}

// whether a book is on its way back from the reader to where it was taken from
private fun AnimatedContentTransitionScope<NavBackStackEntry>.returning(opening: BookOpeningState) =
    opening.from != null && initialState.destination.hasRoute<FoliumAppScreen.Reader>()

private inline fun <reified T : Any> NavGraphBuilder.page(
    opening: BookOpeningState,
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) = composable<T>(
    enterTransition = { if (initialState.isPage()) arrive() else null },
    // as the library does: the page stays put as the reader fades in over an opened book
    exitTransition = {
        when {
            targetState.destination.hasRoute<FoliumAppScreen.Reader>() ->
                ExitTransition.KeepUntilTransitionsFinished
            targetState.isPage() -> leave()
            else -> null
        }
    },
    popEnterTransition = {
        if (returning(opening)) EnterTransition.None
        else if (initialState.isPage()) arrive() else null
    },
    popExitTransition = { if (targetState.isPage()) leave() else null },
) { content(it) }
