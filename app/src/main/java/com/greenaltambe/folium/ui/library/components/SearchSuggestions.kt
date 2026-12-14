package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.theme.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.Suggestion
import com.greenaltambe.folium.ui.library.matchedIn
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/** What the search might mean, on an island of its own under the field. */
@Composable
internal fun SearchSuggestions(
    suggestions: List<Suggestion>,
    query: String, // what they answer, marked in them
    onPick: (Suggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .animateContentSize(tween(240)) // grows and shrinks as the matches change
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp)
        ) {
            suggestions.forEach { suggestion ->
                when (suggestion) {
                    is Suggestion.OfBook -> suggestion.shelved.book.let { book ->
                        SuggestionRow(book.title, book.author, query, { onPick(suggestion) }) {
                            Cover(book, Modifier.size(width = 32.dp, height = 48.dp))
                        }
                    }
                    is Suggestion.OfSeries -> SuggestionRow(
                        suggestion.name, "Series, ${books(suggestion.count)}", query,
                        { onPick(suggestion) },
                    ) { Icon(Ph.Bookmarks, contentDescription = null) }
                    is Suggestion.OfAuthor -> SuggestionRow(
                        suggestion.name, "Author, ${books(suggestion.count)}", query,
                        { onPick(suggestion) },
                    ) { Icon(Ph.User, contentDescription = null) }
                }
            }
        }
    }
}

private fun books(count: Int) = if (count == 1) "1 book" else "$count books"

// the letters that were asked for, bold and in the app's colour
@Composable
private fun marked(text: String, query: String): AnnotatedString {
    val accent = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        append(text)
        matchedIn(text, query).forEach {
            addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), it.first, it.last + 1)
        }
    }
}

@Composable
private fun SuggestionRow(
    title: String,
    detail: String?,
    query: String,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Box(Modifier.size(width = 32.dp, height = 48.dp), contentAlignment = Alignment.Center) {
            picture()
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = marked(title, query),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) Text(
                text = marked(detail, query),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
