package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.reader.LocalScreenSettled
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import com.greenaltambe.folium.ui.theme.appDark
import com.greenaltambe.folium.data.dictionary.contextOf
import com.greenaltambe.folium.data.dictionary.keptAs
import com.greenaltambe.folium.ui.reader.buildWordContextScript
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.ReadingClock
import androidx.lifecycle.compose.LifecycleStartEffect
import android.os.SystemClock
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import androidx.compose.animation.AnimatedContent
import com.greenaltambe.folium.ui.theme.fadeThrough
import com.greenaltambe.folium.ui.theme.barExit
import com.greenaltambe.folium.ui.theme.barEnter
import com.greenaltambe.folium.data.db.Book
import androidx.compose.runtime.saveable.rememberSaveable
import com.greenaltambe.folium.data.parser.BookImage
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.greenaltambe.folium.data.preferences.RulerTap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sqrt
import android.widget.Toast
import android.provider.Settings
import com.greenaltambe.folium.data.preferences.ReadingPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.greenaltambe.folium.data.dictionary.cleanWord
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.MainActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import com.greenaltambe.folium.ui.theme.scaleOut
import com.greenaltambe.folium.ui.theme.scaleIn
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import com.greenaltambe.folium.data.preferences.TapPreferences
import com.greenaltambe.folium.data.preferences.TapAction
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.asPaddingValues
import com.greenaltambe.folium.data.preferences.StatusItem
import com.greenaltambe.folium.data.preferences.StatusAction
import com.greenaltambe.folium.data.preferences.StatusBarPreferences
import com.greenaltambe.folium.data.preferences.ReaderFont
import java.io.File
import com.greenaltambe.folium.data.parser.SearchOptions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalClipboardManager
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.parser.SearchResult
import com.greenaltambe.folium.ui.reader.SearchTarget
import androidx.compose.ui.unit.coerceAtLeast
import com.greenaltambe.folium.ui.theme.animateDpAsState
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import com.greenaltambe.folium.ui.reader.buildReadProgressScript
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.OnBackPressedCallback
import kotlin.math.abs
import org.json.JSONObject
import com.greenaltambe.folium.ui.reader.buildBookmarkScript
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.preferences.ReaderThemes
import com.greenaltambe.folium.data.preferences.ReaderTheme
import com.greenaltambe.folium.ui.theme.FoliumTheme
import com.greenaltambe.folium.data.preferences.ThemeMode
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.app.Activity
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.slideInVertically
import com.greenaltambe.folium.ui.theme.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import com.greenaltambe.folium.ui.reader.BookPathHandler
import com.greenaltambe.folium.ui.reader.ReaderLocation

