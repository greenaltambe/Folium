package com.greenaltambe.folium.ui.reader

import com.greenaltambe.folium.ui.navigation.FoliumAppScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.produceState
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.isThere
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.library.components.MissingBookPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import android.util.Log
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.foundation.background
import com.greenaltambe.folium.ui.reader.components.BookTextLoader
import com.greenaltambe.folium.ui.reader.components.rememberPageColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.data.preferences.ReaderThemes
import com.greenaltambe.folium.data.preferences.ThemeMode
import com.greenaltambe.folium.ui.reader.components.ReaderContent

// Entry point of the reader: opens the book and shows loading, error or the reader itself
@Composable
fun ReaderScreen(
    bookId: String,
    spot: FoliumAppScreen.Reader? = null, // a saved place to open at
    modifier: Modifier = Modifier,
    onRelinked: (String) -> Unit = {}, // the book was found somewhere else
    onClose: () -> Unit = {},
    viewModel: ReaderScreenViewModel = viewModel(factory = ReaderScreenViewModel.Factory)
) {
    // the back button goes through the system back handling, so progress is saved first
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val storedPreferences by viewModel.preferences.collectAsStateWithLifecycle()

    // pick the slot from the mode, then fill in that theme's colours
    val useDarkSlot = when (storedPreferences.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val themes by viewModel.themes.collectAsStateWithLifecycle()
    val themeId =
        if (useDarkSlot) storedPreferences.darkThemeId else storedPreferences.lightThemeId
    val theme = themes.firstOrNull { it.id == themeId } ?: ReaderThemes.find(themeId)
    val preferences = storedPreferences.copy(
        backgroundColor = theme.backgroundColor,
        textColor = theme.textColor,
    )
    LaunchedEffect(bookId) {
        viewModel.parseBook(bookId, spot)
    }

    LaunchedEffect(preferences.fontScale, preferences.backgroundColor) {
        Log.d(
            "ReaderPreferences",
            "Font: ${preferences.fontScale}, " + "Background: ${preferences.backgroundColor}"
        )
    }

    // setting out a book's page holds up the screen for a moment, so while the reader is still
    // fading in there is only the loader, and the book is set out once it has arrived
    val settled = LocalScreenSettled.current
    val arrived = viewModel.uiState
        .takeUnless { it is ReaderScreenUiState.Success && !settled }
        ?: ReaderScreenUiState.Loading
    when (val state = arrived) {
        is ReaderScreenUiState.Loading -> {
            val (paper, ink) = rememberPageColors()
            BookTextLoader(ink, paper, modifier.background(paper))
        }

        is ReaderScreenUiState.Error -> {
            val opening = LocalBookOpening.current
            // there is no page to wait for, and no open book to carry back to the shelf
            LaunchedEffect(Unit) {
                opening.pageShown()
                opening.forget()
            }
            val context = LocalContext.current.applicationContext
            // the book, when its file has gone; looked up before anything is said
            val gone by produceState<Result<Book?>?>(null, bookId) {
                value = runCatching {
                    withContext(Dispatchers.IO) {
                        (context as FoliumApplication).container.bookRepository.getBook(bookId)
                            ?.takeUnless { isThere(context, bookId) }
                    }
                }
            }
            val missing = gone?.getOrNull()
            if (missing != null) {
                MissingBookPage(missing, onRelinked, onClose, modifier)
            } else if (gone != null) Surface(modifier.fillMaxSize()) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Failed to open book")
                    Button(onClick = { viewModel.parseBook(bookId, spot) }) { Text("Retry") }
                    TextButton(onClose) { Text("Back to library") }
                }
            }
        }

        is ReaderScreenUiState.Success -> {
            val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
            val highlights by viewModel.highlights.collectAsStateWithLifecycle()
            val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
            val statusBar by viewModel.statusBar.collectAsStateWithLifecycle()
            val taps by viewModel.taps.collectAsStateWithLifecycle()
            val reading by viewModel.reading.collectAsStateWithLifecycle()
            val importedFonts by viewModel.importedFonts.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val highlightColors by viewModel.highlightColors.collectAsStateWithLifecycle()
            ReaderContent(
                bookSession = state.bookSession,
                title = state.title,
                author = state.author,
                coverPath = state.coverPath,
                file = state.file,
                bookmarks = bookmarks,
                highlights = highlights,
                onAddHighlight = { chapter, start, end, text, onAdded ->
                    viewModel.addHighlight(chapter, start, end, text, onAdded)
                },
                highlightColors = highlightColors,
                onHighlightSlotSelected = { highlight, slot ->
                    viewModel.setHighlightSlot(highlight.id, slot)
                },
                onSlotColorChanged = { slot, color -> viewModel.setSlotColor(slot, color) },
                onHighlightNoteChanged = { highlight, note ->
                    viewModel.setHighlightNote(highlight.id, note)
                },
                onHighlightSelected = {
                    viewModel.goToChapter(
                        it.chapterIndex, search = SearchTarget(highlightId = it.id)
                    )
                },
                onDeleteHighlight = { viewModel.deleteHighlight(it.id) },
                onAddBookmark = { location, snippet -> viewModel.addBookmark(location, snippet) },
                onDeleteBookmark = { viewModel.deleteBookmark(it.id) },
                onBookmarkSelected = {
                    viewModel.goToChapter(it.chapterIndex, progress = it.chapterProgress)
                },
                onBackClicked = { backDispatcher?.onBackPressed() },
                chapterIndex = state.currentChapterIndex,
                pendingFragment = state.pendingFragment,
                pendingSearch = state.pendingSearch,
                searchState = viewModel.searchState,
                onSearchQueryChange = { viewModel.search(it) },
                onSearchOptionsChange = { viewModel.search(viewModel.searchState.query, it) },
                onSearchPosition = { viewModel.setSearchPosition(it) },
                searchHistory = searchHistory,
                chapterPositions = viewModel.chapterPositions,
                onContentsOpened = { viewModel.loadChapterPositions() },
                onSearchSubmitted = { viewModel.rememberSearch() },
                onClearSearchHistory = { viewModel.clearSearchHistory() },
                onSearchResultSelected = { result, from -> viewModel.openSearchResult(result, from) },
                onImageLocated = { chapter, ordinal, from ->
                    viewModel.openImage(chapter, ordinal, from)
                },
                initialProgress = state.initialProgress,
                navigationId = state.navigationId,
                preferences = preferences,
                statusBar = statusBar,
                onStatusBarChanged = { viewModel.setStatusBar(it) },
                taps = taps,
                onTapsChanged = { viewModel.setTaps(it) },
                reading = reading,
                onReadingChanged = { viewModel.setReading(it) },
                bookLength = viewModel.bookLength,
                bookWords = viewModel.bookWords,
                onSeek = { to, from -> viewModel.seek(to, from) },
                onChapterSkip = { viewModel.goToChapter(it) },
                onPrevButtonClicked = { viewModel.goToPreviousChapter() },
                onNextButtonClicked = { viewModel.goToChapter(state.currentChapterIndex + 1) },
                useDarkTheme = useDarkSlot,
                themes = themes,
                onThemeModeSelected = { viewModel.setThemeMode(it) },
                onThemeSelected = { dark, id -> viewModel.setSlotTheme(dark, id) },
                onThemeDeleted = { viewModel.deleteTheme(it) },
                onThemeSaved = { draft ->
                    viewModel.saveTheme(
                        draft.id, draft.name, draft.background, draft.text, draft.forDark
                    )
                },
                onLayoutChanged = { viewModel.setLayout(it) },
                onIncreaseFontClicked = { viewModel.increaseFontScale() },
                onDecreaseFontClicked = { viewModel.decreaseFontScale() },
                onFontFamilySelected = { viewModel.setFontFamily(it) },
                importedFonts = importedFonts,
                onImportFonts = { uris ->
                    viewModel.importFonts(uris) { failed ->
                        if (failed > 0) {
                            val message = "Couldn't add $failed of ${uris.size}: use .ttf or .otf fonts"
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onDeleteFont = { viewModel.deleteFont(it) },
                onSaveProgress = { viewModel.saveProgress(it) },
                onInternalLinkClicked = { href, fragment ->
                    viewModel.goToChapter(href, fragment)
                },
                onLinkFollowed = { href, fragment, from ->
                    viewModel.followLink(href, fragment, from)
                },
                canGoBack = viewModel.canGoBack,
                onGoBack = { viewModel.goBack() },
                onDismissGoBack = { viewModel.clearLinkHistory() },
            )
        }
    }
}
