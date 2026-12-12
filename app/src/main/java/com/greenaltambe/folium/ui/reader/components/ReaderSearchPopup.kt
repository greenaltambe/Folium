package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.parser.SearchResult

/** What the search popup shows. */
data class SearchUiState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
)

/** Searches the whole book. The query and results stay until the book is closed. */
@Composable
internal fun ReaderSearchPopup(
    visible: Boolean,
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    chapterTitle: (Int) -> String,
    onSelected: (SearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept outside the popup so reopening it returns to the same place in the results
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    // a new query starts from the top
    var listedQuery by remember { mutableStateOf(state.query) }
    LaunchedEffect(state.query) {
        if (state.query != listedQuery) listState.scrollToItem(0)
        listedQuery = state.query
    }

    ReaderPopup(
        visible = visible,
        originX = 0.6f,
        onDismiss = onDismiss,
        maxHeight = Dp.Unspecified,
    ) {
        val tooShort = state.query.trim().length < 2
        Column(modifier = Modifier.animatedCardSize()) {
            SavedHeader("Search", if (tooShort || state.isSearching) 0 else state.results.size)

            // opening with nothing typed goes straight to the keyboard
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { if (state.query.isEmpty()) focus.requestFocus() }
            TextField(
                value = state.query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Word or phrase") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (state.query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )

            when {
                tooShort -> SavedEmpty("Type at least two letters to search the whole book.")
                state.isSearching -> LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                )
                state.results.isEmpty() -> SavedEmpty("Nothing found for “${state.query.trim()}”.")
                else -> {
                    if (state.results.size >= MAX_SEARCH_RESULTS) {
                        SavedEmpty("Showing the first $MAX_SEARCH_RESULTS. Type more to narrow it down.")
                    }
                    val mark = SpanStyle(
                        fontWeight = FontWeight.Bold,
                        background = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    )
                    SavedList(
                        items = state.results,
                        key = { "${it.chapterIndex}:${it.ordinal}" },
                        chapterTitle = { chapterTitle(it.chapterIndex) },
                        state = listState,
                    ) { result ->
                        SavedCard(
                            onClick = {
                                focusManager.clearFocus()
                                onSelected(result)
                            },
                        ) {
                            Text(
                                text = snippet(result, mark),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

// the text around a match, without the half words left at either end by the cut
private fun snippet(result: SearchResult, mark: SpanStyle) = buildAnnotatedString {
    val before = result.before.substringAfter(' ', result.before)
    val after = result.after.substringBeforeLast(' ', result.after)
    if (result.before.isNotEmpty()) append("…")
    append(before)
    withStyle(mark) { append(result.match) }
    append(after)
    if (result.after.isNotEmpty()) append("…")
}

internal const val MAX_SEARCH_RESULTS = 200
