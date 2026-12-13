package com.greenaltambe.folium.ui.reader.components

import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material3.Surface
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.folium.data.parser.SearchScope
import com.greenaltambe.folium.data.parser.SearchOptions
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.parser.SearchResult

/** What the search page shows. */
data class SearchUiState(
    val query: String = "",
    val options: SearchOptions = SearchOptions(),
    val results: List<SearchResult> = emptyList(),
    val total: Int = 0, // every match, including any beyond the listed ones
    val isSearching: Boolean = false,
    val invalidPattern: Boolean = false,
)

// what fills the page above the search box
private enum class Phase { START, INVALID, SEARCHING, NOTHING, RESULTS }

private fun phaseOf(state: SearchUiState) = when {
    state.invalidPattern -> Phase.INVALID
    state.query.isEmpty() -> Phase.START
    state.isSearching -> Phase.SEARCHING
    state.results.isEmpty() -> Phase.NOTHING
    else -> Phase.RESULTS
}

/**
 * Searches the whole book. The search box and its options sit at the bottom, within reach of a
 * thumb. The query and results stay until the book is closed.
 */
@Composable
internal fun ReaderSearchPopup(
    visible: Boolean,
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onOptionsChange: (SearchOptions) -> Unit,
    history: List<String>,
    onSubmit: () -> Unit,
    onClearHistory: () -> Unit,
    chapterTitle: (Int) -> String,
    onSelected: (SearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept outside the page so reopening it returns to the same place in the results
    val listState = rememberLazyListState()
    var showOptions by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // a new search starts from the top
    val search = state.query to state.options
    var listed by remember { mutableStateOf(search) }
    LaunchedEffect(search) {
        if (search != listed) listState.scrollToItem(0)
        listed = search
    }
    // scrolling through the results puts the keyboard away
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) focusManager.clearFocus()
    }
    val phase = phaseOf(state)

    ReaderPage(
        visible = visible,
        title = if (phase == Phase.RESULTS || phase == Phase.NOTHING) {
            "Results: %,d".format(state.total)
        } else "Search",
        onDismiss = onDismiss,
    ) {
        AnimatedContent(
            targetState = state,
            contentKey = ::phaseOf,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f)) togetherWith
                        fadeOut(tween(90))
            },
            label = "results",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { shown ->
            Column(modifier = Modifier.fillMaxSize()) {
                when (phaseOf(shown)) {
                    Phase.INVALID -> SavedEmpty(
                        icon = Icons.Default.SearchOff,
                        title = "Not a valid expression",
                        hint = "Check the brackets and symbols, or turn off Regex",
                    )

                    Phase.START ->
                        if (history.isEmpty()) {
                            SavedEmpty(Icons.Default.Search, "Search the whole book")
                        } else {
                            RecentSearches(history, onQueryChange, onClearHistory)
                        }

                    Phase.SEARCHING -> Searching()

                    Phase.NOTHING -> SavedEmpty(
                        icon = Icons.Default.SearchOff,
                        title = "Nothing found",
                        hint = when (shown.options.scope) {
                            SearchScope.ALL -> "No match for “${shown.query.trim()}”"
                            SearchScope.READ -> "Not in the part you have read"
                            SearchScope.UNREAD -> "Not in the part still to read"
                        },
                    )

                    Phase.RESULTS -> Results(shown, listState, chapterTitle) { result ->
                        focusManager.clearFocus()
                        onSelected(result)
                    }
                }
            }
        }

        SearchBar(
            state = state,
            showOptions = showOptions,
            onToggleOptions = { showOptions = !showOptions },
            onQueryChange = onQueryChange,
            onOptionsChange = onOptionsChange,
            onSubmit = onSubmit,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchBar(
    state: SearchUiState,
    showOptions: Boolean,
    onToggleOptions: () -> Unit,
    onQueryChange: (String) -> Unit,
    onOptionsChange: (SearchOptions) -> Unit,
    onSubmit: () -> Unit,
) {
    // opening with nothing typed goes straight to the keyboard
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (state.query.isEmpty()) runCatching { focus.requestFocus() } }
    val changed = state.options != SearchOptions()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(modifier = Modifier.padding(top = 12.dp)) {
            AnimatedVisibility(
                visible = showOptions,
                enter = expandVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Options(state.options, onOptionsChange)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                SheetSearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    placeholder = "Word or phrase",
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                    onSubmit = onSubmit,
                )
                // the dot shows that an option is on, even while they are folded away
                BadgedBox(
                    badge = { if (changed) Badge() },
                    modifier = Modifier.padding(end = 16.dp, bottom = 8.dp),
                ) {
                    FilledTonalIconToggleButton(
                        checked = showOptions,
                        onCheckedChange = { onToggleOptions() },
                        shapes = IconButtonDefaults.toggleableShapes(),
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "Search options")
                    }
                }
            }
        }
    }
}

