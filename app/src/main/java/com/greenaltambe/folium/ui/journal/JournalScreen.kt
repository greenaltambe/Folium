package com.greenaltambe.folium.ui.journal

import com.greenaltambe.folium.ui.library.components.InSight
import com.greenaltambe.folium.ui.theme.StatusShade
import androidx.compose.foundation.layout.windowInsetsPadding
import com.greenaltambe.folium.ui.theme.steadyStatusBars
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.data.markdown
import com.greenaltambe.folium.data.Passage
import com.greenaltambe.folium.data.Marked
import com.greenaltambe.folium.ui.theme.Motion
import com.greenaltambe.folium.ui.navigation.LocalMenuPages
import com.greenaltambe.folium.ui.navigation.Page
import com.greenaltambe.folium.ui.navigation.PagesMenu
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import com.greenaltambe.folium.ui.theme.expandVertically
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.shrinkVertically
import com.greenaltambe.folium.ui.theme.slideInVertically
import com.greenaltambe.folium.ui.theme.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.ankiCsv
import com.greenaltambe.folium.data.dictionary.due
import com.greenaltambe.folium.data.dictionary.dueOn
import com.greenaltambe.folium.data.dictionary.isLearnt
import com.greenaltambe.folium.data.dictionary.isPassage
import com.greenaltambe.folium.data.dictionary.isSound
import com.greenaltambe.folium.data.dictionary.streak
import com.greenaltambe.folium.data.dictionary.trickyWords
import com.greenaltambe.folium.data.parser.normalizeForSearch
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.Suggestion
import com.greenaltambe.folium.ui.library.components.CountPill
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import com.greenaltambe.folium.ui.library.components.PILLS_HEIGHT
import com.greenaltambe.folium.ui.library.components.ReportScroll
import com.greenaltambe.folium.ui.library.components.SearchIslands
import com.greenaltambe.folium.ui.library.components.SearchSuggestions
import com.greenaltambe.folium.ui.library.suggest
import com.greenaltambe.folium.ui.navigation.FoliumAppScreen
import com.greenaltambe.folium.ui.reader.components.ReaderDictionaryPopup
import com.greenaltambe.folium.ui.reader.components.SavedEmpty
import com.greenaltambe.folium.ui.reader.components.SavedRow
import kotlinx.coroutines.launch

/** A bookmark or a highlight, as the list sees either. */
private class Saved(
    val key: Any,
    val bookHash: String,
    val chapter: Int,
    val createdAt: Long,
    val words: String,
    val note: String? = null,
    val color: Int? = null, // of a highlight
    val meaning: String? = null, // of a word
    val what: String,
    val route: (uri: String) -> FoliumAppScreen.Reader,
    val delete: () -> Unit,
    val word: SavedWord? = null,
    val restore: () -> Unit,
)

private enum class Kind(val label: String, val icon: ImageVector) {
    BOOKMARKS("Bookmarks", Ph.BookmarkSimple),
    HIGHLIGHTS("Highlights", Ph.Highlighter),
    NOTES("Notes", Ph.ListBullets),
    WORDS("Words", Ph.TextAa),
}

private class BookEntries(val book: Book, val entries: List<Saved>)

private class JournalTab(
    val loading: Boolean,
    val here: List<Saved>,
    val listed: List<Saved>,
    val groups: List<BookEntries>,
)

