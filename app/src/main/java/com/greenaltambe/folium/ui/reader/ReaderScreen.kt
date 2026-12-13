package com.greenaltambe.folium.ui.reader

import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import android.util.Log
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
    modifier: Modifier = Modifier,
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
        viewModel.parseBook(bookId)
    }

    LaunchedEffect(preferences.fontScale, preferences.backgroundColor) {
        Log.d(
            "ReaderPreferences",
            "Font: ${preferences.fontScale}, " + "Background: ${preferences.backgroundColor}"
        )
    }

    when (val state = viewModel.uiState) {
        is ReaderScreenUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is ReaderScreenUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Failed to open book")
                    Button(
                        onClick = {
                            viewModel.parseBook(bookId)
                        }) {
                        Text("Retry")
                    }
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
                    // if the other slot is showing, switch to this theme's mode so it can be seen
                    val showMode = when {
                        draft.forDark == useDarkSlot -> null
                        draft.forDark -> ThemeMode.DARK
                        else -> ThemeMode.LIGHT
                    }
                    viewModel.saveTheme(
                        draft.id, draft.name, draft.background, draft.text, draft.forDark, showMode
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
