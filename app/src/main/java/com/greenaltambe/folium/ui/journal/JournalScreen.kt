package com.greenaltambe.folium.ui.journal

import com.greenaltambe.folium.ui.library.components.PILLS_HEIGHT
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.height
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import android.view.accessibility.AccessibilityManager
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import com.greenaltambe.folium.ui.library.components.SearchInput
import com.greenaltambe.folium.ui.library.components.Island
import com.greenaltambe.folium.ui.library.components.CountPill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import com.greenaltambe.folium.ui.library.components.ReportScroll
import com.greenaltambe.folium.ui.library.components.TitleIsland
import com.greenaltambe.folium.ui.navigation.FoliumAppScreen
import com.greenaltambe.folium.ui.reader.components.SavedEmpty
import com.greenaltambe.folium.ui.reader.components.SavedRow
import com.greenaltambe.folium.data.parser.normalizeForSearch
import kotlinx.coroutines.launch

/** A bookmark or a highlight, as the list sees either. */
private class Saved(
    val key: Long,
    val bookHash: String,
    val chapter: Int,
    val createdAt: Long,
    val words: String,
    val note: String? = null,
    val color: Int? = null, // of a highlight
    val route: (uri: String) -> FoliumAppScreen.Reader,
    val delete: () -> Unit,
    val restore: () -> Unit,
)

private enum class Kind(val label: String, val icon: ImageVector) {
    BOOKMARKS("Bookmarks", Ph.BookmarkSimple),
    HIGHLIGHTS("Highlights", Ph.Highlighter),
    NOTES("Notes", Ph.ListBullets),
}

private class BookEntries(val book: Book, val entries: List<Saved>)