/** Every book's saved places. [books] is null while the library is being read. */
@Composable
fun JournalScreen(
    books: List<ShelvedBook>?,
    onOpen: (FoliumAppScreen.Reader) -> Unit,
    navigationBar: @Composable () -> Unit,
    journal: JournalViewModel = viewModel(factory = JournalViewModel.Factory),
    showWords: Boolean = false, // asked for from outside
    onWordsShown: () -> Unit = {},
) {
    val bookmarks by journal.bookmarks.collectAsStateWithLifecycle()
    val highlights by journal.highlights.collectAsStateWithLifecycle()
    val colors by journal.colors.collectAsStateWithLifecycle()
    val words by journal.words.collectAsStateWithLifecycle()
    val log by journal.log.collectAsStateWithLifecycle()
    val reviewed = log.map { it.at }
    val tricky = trickyWords(log)
    var opened by rememberSaveable { mutableStateOf<String?>(null) } // the word looked into
    var lookingUp by rememberSaveable { mutableStateOf(false) } // that word, again
    var openedDay by rememberSaveable { mutableStateOf<Long?>(null) } // of the week
    var picked by rememberSaveable { mutableStateOf<Narrow?>(null) } // of the words
    val pager = rememberPagerState { Kind.entries.size }
    val active = Kind.entries[pager.currentPage]
    val lists = Kind.entries.map { rememberLazyListState() }
    var search by rememberSaveable { mutableStateOf<String?>(null) } // null while not searching
    val query = search.orEmpty()
    LaunchedEffect(showWords) {
        if (showWords) {
            pager.scrollToPage(Kind.WORDS.ordinal)
            search = null
            picked = null
            onWordsShown()
        }
    }
    val told = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val marks = remember(bookmarks, journal) { bookmarks?.map { it.saved(journal) } }
    val passages = remember(highlights, journal) { highlights?.map { it.saved(journal) } }
    val looked = remember(words, journal) { words?.map { it.saved(journal) } }
    val byHash = remember(books) { books.orEmpty().map { it.book }.associateBy { it.contentHash } }
    val wanted = normalizeForSearch(query).trim()
    val overWords = search == null
    val stage = picked
    // The pager can show two different lists at once. Build only the tabs in use.
    val tabs = remember(marks, passages, looked, byHash, wanted, overWords, stage, tricky) {
        Kind.entries.associateWith { kind ->
            lazy(LazyThreadSafetyMode.NONE) {
                val saved = when (kind) {
                    Kind.WORDS -> looked
                    Kind.BOOKMARKS -> marks
                    Kind.HIGHLIGHTS -> passages
                    Kind.NOTES -> passages?.filter { it.note != null }
                }
                // Words remain available even if their book has left the library.
                val here = saved.orEmpty().filter { kind == Kind.WORDS || it.bookHash in byHash }
                val listed = here.filter { entry ->
                    val book = byHash[entry.bookHash]
                    when {
                        kind == Kind.WORDS && overWords && stage != null ->
                            entry.word?.let { !isPassage(it.word) && stage.takes(it, tricky) } == true
                        wanted.isEmpty() -> true
                        else -> listOf(
                            entry.words, entry.note.orEmpty(), entry.meaning.orEmpty(),
                            book?.title.orEmpty(), book?.author.orEmpty(),
                        ).any { normalizeForSearch(it).contains(wanted, ignoreCase = true) }
                    }
                }
                // Words have a single chronological list. Other tabs group entries by book.
                val groups = if (kind == Kind.WORDS) emptyList() else listed.groupBy { it.bookHash }
                    .map { (hash, entries) -> BookEntries(byHash.getValue(hash), entries) }
                    .sortedByDescending { group -> group.entries.maxOf { it.createdAt } }
                JournalTab(saved == null, here, listed, groups)
            }
        }
    }
    val current = tabs.getValue(active).value

    // books and authors among those with something in this list
    val marked = current.here.map { it.bookHash }.toSet()
    val suggestions = suggest(books.orEmpty().filter { it.book.contentHash in marked }, query)
        .filterNot { it is Suggestion.OfSeries } // not looked for here
    var typing by remember { mutableStateOf(false) } // in the search field
    val offering = search != null && typing && suggestions.isNotEmpty()
    val focusManager = LocalFocusManager.current

    // every word is reviewed, whether or not its book is still here
    val waiting = due(words.orEmpty(), System.currentTimeMillis())

    val export = rememberHighlightExport { only ->
        markdown(
            current.groups.filter { only == null || it.book.contentHash == only }.map { group ->
                journal.load(group.book.uri)
                Marked(
                    group.book.title, group.book.author,
                    group.entries.map {
                        Passage(journal.chapterName(group.book.uri, it.chapter), it.words, it.note)
                    },
                )
            }
        )
    }

    fun remove(entry: Saved, what: String) {
        entry.delete()
        scope.launch {
            told.currentSnackbarData?.dismiss()
            val answer = told.showSnackbar(
                "$what deleted", actionLabel = "Undo", duration = SnackbarDuration.Short,
            )
            if (answer == SnackbarResult.ActionPerformed) entry.restore()
        }
    }

    val scrolled = remember { mutableStateOf(false) }
    ReportScroll(lists[pager.currentPage], scrolled)
    BackHandler(search != null) { search = null }
    // the pills are out of the way while going down the list, back on the way up, as the
    // library's are. Not from under a finger that is exploring the screen, though
    val context = LocalContext.current
    var scrolledAway by remember { mutableStateOf(false) }
    LaunchedEffect(pager.targetPage, search == null) { scrolledAway = false }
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

    val offers = Page.JOURNAL in LocalMenuPages.current // reached from the menu, it has it too

    Scaffold(
        modifier = Modifier.nestedScroll(scrolls),
        bottomBar = navigationBar,
        snackbarHost = { SnackbarHost(told) },
        topBar = {
            Box {
                // keeps the status bar readable over what scrolls beneath it
                StatusShade()
                CompositionLocalProvider(LocalScrolled provides scrolled) {
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.steadyStatusBars)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .zIndex(1f) // the pills slide away beneath it
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            // the library's own islands, so that searching moves as it does there
                            SearchIslands(
                                Ph.BookmarksSimple, "Journal", // words are counted as words, the rest by their books
                                if (active != Kind.WORDS) count(current.groups.size, "book")
                                else count(current.here.count { !isPassage(it.words) }, "word"),
                                "Words, title or author",
                                query = search,
                                onQueryChange = { search = it },
                                onSearchFocus = { typing = it },
                                onOptions = null,
                                presence = updateTransition(EnterExitState.Visible, "islands"),
                                name = Modifier,
                                actions = Modifier,
                                menu = if (!offers) null else ({ open, dismiss ->
                                    PagesMenu(open, Page.JOURNAL, offset = (-50).dp, dismiss)
                                }),
                            )
                        }
                        // their room stays while they are away, so the list never jumps
                        Box(Modifier.fillMaxWidth().height(PILLS_HEIGHT)) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !scrolledAway && !offering,
                                enter = slideInVertically(tween(180)) { -it } + fadeIn(tween(180)),
                                exit = slideOutVertically(tween(150)) { -it } + fadeOut(tween(100)),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp),
                                ) {
                                    Kind.entries.forEach { tab ->
                                        val selected = pager.targetPage == tab.ordinal
                                        InSight(selected) {
                                            CountPill(
                                                label = tab.label,
                                                icon = tab.icon,
                                                count = when (tab) {
                                                    Kind.BOOKMARKS -> marks.orEmpty()
                                                    Kind.HIGHLIGHTS -> passages.orEmpty()
                                                    Kind.WORDS -> looked.orEmpty()
                                                    Kind.NOTES -> passages.orEmpty().filter { it.note != null }
                                                }.count { entry ->
                                                    if (tab == Kind.WORDS) !isPassage(entry.words)
                                                    else entry.bookHash in byHash
                                                },
                                                selected = selected,
                                                onClick = {
                                                    scope.launch {
                                                        if (Motion.extras) pager.animateScrollToPage(tab.ordinal)
                                                        else pager.scrollToPage(tab.ordinal)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        // the list passes beneath what floats over it
        val top = padding.calculateTopPadding()
        val bottom = padding.calculateBottomPadding()
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pager,
                key = { Kind.entries[it].name },
                modifier = Modifier.fillMaxSize(),
            ) { index ->
                val kind = Kind.entries[index]
                val list = lists[index]
                val data = tabs.getValue(kind).value
                val here = data.here
                val listed = data.listed
                val groups = data.groups
                val exports = kind == Kind.HIGHLIGHTS || kind == Kind.NOTES
                val clear = Modifier.padding(top = top, bottom = bottom)
                when {
                    data.loading || books == null -> Unit // a moment only
                    here.isEmpty() -> Box(clear) {
                        when (kind) {
                            Kind.BOOKMARKS -> SavedEmpty(
                                Ph.BookmarkSimple, "No bookmarks yet",
                                "Tap the bookmark button while reading",
                            )
                            Kind.HIGHLIGHTS -> SavedEmpty(
                                Ph.Highlighter, "No highlights yet", "Long-press some text while reading",
                            )
                            Kind.WORDS -> SavedEmpty(
                                Ph.TextAa, "No words yet",
                                "Select a word while reading and tap Define",
                            )
                            Kind.NOTES -> SavedEmpty(
                                Ph.Highlighter, "No notes yet", "Tap a highlight to add one",
                            )
                        }
                    }
                    // words keep one list, searched or not
                    kind == Kind.WORDS && (search == null || listed.isNotEmpty()) -> {
                        val now = System.currentTimeMillis()
                        val all = here.mapNotNull { it.word }.filterNot { isPassage(it.word) }
                        val brief = here.associate { it.key to it.meaning.orEmpty() }
                        // what waits, or if nothing does, what will soonest
                        val learning = all.filter(::isLearnt)
                        val next = learning.filter { dueOn(it) <= now }.ifEmpty { learning }
                            .sortedBy(::dueOn).take(8)
                        LazyColumn(
                            state = list,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(top = top, bottom = bottom + 16.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (overWords) item(key = "headline") {
                                WordsHeadline(waiting.size, learning.isNotEmpty()) {
                                    journal.review(practice = waiting.isEmpty())
                                }
                            }
                            if (overWords) item(key = "week") {
                                Box(Modifier.padding(top = 24.dp)) {
                                    WordsWeek(reviewed, streak(reviewed, now), now) { openedDay = it }
                                }
                            }
                            if (overWords && next.isNotEmpty()) item(key = "next") {
                                Box(Modifier.padding(top = 24.dp)) {
                                    NextWords(
                                        if (next.any { dueOn(it) <= now }) "Up next" else "Coming up",
                                        next,
                                        book = { byHash[it.bookHash] },
                                        meaning = { brief[it.word].orEmpty() },
                                        onOpen = { opened = it.word },
                                    )
                                }
                            }
                            if (overWords) item(key = "stages") {
                                Box(Modifier.padding(top = 24.dp, bottom = 4.dp)) {
                                    StagePills(all, tricky, picked) {
                                        picked = it
                                    }
                                }
                            }
                            if (listed.isEmpty()) item(key = "none") { NoWordsHere() }
                            // the last looked up first, whichever book it was in
                            // translated passages are not learnt, and so stand apart at the end
                            val (passages, single) = listed.sortedByDescending { it.createdAt }
                                .partition { isPassage(it.words) }
                            val (kept, gone) = single.partition { it.bookHash in byHash }
                            // keys are marked, as a saved word may be "week" or "none"
                            items(kept + gone + passages, key = { "word-${it.key}" }) { entry ->
                                val book = byHash[entry.bookHash]
                                val heading = when {
                                    entry === passages.firstOrNull() -> "Translations"
                                    entry === gone.firstOrNull() -> "Not in your library"
                                    else -> null
                                }
                                Column((if (Motion.extras) Modifier.animateItem() else Modifier)) {
                                    if (heading != null) Box(
                                        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp)
                                    ) { SectionTitle(heading) }
                                    WordRow(
                                        word = entry.word?.takeIf { !isPassage(it.word) },
                                        text = entry.words,
                                        meaning = entry.meaning.orEmpty().replace('\n', ' '),
                                        from = book?.title.orEmpty(),
                                        now = now,
                                        tricky = entry.words in tricky,
                                        onClick = { opened = entry.words },
                                        onDelete = { remove(entry, entry.what) },
                                    )
                                }
                            }
                            if (overWords) item(key = "export") {
                                ExportWords {
                                    ankiCsv(words.orEmpty()) { byHash[it.bookHash]?.title.orEmpty() }
                                }
                            }
                        }
                    }
                    groups.isEmpty() -> Box(clear) {
                        SavedEmpty(Ph.MagnifyingGlassMinus, "Nothing matches")
                    }
                    else -> LazyColumn(
                        state = list,
                        contentPadding = PaddingValues(
                            start = 12.dp, top = top, end = 12.dp, bottom = bottom + 16.dp,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // at the head, as the foot of a long list is a long way off
                        if (exports) item(key = "export-$kind") {
                            RowGroup {
                                ActionRow(
                                    if (search == null) "Export all" else "Export these",
                                    Ph.ArrowSquareOut,
                                    detail = "As a Markdown file of ${count(groups.size, "book")}",
                                    onClick = { export(null, null) },
                                )
                            }
                        }
                        groups.forEach { group ->
                            val book = group.book
                            item(key = "book-$kind-${book.contentHash}") {
                                LaunchedEffect(book.uri) { journal.readChapters(book.uri) }
                                BookHeading(
                                    book,
                                    (if (Motion.extras) Modifier.animateItem() else Modifier),
                                    onExport = if (!exports) null
                                    else ({ export(book.contentHash, book.title) }),
                                )
                            }
                            items(group.entries, key = { "$kind-${it.key}" }) { entry ->
                                val what = entry.what
                                SavedRow(
                                    place = journal.chapterName(book.uri, entry.chapter),
                                    createdAt = entry.createdAt,
                                    onClick = {
                                        if (entry.word != null) opened = entry.words
                                        else onOpen(entry.route(book.uri))
                                    },
                                    onDelete = { remove(entry, what) },
                                    deleteLabel = "Delete ${what.lowercase()}",
                                    modifier = Modifier.then(if (Motion.extras) Modifier.animateItem() else Modifier),
                                ) {
                                    val serif = MaterialTheme.typography.bodyLarge
                                        .copy(fontFamily = FontFamily.Serif)
                                    val color = entry.color
                                    if (entry.meaning != null) {
                                        Text(entry.words, style = MaterialTheme.typography.titleMedium)
                                        if (entry.meaning.isNotEmpty()) Text(
                                            entry.meaning,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else if (color == null) Text(
                                        entry.words.ifEmpty { "Saved place" },
                                        style = serif, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                    ) else Text(
                                        buildAnnotatedString {
                                            val wash = Color(colors[color.coerceIn(colors.indices)])
                                            withStyle(SpanStyle(background = wash)) {
                                                append(entry.words)
                                            }
                                        },
                                        style = serif,
                                    )
                                    entry.note?.let {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontStyle = FontStyle.Italic,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // kept while the island folds away, when there is nothing to suggest any more
            var offered by remember { mutableStateOf(suggestions) }
            if (suggestions.isNotEmpty()) offered = suggestions
            // unfolds from under the field, over where the pills were, as the library's do
            androidx.compose.animation.AnimatedVisibility(
                visible = offering,
                enter = expandVertically(tween(280), expandFrom = Alignment.Top) +
                        fadeIn(tween(280)),
                exit = shrinkVertically(tween(240), shrinkTowards = Alignment.Top) +
                        fadeOut(tween(200)),
                modifier = Modifier
                    .padding(start = 12.dp, top = top - PILLS_HEIGHT, end = 12.dp, bottom = bottom)
                    .imePadding(),
            ) {
                // picking one narrows the list to it
                SearchSuggestions(offered, query, onPick = { picked ->
                    focusManager.clearFocus()
                    search = when (picked) {
                        is Suggestion.OfBook -> picked.shelved.book.title
                        is Suggestion.OfAuthor -> picked.name
                        is Suggestion.OfSeries -> picked.name
                    }
                })
            }
        }
    }

    val entry = looked?.firstOrNull { it.words == opened }
    val word = entry?.word
    val book = word?.let { byHash[it.bookHash] }
    DaySheet(
        day = openedDay,
        log = log,
        canOpen = { name -> looked?.any { it.words == name } == true },
        onWord = {
            openedDay = null
            opened = it
        },
        onDismiss = { openedDay = null },
    )

    // makes way for the dictionaries while the word is looked up again
    WordSheet(
        word = word.takeIf { !lookingUp },
        language = book?.language.orEmpty(),
        bookTitle = book?.title ?: "Not in your library",
        log = log,
        onFind = if (entry == null || book == null) null else {
            {
                opened = null
                onOpen(entry.route(book.uri))
            }
        },
        onKnown = journal::markKnown,
        onReset = journal::restart,
        onDelete = {
            opened = null
            if (entry != null) remove(entry, entry.what)
        },
        onDismiss = { if (!lookingUp) opened = null },
        onLookUp = { lookingUp = true },
        onAside = journal::putAside,
        tricky = word?.word in tricky,
    )

    if (word != null) ReaderDictionaryPopup(
        visible = lookingUp,
        word = word.word,
        language = book?.language.orEmpty(),
        onDismiss = { lookingUp = false },
        onKeep = {
            journal.setMeaning(word, it)
            lookingUp = false
        },
    )

    ReviewSheet(
        visible = journal.reviewing,
        sitting = journal.session,
        words = words.orEmpty(),
        language = { byHash[it.bookHash]?.language.orEmpty() },
        onAnswer = journal::answer,
        onFind = { word ->
            byHash[word.bookHash]?.let { book ->
                {
                    journal.closeReview()
                    onOpen(
                        FoliumAppScreen.Reader(
                            book.uri, word.chapterIndex, word.chapterProgress,
                            find = word.word, sentence = word.sentence,
                        )
                    )
                }
            }
        },
        onDismiss = journal::closeReview,
        onMore = { journal.review(practice = false) },
        onUndo = if (journal.canUndo) journal::undo else null,
    )
}

@Composable
private fun BookHeading(
    book: Book, modifier: Modifier = Modifier, onExport: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Cover(book, Modifier.size(width = 36.dp, height = 54.dp))
        Column(Modifier.weight(1f)) {
            Text(
                book.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            book.author?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onExport != null) BouncyToolbarButton(
            Ph.ArrowSquareOut, "Export the highlights of ${book.title}", onExport, compact = true,
        )
    }
}

private fun count(many: Int, what: String) = if (many == 1) "1 $what" else "$many ${what}s"

private fun Bookmark.saved(journal: JournalViewModel) = Saved(
    key = id, bookHash = bookHash, chapter = chapterIndex, createdAt = createdAt, words = snippet,
    what = "Bookmark",
    route = { FoliumAppScreen.Reader(it, chapterIndex, chapterProgress) },
    delete = { journal.delete(this) },
    restore = { journal.restore(this) },
)

private fun SavedWord.saved(journal: JournalViewModel) = Saved(
    key = word, bookHash = bookHash, chapter = chapterIndex, createdAt = lookedAt, words = word,
    note = sentence.ifEmpty { null },
    meaning = meaning.lines().filterNot(::isSound).joinToString("\n").trim(), what = "Word", word = this,
    route = {
        FoliumAppScreen.Reader(
            it, chapterIndex, chapterProgress, find = word, sentence = sentence,
        )
    },
    delete = { journal.delete(this) },
    restore = { journal.restore(this) },
)

private fun Highlight.saved(journal: JournalViewModel) = Saved(
    key = id, bookHash = bookHash, chapter = chapterIndex, createdAt = createdAt, words = text,
    note = note, color = color, what = "Highlight",
    route = { FoliumAppScreen.Reader(it, chapterIndex, highlight = id) },
    delete = { journal.delete(this) },
    restore = { journal.restore(this) },
)