// The reader page: the chapter WebView with the bottom bar floating over it
@Composable
fun ReaderContent(
    bookSession: BookSession,
    title: String,
    author: String,
    coverPath: String?,
    file: Book?,
    onBackClicked: () -> Unit,
    bookmarks: List<Bookmark>,
    onAddBookmark: (ReaderLocation, String) -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
    highlights: List<Highlight>,
    onAddHighlight: (chapterIndex: Int, start: Int, end: Int, text: String, onAdded: (Long) -> Unit) -> Unit,
    highlightColors: List<Int>,
    onHighlightSlotSelected: (Highlight, slot: Int) -> Unit,
    onSlotColorChanged: (slot: Int, color: Int) -> Unit,
    onHighlightNoteChanged: (Highlight, String?) -> Unit,
    onHighlightSelected: (Highlight) -> Unit,
    onDeleteHighlight: (Highlight) -> Unit,
    onBookmarkSelected: (Bookmark) -> Unit,
    chapterIndex: Int,
    pendingFragment: String?,
    pendingSearch: SearchTarget?,
    searchState: SearchUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchOptionsChange: (SearchOptions) -> Unit,
    onSearchPosition: (ReaderLocation) -> Unit,
    searchHistory: List<String>,
    chapterPositions: Map<Pair<String, String?>, Float>,
    onContentsOpened: () -> Unit,
    onSearchSubmitted: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onSearchResultSelected: (SearchResult, from: ReaderLocation) -> Unit,
    onImageLocated: (chapterIndex: Int, ordinal: Int, from: ReaderLocation) -> Unit,
    initialProgress: Double,
    navigationId: Int,
    preferences: ReaderPreferences,
    statusBar: StatusBarPreferences,
    onStatusBarChanged: (StatusBarPreferences) -> Unit,
    taps: TapPreferences,
    onTapsChanged: (TapPreferences) -> Unit,
    reading: ReadingPreferences,
    onReadingChanged: (ReadingPreferences) -> Unit,
    bookLength: Int,
    bookWords: Int,
    onSeek: (to: ReaderLocation, from: ReaderLocation) -> Unit,
    onChapterSkip: (index: Int) -> Unit,
    onPrevButtonClicked: () -> Unit,
    onNextButtonClicked: () -> Unit,
    onInternalLinkClicked: (String, String?) -> Unit,
    onSaveProgress: (ReaderLocation) -> Unit,
    onLinkFollowed: (href: String, fragment: String?, from: ReaderLocation) -> Unit,
    canGoBack: Boolean,
    onGoBack: () -> Unit,
    onDismissGoBack: () -> Unit,
    useDarkTheme: Boolean,
    themes: List<ReaderTheme>,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onThemeSelected: (darkSlot: Boolean, id: String) -> Unit,
    onThemeSaved: (ThemeDraft) -> Unit,
    onThemeDeleted: (String) -> Unit,
    onLayoutChanged: (ReaderPreferences) -> Unit,
    onIncreaseFontClicked: () -> Unit,
    onDecreaseFontClicked: () -> Unit,
    onFontFamilySelected: (String?) -> Unit,
    importedFonts: List<ReaderFont>,
    onImportFonts: (List<Uri>) -> Unit,
    onDeleteFont: (ReaderFont) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spine = bookSession.book.spine // the spine is read order, it is not actual table of content
    val chapter =
        spine.getOrNull(chapterIndex) // get the current chapter from spine which is list of spine file
    val hasPrevChapter = chapterIndex > 0 && spine.isNotEmpty()
    val hasNextChapter = chapterIndex in 0 until spine.lastIndex
    var showChrome by remember { mutableStateOf(false) } // chrome = bottom bar + system bars
    var showToc by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) } // settings that are not about the text
    var sentText by remember { mutableStateOf("") }
    var showSend by remember { mutableStateOf(false) } // the text is kept while it closes
    var showInfo by remember { mutableStateOf(false) } // about the book
    var pageShown by remember(bookSession) { mutableStateOf(false) } // the first page is up
    val bookOpening = LocalBookOpening.current // a cover may be waiting to open onto it
    fun send(text: String) {
        sentText = text
        showSend = true
    }
    val dictionaries = (context.applicationContext as FoliumApplication).container.dictionaryRepository
    val defineOnLongPress by dictionaries.defineOnLongPress.collectAsStateWithLifecycle()
    var definedWord by remember { mutableStateOf("") }
    var showDictionary by remember { mutableStateOf(false) } // the word is kept while it closes
    var editingTaps by remember { mutableStateOf(false) } // the tap areas, over the page
    var showSaved by remember { mutableStateOf(false) } // bookmarks and highlights
    var savedTab by remember { mutableIntStateOf(0) } // kept for the next opening
    var showSearch by remember { mutableStateOf(false) }
    var openHighlightId by remember { mutableStateOf<Long?>(null) }
    var showHighlight by remember { mutableStateOf(false) } // the id is kept while it closes
    // looked up each time so edits show at once; the last one stays while the card closes
    var lastHighlight by remember { mutableStateOf<Highlight?>(null) }
    highlights.firstOrNull { it.id == openHighlightId }?.let { lastHighlight = it }

    var highlightLower by remember { mutableStateOf(false) } // where on screen it is

    fun openHighlight(id: Long, lower: Boolean) {
        highlightLower = lower
        openHighlightId = id
        showHighlight = true
        showToc = false
        showSaved = false
        showSearch = false
        showSettings = false
        showMore = false
    }
    val clipboard = LocalClipboardManager.current
    var footnote by remember { mutableStateOf<Footnote?>(null) }
    var showFootnote by remember { mutableStateOf(false) } // the text is kept while it closes
    var imageUrl by remember { mutableStateOf<String?>(null) }
    // the contents sheet: its tab, the pictures found, and the one being looked at from there
    var tocTab by rememberSaveable { mutableIntStateOf(0) }
    val imageScan = remember(bookSession) { ImageScan(bookSession) }
    val imageGrid = rememberLazyGridState()
    var listedImage by remember { mutableStateOf<BookImage?>(null) }
    var viewingCover by remember { mutableStateOf(false) } // picked from the book information
    var showImage by remember { mutableStateOf(false) } // the url is kept while it closes
    var draft by remember { mutableStateOf<ThemeDraft?>(null) } // the theme being edited, if any
    // back from the editor, appearance shows the mode whose theme was being made
    var editedSlot by remember { mutableStateOf<Boolean?>(null) }

    // while editing, the page and the bars show the draft instead of the saved theme
    val shownPreferences = draft?.let {
        preferences.copy(backgroundColor = it.background, textColor = it.text)
    } ?: preferences
    val shownDark = draft?.forDark ?: useDarkTheme
    val view = LocalView.current
    val window = (view.context as? Activity)?.window

    // the toc entry for this chapter, shown under the book title
    val chapterTitle = remember(bookSession, chapterIndex) {
        val toc = bookSession.book.toc
        toc.getOrNull(findActiveEntry(bookSession.book, toc, chapterIndex))?.title
    }

    var aid by remember { mutableStateOf<Aid?>(null) } // reading aloud, or scrolling by itself
    var resting by remember { mutableStateOf(false) } // the break screen is up
    var takingBreak by remember { mutableStateOf(false) } // one asked for, not reminded of
    fun toggleAid(wanted: Aid) {
        if (wanted == Aid.SCROLL && preferences.paged) {
            Toast.makeText(context, "Auto scroll works in Scroll mode", Toast.LENGTH_SHORT).show()
            return
        }
        aid = if (aid == wanted) null else wanted
        showChrome = false
        showMore = false
    }
    LaunchedEffect(preferences.paged) { if (preferences.paged && aid == Aid.SCROLL) aid = null }

    // the screen stays on while a book is open, if wanted, and while it reads or scrolls itself
    val awake = reading.keepAwake || aid != null
    DisposableEffect(view, awake) {
        view.keepScreenOn = awake
        onDispose { view.keepScreenOn = false }
    }

    // the brightness set by swiping holds only while the book is open
    var swiped by remember { mutableStateOf<Float?>(null) } // as the finger has it
    val brightness = swiped ?: reading.brightness
    DisposableEffect(window, brightness) {
        fun set(value: Float) {
            window?.attributes = window?.attributes?.apply { screenBrightness = value }
        }
        set(brightness)
        onDispose { set(ReadingPreferences.PHONE_BRIGHTNESS) }
    }
    // where the finger has it: kept apart, so it can come back up from "the phone's own"
    var dial by remember { mutableStateOf<Float?>(null) }
    // evened out, so the low end is not all in the last bit of the swipe. Under half of the
    // screen's height goes from end to end, and the very bottom leaves it to the phone
    fun swipeBrightness(by: Float) {
        val from = dial ?: sqrt(
            ((swiped ?: reading.brightness).takeIf { it >= 0 }
                ?: (Settings.System.getInt(
                    context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128,
                ) / 255f)).coerceIn(0f, 1f)
        )
        val level = (from + by * 2.5f).coerceIn(0f, 1f)
        dial = level
        swiped = if (level < 0.1f) ReadingPreferences.PHONE_BRIGHTNESS else level * level
    }

    // show or hide the system bars together with the bottom bar
    LaunchedEffect(showChrome, window) {

        if (window != null) {

            val controller = WindowInsetsControllerCompat(
                window, view
            )

            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

            if (showChrome) {
                controller.show(
                    WindowInsetsCompat.Type.systemBars()
                )
            } else {
                controller.hide(
                    WindowInsetsCompat.Type.systemBars()
                )
            }
        }
    }

    // leaving the reader always brings the system bars back
    // status and navigation bar icons must contrast with our bars, which follow the reader mode
    val systemDark = appDark()
    LaunchedEffect(shownDark, window) {
        window?.let {
            WindowInsetsControllerCompat(it, view).apply {
                isAppearanceLightStatusBars = !shownDark
                isAppearanceLightNavigationBars = !shownDark
            }
        }
    }

    DisposableEffect(window, view) {
        onDispose {
            window?.let {
                val controller = WindowInsetsControllerCompat(
                    it, view
                )

                controller.show(
                    WindowInsetsCompat.Type.systemBars()
                )
                // back to what the rest of the app uses
                controller.isAppearanceLightStatusBars = !systemDark
                controller.isAppearanceLightNavigationBars = !systemDark
            }
        }
    }

    // We need to tell webview what and where and how to load
    // Added loader specify this
    // For the books, we made custom path handler
    // /book/ is the path handler for the book, appassets.androidplatform.net after this on /book is used for referencing books
    val assessLoader = remember(bookSession) {
        WebViewAssetLoader.Builder().addPathHandler("/book/", BookPathHandler(bookSession))
            .addPathHandler(
                "/assets/", WebViewAssetLoader.AssetsPathHandler(context)
            )
            .addPathHandler(
                "/userfonts/",
                WebViewAssetLoader.InternalStoragePathHandler(
                    context, File(context.filesDir, "fonts").apply { mkdirs() }
                )
            ).build()
    }

    // Paint the reader's background behind the WebView (no flash while a chapter loads, and it fills any area the page does not cover). null = publisher default: draw nothing.
    val backgroundModifier =
        shownPreferences.backgroundColor?.let { Modifier.background(Color(it)) } ?: Modifier

    // bars and popups follow the reader's mode, not the phone's (they stay monochrome)
    FoliumTheme(darkTheme = shownDark) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(backgroundModifier)
        ) {
            if (chapter == null) {
                Text("No Readable chapters found")
            } else {
                val chapterUrl = remember(chapter.href) {
                    buildBookUrl(chapter.href)
                }

                val pageState = remember(bookSession) { WebViewBridgeState() }

                // the bookmarks within half a screen of where the page is now
                var position by remember(chapterIndex) { mutableStateOf<PagePosition?>(null) }
                val record = remember(context) {
                    (context.applicationContext as FoliumApplication).container.readingRecord
                }
                // a word looked up, with where it was met: it goes in the journal only once a
                // dictionary has found it
                var sought by remember { mutableStateOf<SavedWord?>(null) }
                var soughtPlace by remember { mutableIntStateOf(Int.MAX_VALUE) } // of its meaning
                fun keepWord(word: String, sentence: String) {
                    soughtPlace = Int.MAX_VALUE
                    val now = System.currentTimeMillis()
                    sought = SavedWord(
                        keptAs(word), bookSession.contentHash, chapterIndex,
                        position?.progress?.toDouble() ?: 0.0, contextOf(word, sentence),
                        createdAt = now, lookedAt = now,
                    )
                }
                val bookmarksHere = position?.let { here ->
                    bookmarks.filter {
                        it.chapterIndex == chapterIndex &&
                                abs(it.chapterProgress - here.progress) <= here.halfScreen
                    }
                }.orEmpty()

                // check again each time the bars appear, in case the text moved without scrolling
                LaunchedEffect(showChrome) {
                    val webView = pageState.webView
                    if (showChrome && webView != null) {
                        reportPosition(webView, pageState) { position = it }
                    }
                }

                // removes the bookmark on this screen, or saves this place if there is none
                fun toggleBookmark() {
                    if (bookmarksHere.isNotEmpty()) {
                        bookmarksHere.forEach(onDeleteBookmark)
                        return
                    }
                    val webView = pageState.webView?.takeIf { pageState.isPageLoaded } ?: return
                    val index = chapterIndex
                    webView.evaluateJavascript(buildBookmarkScript()) { result ->
                        val page = runCatching { JSONObject(result) }.getOrNull()
                            ?: return@evaluateJavascript
                        onAddBookmark(
                            ReaderLocation(index, page.optDouble("progress", 0.0)),
                            page.optString("snippet"),
                        )
                    }
                }

                // links in the text remember the place they were followed from
                fun followLink(href: String, fragment: String?) {
                    val index = chapterIndex
                    val webView = pageState.webView?.takeIf { pageState.isPageLoaded }
                    if (webView == null) {
                        onInternalLinkClicked(href, fragment)
                        return
                    }
                    webView.evaluateJavascript(buildReadProgressScript()) { result ->
                        val progress = result?.toDoubleOrNull() ?: 0.0
                        onLinkFollowed(href, fragment, ReaderLocation(index, progress))
                    }
                }

                fun openSearchResult(result: SearchResult) {
                    val index = chapterIndex
                    showSearch = false
                    showChrome = false
                    pageState.webView?.evaluateJavascript(buildReadProgressScript()) { value ->
                        val progress = value?.toDoubleOrNull() ?: 0.0
                        onSearchResultSelected(result, ReaderLocation(index, progress))
                    }
                }

                // tells search where the reader is, for "read" and "unread"
                LaunchedEffect(showSearch) {
                    val webView = pageState.webView?.takeIf { pageState.isPageLoaded }
                    if (showSearch && webView != null) {
                        val index = chapterIndex
                        webView.evaluateJavascript(buildReadProgressScript()) { value ->
                            onSearchPosition(ReaderLocation(index, value?.toDoubleOrNull() ?: 0.0))
                        }
                    }
                }

                // how far into the book: where this chapter starts, plus the way through it
                val needsBookProgress = showChrome || statusBar.enabled && (statusBar.progressLine ||
                        statusBar.slots.any {
                            it.item == StatusItem.BOOK_PERCENT || it.item == StatusItem.BOOK_PAGE ||
                                    it.item == StatusItem.TIME_LEFT_BOOK ||
                                    it.item == StatusItem.TIME_LEFT_CHAPTER
                        })
                LaunchedEffect(needsBookProgress, bookSession) {
                    if (needsBookProgress) onContentsOpened()
                }
                val bookFraction = position?.let { here ->
                    val start = chapterPositions[chapter.href to null] ?: return@let null
                    val end = spine.getOrNull(chapterIndex + 1)
                        ?.let { chapterPositions[it.href to null] } ?: 1f
                    start + (end - start) * here.progress.toFloat()
                }
                var pageCounts by remember(bookSession) { mutableStateOf<PageCounts?>(null) }
                val countPages = statusBar.enabled && preferences.paged &&
                        statusBar.slots.any { it.item == StatusItem.BOOK_PAGE }
                val bookPage = position?.takeIf { countPages }?.let { here ->
                    val counts = pageCounts?.takeIf { it.pages.size == spine.size } ?: return@let "…"
                    // this chapter as it is on screen, the others as counted or guessed
                    val before = counts.pages.take(chapterIndex).sum()
                    val total = counts.pages.sum() - counts.pages[chapterIndex] + here.screens
                    (if (counts.exact) "" else "≈ ") + "${before + here.screen} / $total"
                }.orEmpty()
                // how long is left, at the pace this reader has been going
                val pace = remember { ReadingPace(context) }
                LaunchedEffect(bookFraction, bookLength) {
                    if (bookFraction != null && bookLength > 0) pace.at(bookFraction * bookLength)
                }
                // the reading is timed by the movement through the book, while it is on screen
                val clock = remember(bookSession) {
                    ReadingClock(bookSession.contentHash, record::read)
                }
                fun tick() = clock.moved(
                    SystemClock.elapsedRealtime(), System.currentTimeMillis(),
                    // the last screen of the book is all of it, as for the saved place
                    if (chapterIndex == spine.lastIndex &&
                        position?.let { it.screen >= it.screens } == true
                    ) 1.0 else bookFraction?.toDouble(),
                    bookWords,
                )
                LaunchedEffect(clock, position, bookFraction, bookWords) { if (position != null) tick() }
                LifecycleStartEffect(clock) {
                    tick()
                    onStopOrDispose { clock.stop(SystemClock.elapsedRealtime()) }
                }
                val chapterEnd = spine.getOrNull(chapterIndex + 1)
                    ?.let { chapterPositions[it.href to null] } ?: 1f
                fun timeTo(end: Float) = bookFraction?.takeIf { bookLength > 0 }
                    ?.let { pace.timeFor((end - it).coerceAtLeast(0f) * bookLength) }.orEmpty()
                val statusInfo = StatusInfo(
                    title = title,
                    chapter = chapterTitle,
                    bookFraction = bookFraction,
                    chapterFraction = position?.progress?.toFloat(),
                    screen = position?.screen,
                    screens = position?.screens,
                    bookPage = bookPage,
                    chapterTimeLeft = timeTo(chapterEnd),
                    bookTimeLeft = timeTo(1f),
                    bookFont = preferences.fontFamily,
                    bookBold = (preferences.fontWeight ?: 400) >= 600,
                    bookItalic = preferences.italic,
                    bookUnderline = preferences.underline,
                    bookShadow = preferences.textShadow,
                )
                val pageColor = shownPreferences.backgroundColor?.let { Color(it) } ?: Color.White
                val textColor = shownPreferences.textColor?.let { Color(it) } ?: Color.Black
                val statusHeight = if (statusBar.enabled) statusBarHeight(statusBar) else 0.dp
                // the bar's distance from the screen edge: past the system bar, then moved up or
                // down as chosen. The page gives up as much room as the bar takes beyond it.
                val barInsets = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
                val edge = if (statusBar.atTop) barInsets.calculateTopPadding()
                else barInsets.calculateBottomPadding()
                val moved = if (statusBar.atTop) -statusBar.raise.dp else statusBar.raise.dp
                val statusGap = (edge + moved).coerceAtLeast(0.dp)
                val statusRoom = if (statusBar.enabled) {
                    (statusGap + statusHeight - edge).coerceAtLeast(0.dp)
                } else 0.dp

                val pageModifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                    // fixed top and bottom margins: the text scrolls inside them
                    .padding(
                        top = preferences.marginTop.dp +
                                if (statusBar.atTop) statusRoom else 0.dp,
                        bottom = preferences.marginBottom.dp +
                                if (statusBar.atTop) 0.dp else statusRoom,
                    )

                // page numbers for the whole book, only worked out when the bar shows them
                if (countPages && LocalScreenSettled.current) {
                    val chapterUrls = remember(bookSession) { spine.map { buildBookUrl(it.href) } }
                    key(bookSession) {
                        ReaderPageCounter(
                            assetLoader = assessLoader,
                            bookKey = bookSession.contentHash,
                            chapterUrls = chapterUrls,
                            languageTag = bookSession.languageTag.orEmpty(),
                            preferences = preferences,
                            chapterStarts = spine.map { chapterPositions[it.href to null] }
                                .takeIf { starts -> null !in starts }?.filterNotNull(),
                            onCounted = { pageCounts = it },
                            modifier = pageModifier,
                        )
                    }
                }

                // what a tap on the screen, or a volume key, can ask for
                fun runAction(action: TapAction) {
                    // nothing opens over the theme editor
                    if (draft != null) return
                    when (action) {
                        TapAction.PREVIOUS_PAGE -> pageState.turn?.invoke(-1)
                        TapAction.NEXT_PAGE -> pageState.turn?.invoke(1)
                        TapAction.MENU -> showChrome = !showChrome
                        TapAction.CONTENTS -> showToc = true
                        TapAction.SAVED -> showSaved = true
                        TapAction.BOOKMARK -> toggleBookmark()
                        TapAction.SEARCH -> showSearch = true
                        TapAction.APPEARANCE -> showSettings = true
                        TapAction.SETTINGS -> showMore = true
                        TapAction.DAY_NIGHT -> onThemeModeSelected(
                            if (useDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                        )
                        TapAction.LIBRARY -> onBackClicked()
                        TapAction.PREVIOUS_CHAPTER -> if (hasPrevChapter) onPrevButtonClicked()
                        TapAction.NEXT_CHAPTER -> if (hasNextChapter) onNextButtonClicked()
                        TapAction.AUTO_SCROLL -> toggleAid(Aid.SCROLL)
                        TapAction.READ_ALOUD -> toggleAid(Aid.SPEAK)
                        TapAction.READING_RULER ->
                            onReadingChanged(reading.copy(ruler = !reading.ruler))

                        TapAction.STATUS_BAR ->
                            onStatusBarChanged(statusBar.copy(enabled = !statusBar.enabled))

                        TapAction.PAGES_MODE ->
                            onLayoutChanged(preferences.copy(paged = !preferences.paged))

                        TapAction.TEXT_BIGGER -> onIncreaseFontClicked()
                        TapAction.TEXT_SMALLER -> onDecreaseFontClicked()
                        TapAction.KEEP_AWAKE -> {
                            onReadingChanged(reading.copy(keepAwake = !reading.keepAwake))
                            // nothing on the page shows this one, so it is said
                            val now = if (reading.keepAwake) "Screen can sleep" else "Screen stays on"
                            Toast.makeText(context, now, Toast.LENGTH_SHORT).show()
                        }

                        TapAction.TAKE_BREAK -> takingBreak = true
                        TapAction.NONE -> Unit
                    }
                }

                // volume keys belong to the book only while the page itself is in front
                val latestKey by rememberUpdatedState { up: Boolean, pressed: Boolean ->
                    val action = if (up) taps.volumeUp else taps.volumeDown
                    val covered = showToc || showSaved || showSearch || showSettings || showMore ||
                            showFootnote || showHighlight || showImage || editingTaps || showDictionary || showSend || showInfo ||
                            resting || takingBreak || draft != null
                    // while the voice is reading, the keys are for how loud it is
                    if (action == TapAction.NONE || covered || aid == Aid.SPEAK) false
                    else {
                        if (pressed) runAction(action)
                        true // the release too, or the phone beeps
                    }
                }
                val activity = context as? MainActivity
                DisposableEffect(activity) {
                    activity?.onVolumeKey = { up, pressed -> latestKey(up, pressed) }
                    onDispose { activity?.onVolumeKey = null }
                }

                // tapping the ruler moves it, or the text under it, a band at a time
                val latestRulerTap by rememberUpdatedState { y: Float ->
                    val screen = view.rootView.height.toFloat()
                    val band = reading.rulerHeight * context.resources.displayMetrics.density / screen
                    val at = reading.rulerAt
                    val step = if (y < at) -1 else 1
                    when {
                        abs(y - at) > band / 2 -> false
                        reading.rulerTap == RulerTap.PAGE -> {
                            val webView = pageState.webView
                            if (!preferences.paged && webView != null &&
                                webView.canScrollVertically(step)
                            ) {
                                webView.scrollBy(0, (step * band * screen).roundToInt())
                            } else pageState.turn?.invoke(step)
                            true
                        }

                        else -> {
                            val next = at + step * band
                            // off the end of the page: turn it, and start from the other side
                            if (next > 0.92f || next < 0.08f) {
                                pageState.turn?.invoke(step)
                                onReadingChanged(reading.copy(rulerAt = if (step > 0) 0.12f else 0.85f))
                            } else onReadingChanged(reading.copy(rulerAt = next))
                            true
                        }
                    }
                }
                SideEffect {
                    pageState.rulerTap =
                        if (reading.ruler && reading.rulerTap != RulerTap.NONE) {
                            { y -> latestRulerTap(y) }
                        } else null
                }

                var rulerDragged by remember { mutableStateOf<Float?>(null) }
                Box(
                    Modifier
                        .fillMaxSize()
                        .rulerDrag(
                            // swipes belong to the voice while it reads
                            reading.takeIf { it.ruler && aid != Aid.SPEAK },
                            onDrag = { rulerDragged = it },
                            onMoved = { onReadingChanged(reading.copy(rulerAt = it)) },
                        )
                ) {
                    // taps in the margins around the page count too
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(pageState) {
                                detectTapGestures {
                                    pageState.tapAt?.invoke(it.x / size.width, it.y / size.height)
                                }
                            }
                    )

                    // a page being written stays until there is a page to see
                    // and then fades as the text does, so that neither comes or goes at once
                    val loading = remember(bookSession) { Animatable(1f) }
                    var loaded by remember(bookSession) { mutableStateOf(false) }
                    LaunchedEffect(bookSession, pageShown) {
                        if (pageShown) {
                            loading.animateTo(0f, tween(400))
                            loaded = true
                        }
                    }
                    if (!loaded) {
                        BookTextLoader(
                            textColor, pageColor, Modifier.graphicsLayer { alpha = loading.value },
                        )
                    }

                    if (LocalScreenSettled.current) key(bookSession) {
                        EpubWebView(
                            assetLoader = assessLoader,
                            highlights = highlights.filter { it.chapterIndex == chapterIndex },
                            highlightColors = highlightColors,
                            onHighlightSelection = { start, end, text, lower ->
                                // the new highlight opens, to pick its colour or add a note
                                onAddHighlight(chapterIndex, start, end, text) { openHighlight(it, lower) }
                            },
                            onHighlightTapped = ::openHighlight,
                            defineOnLongPress = defineOnLongPress,
                            brightnessSwipe = reading.brightnessSwipe,
                            onShown = {
                                pageShown = true
                                bookOpening.pageShown()
                            },
                            mayPeek = !showToc && !showSaved && !showSearch && !showSettings &&
                                    !showMore && !showFootnote && !showHighlight && !showImage &&
                                    !showDictionary && !showSend && !showInfo && !showChrome &&
                                    !editingTaps && draft == null && aid == null && !resting &&
                                    !takingBreak,
                            onBrightnessSwipe = { swipeBrightness(it) },
                            onBrightnessSwipeEnd = {
                                dial = null
                                swiped?.let { onReadingChanged(reading.copy(brightness = it)) }
                            },
                            onWordPicked = { word, sentence ->
                                keepWord(word, sentence)
                                definedWord = word
                                showDictionary = true
                                showSettings = false
                                showMore = false
                                showSaved = false
                                showSearch = false
                                showToc = false
                            },
                            onImageTapped = {
                                imageUrl = it
                                listedImage = null
                                viewingCover = false
                                showImage = true
                            },
                            bridgeState = pageState,
                            chromeShown = showChrome && draft == null,
                            onPositionChanged = { position = it },
                            chapterUrl = chapterUrl,
                            chapterIndex = chapterIndex,
                            pendingFragment = pendingFragment,
                            pendingSearch = pendingSearch,
                            initialProgress = initialProgress,
                            navigationId = navigationId,
                            onInternalLinkClicked = { href, fragment -> followLink(href, fragment) },
                            onSaveProgress = onSaveProgress,
                            onFootnote = {
                                footnote = it
                                showFootnote = true
                                showSaved = false
                                showSearch = false
                                showToc = false
                                showSettings = false
                                showMore = false
                            },
                            preferences = shownPreferences,
                            languageTag = bookSession.languageTag.orEmpty(),
                            onToggleChrome = {
                                // tapping the page does nothing while the theme editor is open
                                if (draft == null) showChrome = !showChrome
                            },
                            taps = taps,
                            onTapAction = { runAction(it) },
                            hasNextChapter = hasNextChapter,
                            hasPreviousChapter = hasPrevChapter,
                            onPreviousChapter = onPrevButtonClicked,
                            onNextChapter = onNextButtonClicked,
                            modifier = pageModifier
                        )
                    }
                }

                // over the page but under everything that opens above it
                if (reading.ruler) {
                    ReadingRuler(reading, rulerDragged)
                }

                if (statusBar.enabled) {
                    // it steps aside for the reader's bars, rather than peeking out from behind
                    AnimatedVisibility(
                        visible = !showChrome,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier.align(
                            if (statusBar.atTop) Alignment.TopCenter else Alignment.BottomCenter
                        ),
                    ) {
                        ReaderStatusBar(
                            settings = statusBar,
                            info = statusInfo,
                            textColor = textColor,
                            onAction = { action ->
                                // nothing opens over the theme editor
                                if (draft != null) return@ReaderStatusBar
                                when (action) {
                                    StatusAction.NONE -> Unit
                                    StatusAction.MENU -> showChrome = !showChrome
                                    StatusAction.CONTENTS -> showToc = true
                                    StatusAction.SAVED -> showSaved = true
                                    StatusAction.BOOKMARK -> toggleBookmark()
                                    StatusAction.SEARCH -> showSearch = true
                                    StatusAction.APPEARANCE -> showSettings = true
                                    StatusAction.SETTINGS -> showMore = true
                                }
                            },
                            modifier = Modifier
                                .windowInsetsPadding(
                                    WindowInsets.systemBarsIgnoringVisibility
                                        .only(WindowInsetsSides.Horizontal)
                                )
                                .padding(
                                    top = if (statusBar.atTop) statusGap else 0.dp,
                                    bottom = if (statusBar.atTop) 0.dp else statusGap,
                                ),
                        )
                    }
                }

                // Back returns from a followed link first. Added after the WebView's own back
                // handling, so it comes before it; popups are added later still and close first.
                var leaving by remember { mutableStateOf(false) }
                val latestOnGoBack by rememberUpdatedState(onGoBack)
                val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                val returnCallback = remember {
                    object : OnBackPressedCallback(false) {
                        override fun handleOnBackPressed() = latestOnGoBack()
                    }
                }
                DisposableEffect(dispatcher) {
                    dispatcher?.addCallback(returnCallback)
                    onDispose { returnCallback.remove() }
                }
                SideEffect { returnCallback.isEnabled = canGoBack && !leaving }

                val placeName: (Int) -> String = { index ->
                    val toc = bookSession.book.toc
                    toc.getOrNull(findActiveEntry(bookSession.book, toc, index))?.title
                        ?: "Section ${index + 1}"
                }
                // closing a sheet after a jump also puts the bars away
                fun leaveSheet() {
                    showToc = false
                    showSaved = false
                    showChrome = false
                }

                ReaderInfoSheet(
                    visible = showInfo,
                    session = bookSession,
                    file = file,
                    title = title,
                    author = author,
                    coverPath = coverPath,
                    bookFraction = bookFraction,
                    chapter = chapterTitle,
                    chapterNumber = 1 + findActiveEntry(
                        bookSession.book, bookSession.book.toc, chapterIndex,
                    ),
                    chapterTimeLeft = timeTo(chapterEnd),
                    bookTimeLeft = timeTo(1f),
                    words = bookWords,
                    onCoverClicked = { entry ->
                        imageUrl = entry?.let { buildBookUrl(it) }
                        // the sheet sits above everything, so it makes way for the picture
                        showInfo = false
                        listedImage = null
                        viewingCover = true
                        showImage = true
                    },
                    characters = bookLength,
                    onDismiss = { showInfo = false },
                )

                ReaderBookSheet(
                    visible = showToc,
                    title = title,
                    author = author,
                    coverPath = coverPath,
                    onDismiss = { showToc = false },
                ) {
                    LaunchedEffect(Unit) { onContentsOpened() }
                    SlidingTabs(
                        titles = listOf("Chapters", "Images"),
                        selected = tocTab,
                        onSelected = { tocTab = it },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                    AnimatedContent(
                        targetState = tocTab,
                        transitionSpec = { fadeThrough(if (targetState > initialState) 1 else -1) },
                        label = "tocTab",
                    ) { tab ->
                        Column(Modifier.fillMaxSize()) {
                            if (tab == 1) {
                                ReaderImageList(
                                    scan = imageScan,
                                    book = bookSession,
                                    chapterTitle = placeName,
                                    state = imageGrid,
                                ) { image ->
                                    // the sheet sits above everything, so it makes way for the picture
                                    listedImage = image
                                    viewingCover = false
                                    imageUrl = buildBookUrl(image.path)
                                    showToc = false
                                    showImage = true
                                }
                            } else ReaderChapterList(
                                book = bookSession.book,
                                positions = chapterPositions,
                                currentChapterIndex = chapterIndex,
                                onChapterSelected = { href, fragment ->
                                    // a toc entry is just an internal link
                                    onInternalLinkClicked(href, fragment)
                                    leaveSheet()
                                },
                            )
                        }
                    }
                }

                ReaderBookSheet(
                    visible = showSaved,
                    title = title,
                    author = author,
                    coverPath = coverPath,
                    onDismiss = { showSaved = false },
                ) {
                    SlidingTabs(
                        titles = listOf("Bookmarks", "Highlights"),
                        selected = savedTab,
                        onSelected = { savedTab = it },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                    AnimatedContent(
                        targetState = savedTab,
                        transitionSpec = { fadeThrough(if (targetState > initialState) 1 else -1) },
                        label = "savedTab",
                    ) { tab ->
                        Column(Modifier.fillMaxSize()) {
                            if (tab == 0) {
                                ReaderBookmarkList(
                                    bookmarks = bookmarks,
                                    chapterTitle = placeName,
                                    onSelected = {
                                        onBookmarkSelected(it)
                                        leaveSheet()
                                    },
                                    onDelete = onDeleteBookmark,
                                )
                            } else {
                                ReaderHighlightList(
                                    highlights = highlights,
                                    colors = highlightColors,
                                    chapterTitle = placeName,
                                    onSelected = {
                                        onHighlightSelected(it)
                                        leaveSheet()
                                    },
                                    onDelete = onDeleteHighlight,
                                )
                            }
                        }
                    }
                }

                ReaderMoreSettings(
                    visible = showMore,
                    statusBar = statusBar,
                    info = statusInfo,
                    importedFonts = importedFonts,
                    pageColor = pageColor,
                    textColor = textColor,
                    onChange = onStatusBarChanged,
                    taps = taps,
                    onTapsChange = onTapsChanged,
                    onEditTapsOnPage = {
                        showMore = false
                        showChrome = false
                        editingTaps = true
                    },
                    reading = reading,
                    onReadingChange = {
                        swiped = null
                        onReadingChanged(it)
                    },
                    paged = preferences.paged,
                    onReadAloud = { toggleAid(Aid.SPEAK) },
                    onAutoScroll = { toggleAid(Aid.SCROLL) },
                    onDismiss = { showMore = false },
                )

                // a sheet or the like is in front of the page
                val covered = showToc || showSaved || showSearch || showSettings || showMore ||
                        showFootnote || showHighlight || showImage || editingTaps ||
                        showDictionary || showSend || showInfo || draft != null
                val controls = !covered && !showChrome
                val pillModifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                    .padding(bottom = 12.dp + if (statusBar.atTop) 0.dp else statusRoom)
                when (aid) {
                    Aid.SPEAK -> ReadAloud(
                        pageState = pageState,
                        chapterIndex = chapterIndex,
                        language = bookSession.languageTag.orEmpty(),
                        rate = reading.speechRate,
                        pitch = reading.speechPitch,
                        onVoice = { rate, pitch ->
                            onReadingChanged(reading.copy(speechRate = rate, speechPitch = pitch))
                        },
                        hasPreviousChapter = hasPrevChapter,
                        hasNextChapter = hasNextChapter,
                        onPreviousChapter = { onChapterSkip(chapterIndex - 1) },
                        onNextChapter = onNextButtonClicked,
                        showControls = controls,
                        waiting = resting || takingBreak,
                        buttonLift = if (statusBar.atTop) 0.dp else statusRoom,
                        onClose = { aid = null },
                    )

                    Aid.SCROLL -> AutoScroll(
                        pageState = pageState,
                        chapterIndex = chapterIndex,
                        speed = reading.scrollSpeed,
                        onSpeed = { onReadingChanged(reading.copy(scrollSpeed = it)) },
                        waiting = !controls || resting || takingBreak,
                        hasNextChapter = hasNextChapter,
                        onNextChapter = onNextButtonClicked,
                        showControls = controls,
                        onClose = { aid = null },
                        modifier = pillModifier,
                    )

                    null -> Unit
                }

                if (takingBreak) {
                    BreakScreen(
                        readFor = null,
                        seconds = reading.breakSeconds,
                        onSnooze = null,
                        onDone = { takingBreak = false },
                    )
                }

                if (reading.breakReminder) {
                    BreakReminder(reading.breakMinutes, reading.breakSeconds) { resting = it }
                }

                swiped?.let {
                    // shown while the finger is at it, and a moment after
                    var shown by remember { mutableStateOf(true) }
                    LaunchedEffect(it) {
                        shown = true
                        delay(1200)
                        shown = false
                    }
                    AnimatedVisibility(
                        visible = shown,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Surface(shape = CircleShape, shadowElevation = 6.dp) {
                            Text(
                                text = if (it < 0) "Phone's brightness"
                                else "Brightness ${(sqrt(it) * 100).roundToInt()}%",
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                        }
                    }
                }

                // shows that the corner tap took
                AnimatedVisibility(
                    visible = taps.corner && bookmarksHere.isNotEmpty() && !showChrome,
                    enter = scaleIn(initialScale = 0.9f) + fadeIn(),
                    exit = scaleOut(targetScale = 0.9f) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                        .padding(end = 12.dp),
                ) {
                    Icon(
                        Ph.BookmarkSimpleFill,
                        contentDescription = "This page is bookmarked",
                        tint = textColor.copy(alpha = 0.6f),
                    )
                }

                if (editingTaps) {
                    ReaderTapEditor(taps, onTapsChanged, onDone = { editingTaps = false })
                }

                // our own actions for selected text, in place of the system's menu
                pageState.selection?.let { selection ->
                    ReaderSelectionBar(selection) { action ->
                        val webView = pageState.webView as? ReaderWebView
                            ?: return@ReaderSelectionBar
                        when (action) {
                            SelectionAction.DEFINE -> webView.onDefine()
                            SelectionAction.HIGHLIGHT -> webView.onHighlight()
                            SelectionAction.SEARCH -> webView.onWebSearch()
                            SelectionAction.COPY -> webView.withSelectedText {
                                clipboard.setText(AnnotatedString(it))
                            }

                            SelectionAction.SEND -> webView.withSelectedText { send(it) }
                        }
                        webView.finishSelection()
                    }
                }

                ReaderDictionaryPopup(
                    visible = showDictionary,
                    word = definedWord,
                    language = bookSession.languageTag.orEmpty(),
                    onDismiss = { showDictionary = false },
                    onSearchBook = {
                        showDictionary = false
                        onSearchQueryChange(it)
                        showSearch = true
                    },
                    // the dictionary highest in the order has the last word, however slow
                    onMeaning = { word, meaning, place ->
                        sought?.takeIf { it.word == keptAs(word) && place < soughtPlace }?.let {
                            record.lookedUp(it.copy(meaning = meaning))
                            soughtPlace = place
                        }
                    },
                )

                ReaderSendSheet(
                    visible = showSend,
                    text = sentText,
                    onDismiss = { showSend = false },
                )

                ReaderImageViewer(
                    visible = showImage,
                    url = imageUrl,
                    bookSession = bookSession,
                    background = shownPreferences.backgroundColor?.let { Color(it) } ?: Color.White,
                    onDismiss = {
                        showImage = false
                        // back to where it was picked from
                        if (listedImage != null) showToc = true
                        if (viewingCover) showInfo = true
                    },
                    // the library's smaller copy, if the book's own cannot be found
                    file = coverPath.takeIf { viewingCover && imageUrl == null },
                    onShowInBook = listedImage?.let { image ->
                        {
                            showImage = false
                            showChrome = false
                            pageState.webView?.evaluateJavascript(buildReadProgressScript()) {
                                val progress = it?.toDoubleOrNull() ?: 0.0
                                onImageLocated(
                                    image.chapterIndex, image.ordinal,
                                    ReaderLocation(chapterIndex, progress),
                                )
                            }
                        }
                    },
                )

                ReaderNotePopup(
                    visible = showFootnote,
                    note = footnote,
                    onGoToNote = {
                        showFootnote = false
                        followLink(it.href, it.fragment)
                    },
                    onDismiss = { showFootnote = false },
                )

                ReaderHighlightPopup(
                    visible = showHighlight,
                    highlight = lastHighlight?.takeIf { it.id == openHighlightId },
                    atTop = highlightLower,
                    barsShown = showChrome,
                    colors = highlightColors,
                    pageColor = preferences.backgroundColor,
                    textColor = preferences.textColor,
                    onColorSelected = onHighlightSlotSelected,
                    onSlotColorChanged = onSlotColorChanged,
                    onNoteChanged = onHighlightNoteChanged,
                    onRemove = {
                        onDeleteHighlight(it)
                        showHighlight = false
                    },
                    onCopy = {
                        clipboard.setText(AnnotatedString(it.text))
                        showHighlight = false
                    },
                    onDefine = {
                        showHighlight = false
                        val word = cleanWord(it.text)
                        if (word.isNotEmpty()) {
                            fun define(sentence: String) {
                                keepWord(word, sentence)
                                definedWord = word
                                showDictionary = true
                            }
                            val script = buildWordContextScript(it.start, it.end)
                            pageState.webView?.evaluateJavascript(script) { result ->
                                define(
                                    runCatching { JSONObject(result).getString("sentence") }
                                        .getOrDefault(""),
                                )
                            } ?: define("")
                        }
                    },
                    onSend = {
                        showHighlight = false
                        // the note travels with the words it is about
                        send(listOfNotNull(it.text, it.note?.ifBlank { null }).joinToString("\n\n"))
                    },
                    onDismiss = { showHighlight = false },
                )

                ReaderSearchPopup(
                    visible = showSearch,
                    state = searchState,
                    onQueryChange = onSearchQueryChange,
                    onOptionsChange = onSearchOptionsChange,
                    history = searchHistory,
                    onSubmit = onSearchSubmitted,
                    onClearHistory = onClearSearchHistory,
                    chapterTitle = { index ->
                        val toc = bookSession.book.toc
                        toc.getOrNull(findActiveEntry(bookSession.book, toc, index))?.title
                            ?: "Section ${index + 1}"
                    },
                    onSelected = { openSearchResult(it) },
                    onDismiss = { showSearch = false },
                )

                ReaderSettingsPopup(
                    visible = showSettings,
                    preferences = preferences,
                    themes = themes,
                    useDarkSlot = editedSlot ?: useDarkTheme,
                    onDecreaseFontClicked = onDecreaseFontClicked,
                    onIncreaseFontClicked = onIncreaseFontClicked,
                    onFontFamilySelected = onFontFamilySelected,
                    importedFonts = importedFonts,
                    onImportFonts = onImportFonts,
                    onDeleteFont = onDeleteFont,
                    onThemeModeSelected = onThemeModeSelected,
                    onThemeSelected = onThemeSelected,
                    onThemeDeleted = onThemeDeleted,
                    onEditTheme = { theme, forDark ->
                        // a new theme starts from a plain light or dark page
                        val base = theme ?: ReaderThemes.find(
                            if (forDark) ReaderThemes.DARK_ID else ReaderThemes.LIGHT_ID
                        )
                        draft = ThemeDraft(
                            id = theme?.id,
                            name = theme?.name ?: "My theme",
                            background = base.backgroundColor!!,
                            text = base.textColor!!,
                            forDark = forDark,
                        )
                        editedSlot = forDark
                        showSettings = false
                        showMore = false
                    },
                    onLayoutChanged = onLayoutChanged,
                    onDismiss = {
                        showSettings = false
                        editedSlot = null
                    },
                )

                // the pill glides up and down with the toolbar, settling like it does
                val returnPillBottom by animateDpAsState(
                    targetValue = if (showChrome) 168.dp // over the seek bar too
                    else 16.dp + if (statusBar.atTop) 0.dp else statusRoom,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "returnPillBottom",
                )

                // offered after following a link; sits above the toolbar when that is showing
                AnimatedVisibility(
                    visible = canGoBack && !showToc && !showSettings && !showMore && !showSearch && !showSaved
                            && !showFootnote && !showHighlight && draft == null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                        // a spring can overshoot, and negative padding would crash
                        .padding(bottom = returnPillBottom.coerceAtLeast(0.dp)),
                ) {
                    ReaderReturnPill(onGoBack = onGoBack, onDismiss = onDismissGoBack)
                }

                // tap-to-toggle chrome: the top bar floats over the page
                AnimatedVisibility(
                    visible = showChrome && draft == null,
                    modifier = Modifier.align(Alignment.TopCenter),
                    // the bars come in from their edges, fading as they move
                    enter = barEnter(-1),
                    exit = barExit(-1)) {
                    ReaderScreenTopBar(
                        title = title,
                        chapterTitle = chapterTitle,
                        // the arrow in the top bar always leaves the book
                        onBackClicked = {
                            leaving = true
                            returnCallback.isEnabled = false
                            onBackClicked()
                        },
                        isBookmarked = bookmarksHere.isNotEmpty(),
                        onBookmarkClicked = { toggleBookmark() },
                        onTitleClicked = { showInfo = true },
                    )
                }

                // tap-to-toggle chrome: the bottom bar floats over the page
                AnimatedVisibility(
                    visible = showChrome && draft == null,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = barEnter(1),
                    exit = barExit(1)) {
                    // the seek bar rides on top of the toolbar. Full width all the time, so nothing
                    // shifts sideways when it goes
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LaunchedEffect(Unit) { onContentsOpened() } // where chapters start
                        // where each chapter starts in the book, once that is known
                        val starts = spine.map { chapterPositions[it.href to null] }
                            .takeIf { all -> null !in all }?.filterNotNull()
                        // a cover has no text, so it shares 0 with what follows: the very
                        // start of the bar means the very first page
                        fun chapterAt(at: Float) =
                            if (at <= 0.001f) 0
                            else starts?.indexOfLast { it <= at }?.coerceAtLeast(0)
                                ?: chapterIndex
                        ReaderSeekBar(
                            // room for the shadow, which fading would otherwise cut square
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            fraction = bookFraction,
                            placeAt = { placeName(chapterAt(it)) },
                            onSeek = { at ->
                                val from = bookFraction
                                val here = position
                                if (starts != null && from != null && here != null) {
                                    val index = chapterAt(at)
                                    val end = starts.getOrNull(index + 1) ?: 1f
                                    val length = (end - starts[index]).coerceAtLeast(1e-6f)
                                    onSeek(
                                        ReaderLocation(
                                            index,
                                            ((at - starts[index]) / length)
                                                .coerceIn(0f, 1f).toDouble(),
                                        ),
                                        ReaderLocation(chapterIndex, here.progress),
                                    )
                                }
                            },
                            hasPrevious = hasPrevChapter,
                            hasNext = hasNextChapter,
                            // a chapter button lands at that chapter's start, either way
                            onPrevious = { onChapterSkip(chapterIndex - 1) },
                            onNext = { onChapterSkip(chapterIndex + 1) },
                        )

                        ReaderScreenBottomBar(
                            actions = reading.toolbar,
                            // only one popup at a time: a second press closes it again
                            onAction = { action ->
                                val wasToc = showToc
                                val wasSaved = showSaved
                                val wasSearch = showSearch
                                val wasSettings = showSettings
                                showToc = false
                                showSaved = false
                                showSearch = false
                                showSettings = false
                                showMore = false
                                val closing = when (action) {
                                    TapAction.CONTENTS -> wasToc
                                    TapAction.SAVED -> wasSaved
                                    TapAction.SEARCH -> wasSearch
                                    TapAction.APPEARANCE -> wasSettings
                                    else -> false
                                }
                                if (!closing) runAction(action)
                            },
                            onMoreClicked = {
                                showMore = !showMore
                                showSettings = false
                                showSaved = false
                                showSearch = false
                                showToc = false
                            },
                        )
                    }
                }

                // the last draft is kept so the panel still has content while it slides away
                var lastDraft by remember { mutableStateOf<ThemeDraft?>(null) }
                draft?.let { lastDraft = it }

                AnimatedVisibility(
                    visible = draft != null,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    ) { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    lastDraft?.let { current ->
                        ReaderThemeEditor(
                            draft = current,
                            // taps on the panel while it is leaving are ignored
                            onDraftChange = { if (draft != null) draft = it },
                            onSave = {
                                if (draft != null) {
                                    onThemeSaved(current)
                                    showSettings = true
                                }
                                draft = null
                            },
                            onCancel = {
                                if (draft != null) showSettings = true
                                draft = null
                            },
                        )
                    }
                }

            }
        }
    }
}

// what keeps the book going without a hand on it
private enum class Aid { SPEAK, SCROLL }

// turns an epub-relative path into the url the asset loader serves it from
private fun buildBookUrl(href: String): String {
    val builder =
        Uri.Builder().scheme("https").authority("appassets.androidplatform.net").appendPath("book")

    href.removePrefix("/").split("/").forEach { segment ->
        if (segment.isNotEmpty()) {
            builder.appendPath(segment)
        }
    }
    return builder.build().toString()
}
