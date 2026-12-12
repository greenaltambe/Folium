package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.folium.data.parser.SearchScope
import com.greenaltambe.folium.data.parser.SearchOptions
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.LinearProgressIndicator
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

/** Searches the whole book. The query and results stay until the book is closed. */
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
    val focusManager = LocalFocusManager.current
    // a new search starts from the top
    val search = state.query to state.options
    var listed by remember { mutableStateOf(search) }
    LaunchedEffect(search) {
        if (search != listed) listState.scrollToItem(0)
        listed = search
    }
    val finished = state.query.isNotEmpty() && !state.isSearching && !state.invalidPattern

    ReaderPage(
        visible = visible,
        title = if (finished) "Results: %,d".format(state.total) else "Search",
        onDismiss = onDismiss,
    ) {
        // opening with nothing typed goes straight to the keyboard
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { if (state.query.isEmpty()) runCatching { focus.requestFocus() } }
        SheetSearchField(
            query = state.query,
            onQueryChange = onQueryChange,
            placeholder = "Word or phrase",
            modifier = Modifier.focusRequester(focus),
            onSubmit = onSubmit,
        )
        OptionChips(state.options, onOptionsChange)

        when {
            state.invalidPattern -> SavedEmpty(
                icon = Icons.Default.SearchOff,
                title = "Not a valid expression",
                hint = "Check the brackets and symbols, or turn off Regex",
            )

            state.query.isEmpty() ->
                if (history.isEmpty()) {
                    SavedEmpty(Icons.Default.Search, "Search the whole book")
                } else {
                    RecentSearches(history, onQueryChange, onClearHistory)
                }

            state.isSearching -> LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
            )

            state.results.isEmpty() -> SavedEmpty(
                icon = Icons.Default.SearchOff,
                title = "Nothing found",
                hint = when (state.options.scope) {
                    SearchScope.ALL -> "No match for “${state.query.trim()}”"
                    SearchScope.READ -> "Not in the part you have read"
                    SearchScope.UNREAD -> "Not in the part still to read"
                },
            )

            else -> {
                // a see-through wash of the accent; the text keeps its own colour
                val mark = SpanStyle(
                    fontWeight = FontWeight.Bold,
                    background = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                )
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        state.results,
                        key = { _, it -> "${it.chapterIndex}:${it.start}" },
                    ) { index, result ->
                        SavedCard(
                            onClick = {
                                focusManager.clearFocus()
                                onSelected(result)
                            },
                        ) {
                            Text(
                                text = snippet(index + 1, result, mark),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Row {
                                Text(
                                    text = "%.1f%%".format(result.bookFraction * 100),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(
                                    text = chapterTitle(result.chapterIndex),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
            }
        }
    }
}

// where to look (one of three), then how to match (any of three), in the app's own controls
@Composable
private fun OptionChips(options: SearchOptions, onChange: (SearchOptions) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    ) {
        SlidingTabs(
            titles = listOf("Whole book", "Read", "Unread"), // the order of SearchScope
            selected = options.scope.ordinal,
            onSelected = { onChange(options.copy(scope = SearchScope.entries[it])) },
        )

        val toggles = listOf(
            Triple("Match case", options.matchCase, options.copy(matchCase = !options.matchCase)),
            Triple("Whole word", options.wholeWord, options.copy(wholeWord = !options.wholeWord)),
            Triple("Regex", options.regex, options.copy(regex = !options.regex)),
        )
        // three equal buttons that fill with the accent and change shape when on
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            toggles.forEach { (label, selected, changed) ->
                BouncyChip(
                    selected = selected,
                    onClick = { onChange(changed) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    horizontalPadding = 4.dp,
                ) {
                    Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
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
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClear) { Text("Clear") }
            }
        }
        items(history) { past ->
            SavedCard(onClick = { onPicked(past) }) {
                Text(text = past, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

// "3. …the words around the match…", without the half words left at either end by the cut
private fun snippet(number: Int, result: SearchResult, mark: SpanStyle) = buildAnnotatedString {
    append("$number. ")
    if (result.before.isNotEmpty()) append("…")
    append(result.before.substringAfter(' ', result.before))
    withStyle(mark) { append(result.match) }
    append(result.after.substringBeforeLast(' ', result.after))
    if (result.after.isNotEmpty()) append("…")
}

internal const val MAX_SEARCH_RESULTS = 5_000