// where to look (one of three), then how to match (any of three)
@Composable
private fun Options(options: SearchOptions, onChange: (SearchOptions) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        SlidingTabs(
            titles = listOf("All", "Read", "Unread"), // the order of SearchScope
            icons = listOf(
                Icons.AutoMirrored.Filled.MenuBook,
                Icons.Default.History,
                Icons.AutoMirrored.Filled.ArrowForward,
            ),
            selected = options.scope.ordinal,
            onSelected = { onChange(options.copy(scope = SearchScope.entries[it])) },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Toggle(Icons.Default.TextFields, "Match case", options.matchCase) {
                onChange(options.copy(matchCase = !options.matchCase))
            }
            Toggle(Icons.Default.Abc, "Whole word", options.wholeWord) {
                onChange(options.copy(wholeWord = !options.wholeWord))
            }
            Toggle(Icons.Default.Code, "Regex", options.regex) {
                onChange(options.copy(regex = !options.regex))
            }
        }
    }
}

@Composable
private fun RowScope.Toggle(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    BouncyChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.weight(1f),
        horizontalPadding = 2.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Searching() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        LoadingIndicator(modifier = Modifier.size(64.dp))
    }
}

// matches under the name of their chapter, which stays at the top while scrolling through it
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Results(
    state: SearchUiState,
    listState: LazyListState,
    chapterTitle: (Int) -> String,
    onSelected: (SearchResult) -> Unit,
) {
    // numbered through the whole list, then split by chapter
    val chapters = remember(state.results) {
        state.results.withIndex().groupBy { it.value.chapterIndex }
    }
    // a see-through wash of the accent; the text keeps its own colour
    val mark = SpanStyle(
        fontWeight = FontWeight.Bold,
        background = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
    )
    val scope = rememberCoroutineScope()
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 8 } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            chapters.forEach { (chapter, matches) ->
                stickyHeader(key = "chapter-$chapter") {
                    ChapterHeader(chapterTitle(chapter), matches.size)
                }
                items(matches, key = { "${it.value.chapterIndex}:${it.value.start}" }) { (index, result) ->
                    Box(modifier = Modifier.animateItem()) {
                        SavedCard(onClick = { onSelected(result) }) {
                            Text(
                                text = snippet(result, mark),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "%,d  ·  %.1f%%".format(index + 1, result.bookFraction * 100),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (state.total > state.results.size) {
                item {
                    Text(
                        text = "Only the first %,d are listed.".format(state.results.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // a long list gets a quick way back
        AnimatedVisibility(
            visible = scrolled,
            enter = scaleIn(spring(Spring.DampingRatioNoBouncy)) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            FloatingActionButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Back to the first result")
            }
        }
    }
}

@Composable
private fun ChapterHeader(title: String, count: Int) {
    // solid, so the matches pass underneath
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
        }
    }
}

// earlier searches, newest first; tap one to run it again
@Composable
private fun RecentSearches(history: List<String>, onPicked: (String) -> Unit, onClear: () -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, top = 8.dp),
            ) {
                Text(
                    text = "Recent searches",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClear) { Text("Clear") }
            }
        }
        items(history, key = { it }) { past ->
            Box(modifier = Modifier.animateItem()) {
                SavedCard(onClick = { onPicked(past) }) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(text = past, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

// "…the words around the match…", without the half words left at either end by the cut
private fun snippet(result: SearchResult, mark: SpanStyle) = buildAnnotatedString {
    if (result.before.isNotEmpty()) append("…")
    append(result.before.substringAfter(' ', result.before))
    withStyle(mark) { append(result.match) }
    append(result.after.substringBeforeLast(' ', result.after))
    if (result.after.isNotEmpty()) append("…")
}

internal const val MAX_SEARCH_RESULTS = 5_000
