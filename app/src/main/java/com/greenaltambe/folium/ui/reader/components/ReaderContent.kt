package com.greenaltambe.folium.ui.reader.components

import kotlin.math.roundToInt
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import com.greenaltambe.folium.data.preferences.ReaderThemes
import com.greenaltambe.folium.data.preferences.ReaderTheme
import com.greenaltambe.folium.ui.theme.FoliumTheme
import com.greenaltambe.folium.data.preferences.ThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.app.Activity
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
    onBackClicked: () -> Unit,
    chapterIndex: Int,
    pendingFragment: String?,
    initialProgress: Double,
    navigationId: Int,
    preferences: ReaderPreferences,
    onPrevButtonClicked: () -> Unit,
    onNextButtonClicked: () -> Unit,
    onInternalLinkClicked: (String, String?) -> Unit,
    onSaveProgress: (ReaderLocation) -> Unit,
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
    var draft by remember { mutableStateOf<ThemeDraft?>(null) } // the theme being edited, if any

    // while editing, the page and the bars show the draft instead of the saved theme
    val shownPreferences = draft?.let {
        preferences.copy(backgroundColor = it.background, textColor = it.text)
    } ?: preferences
    val shownDark = draft?.forDark ?: useDarkTheme
    val view = LocalView.current
    val window = (view.context as? Activity)?.window

    // where the reader is: the toc entry for this chapter, and how far down it
    val chapterTitle = remember(bookSession, chapterIndex) {
        val toc = bookSession.book.toc
        toc.getOrNull(findActiveEntry(bookSession.book, toc, chapterIndex))?.title
    }
    var chapterProgress by remember(chapterIndex) { mutableDoubleStateOf(0.0) }

    // the screen stays on while a book is open
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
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
    val systemDark = isSystemInDarkTheme()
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

                key(bookSession) {
                    EpubWebView(
                        assetLoader = assessLoader,
                        chapterUrl = chapterUrl,
                        chapterIndex = chapterIndex,
                        pendingFragment = pendingFragment,
                        initialProgress = initialProgress,
                        navigationId = navigationId,
                        onInternalLinkClicked = onInternalLinkClicked,
                        onSaveProgress = onSaveProgress,
                        preferences = shownPreferences,
                        languageTag = bookSession.languageTag.orEmpty(),
                        onToggleChrome = {
                            // tapping the page does nothing while the theme editor is open
                            if (draft == null) showChrome = !showChrome
                        },
                        hasNextChapter = hasNextChapter,
                        hasPreviousChapter = hasPrevChapter,
                        onPreviousChapter = onPrevButtonClicked,
                        onNextChapter = onNextButtonClicked,
                        onProgressChanged = { chapterProgress = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                            // fixed top and bottom margins: the text scrolls inside them
                            .padding(
                                top = preferences.marginTop.dp,
                                bottom = preferences.marginBottom.dp,
                            )
                    )
                }

                // chapter list; declared before the bars so they stay on top of its scrim
                ReaderTocPopup(
                    visible = showToc,
                    book = bookSession.book,
                    currentChapterIndex = chapterIndex,
                    onChapterSelected = { href, fragment ->
                        // a toc entry is just an internal link
                        onInternalLinkClicked(href, fragment)
                        showToc = false
                        showChrome = false
                    },
                    onDismiss = { showToc = false },
                )

                ReaderSettingsPopup(
                    visible = showSettings,
                    preferences = preferences,
                    themes = themes,
                    useDarkSlot = useDarkTheme,
                    onDecreaseFontClicked = onDecreaseFontClicked,
                    onIncreaseFontClicked = onIncreaseFontClicked,
                    onFontFamilySelected = onFontFamilySelected,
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
                        showSettings = false
                    },
                    onLayoutChanged = onLayoutChanged,
                    onDismiss = { showSettings = false },
                )

                // tap-to-toggle chrome: the top bar floats over the page
                AnimatedVisibility(
                    visible = showChrome && draft == null,
                    modifier = Modifier.align(Alignment.TopCenter),
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut()) {
                    ReaderScreenTopBar(
                        title = title,
                        chapterTitle = chapterTitle,
                        onBackClicked = onBackClicked,
                    )
                }

                // tap-to-toggle chrome: the bottom bar floats over the page
                AnimatedVisibility(
                    visible = showChrome && draft == null,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    // the toolbar bounces in from below
                    enter = slideInVertically(
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    ) { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // an open popup needs this space
                        if (!showToc && !showSettings) {
                            ReaderPosition(
                                chapterIndex = chapterIndex,
                                chapterCount = spine.size,
                                chapterProgress = chapterProgress,
                            )
                        }
                        ReaderScreenBottomBar(
                            // only one popup at a time
                            onChaptersClicked = {
                                showToc = !showToc
                                showSettings = false
                            },
                            isChaptersOpen = showToc,
                            onSettingsClicked = {
                                showSettings = !showSettings
                                showToc = false
                            },
                            isSettingsOpen = showSettings,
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
                            dampingRatio = Spring.DampingRatioLowBouncy,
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
                                if (draft != null) onThemeSaved(current)
                                draft = null
                            },
                            onCancel = { draft = null },
                        )
                    }
                }

            }
        }
    }
}

// "4 of 22 · 18%": the file being read, and how far through the whole book. Files differ in
// length, so the percentage is approximate.
@Composable
private fun ReaderPosition(chapterIndex: Int, chapterCount: Int, chapterProgress: Double) {
    val percent = ((chapterIndex + chapterProgress) / chapterCount * 100).roundToInt()
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 4.dp,
    ) {
        Text(
            text = "${chapterIndex + 1} of $chapterCount · $percent%",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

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