/** Every book's saved places. [books] is null while the library is being read. */
@Composable
fun JournalScreen(
    books: List<ShelvedBook>?,
    onOpen: (FoliumAppScreen.Reader) -> Unit,
    navigationBar: @Composable () -> Unit,
    journal: JournalViewModel = viewModel(factory = JournalViewModel.Factory),
) {
    val bookmarks by journal.bookmarks.collectAsStateWithLifecycle()
    val highlights by journal.highlights.collectAsStateWithLifecycle()
    val colors by journal.colors.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(Kind.BOOKMARKS) }
    var search by rememberSaveable { mutableStateOf<String?>(null) } // null while not searching
    val query = search.orEmpty()
    val told = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val marks = bookmarks?.map { it.saved(journal) }
    val passages = highlights?.map { it.saved(journal) }
    val saved = when (kind) {
        Kind.BOOKMARKS -> marks
        Kind.HIGHLIGHTS -> passages
        Kind.NOTES -> passages?.filter { it.note != null }
    }

    // books taken out of the library keep their places, unshown, until they are back
    val byHash = books.orEmpty().map { it.book }.associateBy { it.contentHash }
    val here = saved.orEmpty().filter { it.bookHash in byHash }
    val wanted = normalizeForSearch(query).trim()
    val shown = here.filter { entry ->
        val book = byHash.getValue(entry.bookHash)
        wanted.isEmpty() ||
                listOf(entry.words, entry.note.orEmpty(), book.title, book.author.orEmpty())
                    .any { normalizeForSearch(it).contains(wanted, ignoreCase = true) }
    }
    // the book last marked comes first; within one, places stand in reading order
    val groups = shown.groupBy { it.bookHash }
        .map { (hash, entries) -> BookEntries(byHash.getValue(hash), entries) }
        .sortedByDescending { group -> group.entries.maxOf { it.createdAt } }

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
    val list = rememberLazyListState()
    ReportScroll(list, scrolled)
    // another list starts at its top
    LaunchedEffect(kind) { list.scrollToItem(0) }
    BackHandler(search != null) { search = null }
    // the pills are out of the way while going down the list, back on the way up, as the
    // library's are. Not from under a finger that is exploring the screen, though
    val context = LocalContext.current
    var scrolledAway by remember { mutableStateOf(false) }
    LaunchedEffect(kind, search == null) { scrolledAway = false }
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

    Scaffold(
        modifier = Modifier.nestedScroll(scrolls),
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
                CompositionLocalProvider(LocalScrolled provides scrolled) {
                    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .zIndex(1f) // the pills slide away beneath it
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            if (search == null) {
                                TitleIsland("Journal", detail = count(groups.size, "book")) {
                                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                        Icon(Ph.BookmarksSimple, contentDescription = null)
                                    }
                                }
                                Island {
                                    BouncyToolbarButton(
                                        Ph.MagnifyingGlass, "Search", { search = "" },
                                        compact = true,
                                    )
                                }
                            } else Island(Modifier.fillMaxWidth()) {
                                BouncyToolbarButton(
                                    Ph.ArrowLeft, "Close search", { search = null }, compact = true,
                                )
                                val focus = remember { FocusRequester() }
                                LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
                                SearchInput(
                                    query = query,
                                    onQueryChange = { search = it },
                                    closing = false,
                                    hint = "Words, title or author",
                                    modifier = Modifier.weight(1f).focusRequester(focus),
                                )
                            }
                        }
                        // their room stays while they are away, so the list never jumps
                        Box(Modifier.fillMaxWidth().height(PILLS_HEIGHT)) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !scrolledAway,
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
                                    Kind.entries.forEach {
                                        CountPill(
                                            label = it.label,
                                            icon = it.icon,
                                            count = when (it) {
                                                Kind.BOOKMARKS -> marks.orEmpty()
                                                Kind.HIGHLIGHTS -> passages.orEmpty()
                                                Kind.NOTES -> passages.orEmpty()
                                                    .filter { entry -> entry.note != null }
                                            }.count { entry -> entry.bookHash in byHash },
                                            selected = kind == it,
                                            onClick = { kind = it },
                                        )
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
            val clear = Modifier.padding(top = top, bottom = bottom)
            when {
                saved == null || books == null -> Unit // a moment only
                here.isEmpty() -> Box(clear) {
                    when (kind) {
                        Kind.BOOKMARKS -> SavedEmpty(
                            Ph.BookmarkSimple, "No bookmarks yet",
                            "Tap the bookmark button while reading",
                        )
                        Kind.HIGHLIGHTS -> SavedEmpty(
                            Ph.Highlighter, "No highlights yet", "Long-press some text while reading",
                        )
                        Kind.NOTES -> SavedEmpty(
                            Ph.Highlighter, "No notes yet", "Tap a highlight to add one",
                        )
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
                    groups.forEach { group ->
                        val book = group.book
                        item(key = "book-$kind-${book.contentHash}") {
                            LaunchedEffect(book.uri) { journal.readChapters(book.uri) }
                            BookHeading(book, Modifier.animateItem())
                        }
                        items(group.entries, key = { "$kind-${it.key}" }) { entry ->
                            val what = if (entry.color == null) "Bookmark" else "Highlight"
                            SavedRow(
                                place = journal.chapterName(book.uri, entry.chapter),
                                createdAt = entry.createdAt,
                                onClick = { onOpen(entry.route(book.uri)) },
                                onDelete = { remove(entry, what) },
                                deleteLabel = "Delete ${what.lowercase()}",
                                modifier = Modifier.animateItem(),
                            ) {
                                val serif = MaterialTheme.typography.bodyLarge
                                    .copy(fontFamily = FontFamily.Serif)
                                val color = entry.color
                                if (color == null) Text(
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
    }
}

@Composable
private fun BookHeading(book: Book, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Cover(book, Modifier.size(width = 36.dp, height = 54.dp))
        Column {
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
    }
}

private fun count(many: Int, what: String) = if (many == 1) "1 $what" else "$many ${what}s"

private fun Bookmark.saved(journal: JournalViewModel) = Saved(
    key = id, bookHash = bookHash, chapter = chapterIndex, createdAt = createdAt, words = snippet,
    route = { FoliumAppScreen.Reader(it, chapterIndex, chapterProgress) },
    delete = { journal.delete(this) },
    restore = { journal.restore(this) },
)

private fun Highlight.saved(journal: JournalViewModel) = Saved(
    key = id, bookHash = bookHash, chapter = chapterIndex, createdAt = createdAt, words = text,
    note = note, color = color,
    route = { FoliumAppScreen.Reader(it, chapterIndex, highlight = id) },
    delete = { journal.delete(this) },
    restore = { journal.restore(this) },
)
