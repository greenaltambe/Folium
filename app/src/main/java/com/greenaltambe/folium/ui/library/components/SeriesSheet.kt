package com.greenaltambe.folium.ui.library.components

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.folium.ui.reader.components.RowGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.firstFree
import com.greenaltambe.folium.ui.library.seriesFor
import com.greenaltambe.folium.ui.library.volumeIn
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet

// how the books picked are to be numbered
private enum class Numbering { TITLES, GIVEN, NONE }

/** Puts [books] in a series, numbered in the order they were picked. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SeriesSheet(
    books: List<ShelvedBook>?,
    library: List<ShelvedBook>,
    onSave: (List<ShelvedBook>, String, Double?, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(books) }
    if (!books.isNullOrEmpty()) last = books
    val shown = last?.takeIf { it.isNotEmpty() } ?: return
    val open = !books.isNullOrEmpty()

    // starts from what the first of them has, each time the sheet opens
    var name by remember(open) { mutableStateOf(shown.first().series.orEmpty()) }
    val known = remember(library) { library.mapNotNull { it.series }.distinct().sorted() }
    // until one is typed, the number follows the series: what the book has or says, else the
    // first place free in it
    var typed by remember(open) { mutableStateOf<String?>(null) }
    val there = library.filter { other ->
        other.series.equals(name.trim(), ignoreCase = true) &&
                shown.none { it.book.uri == other.book.uri }
    }.mapNotNull { it.seriesIndex }
    val own = shown.singleOrNull()?.let { only ->
        only.seriesIndex.takeIf { only.series.equals(name.trim(), ignoreCase = true) }
            ?: volumeIn(only.book.title)
    }
    val number = typed ?: if (name.isBlank()) "" else volume(own ?: firstFree(there))
    val titled = shown.size > 1 && shown.all { volumeIn(it.book.title) != null }
    // a book already in the series without a number stays that way unless changed
    val bare = shown.all { it.series != null && it.seriesIndex == null }
    var mode by remember(open) {
        mutableStateOf(
            when {
                bare -> Numbering.NONE
                titled -> Numbering.TITLES
                else -> Numbering.GIVEN
            }
        )
    }
    val modes = Numbering.entries.filter { it != Numbering.TITLES || titled }
    val fromTitles = mode == Numbering.TITLES
    val start = number.replace(',', '.').toDoubleOrNull().takeIf { mode == Numbering.GIVEN }

    ReaderSheet(
        visible = open,
        onDismiss = onDismiss,
        heightFraction = 0.7f,
        header = {
            Column(
                Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text("Series", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = shown.singleOrNull()?.book?.title ?: "${shown.size} books",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            RowGroup("Name") {
                Field(name, { name = it }, "Not in a series", label = "Series name")
                // the ones already there, in one line that keeps its height while typing
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp) // taller with larger text
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                ) {
                    known.filter { it == name || it.contains(name.trim(), ignoreCase = true) }
                        .forEach {
                            BouncyChip(
                                onClick = { name = it },
                                selected = it == name,
                                minHeight = 40.dp,
                                horizontalPadding = 16.dp,
                            ) {
                                Text(it, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                }
            }
            SlidingTabs(
                titles = modes.map {
                    when (it) {
                        Numbering.TITLES -> "From titles"
                        Numbering.GIVEN -> if (shown.size == 1) "Numbered" else "In order"
                        Numbering.NONE -> "No number"
                    }
                },
                selected = modes.indexOf(mode),
                onSelected = { mode = modes[it] },
            )
            if (mode == Numbering.GIVEN) RowGroup(
                if (shown.size == 1) "Number" else "Number of the first one"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    fun step(by: Int) {
                        val now = number.replace(',', '.').toDoubleOrNull() ?: 0.0
                        typed = volume((now + by).coerceAtLeast(0.0))
                    }
                    FilledTonalIconButton({ step(-1) }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Default.Remove, contentDescription = "One lower")
                    }
                    Field(
                        number, { typed = it }, "None",
                        label = "Number in the series",
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        align = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton({ step(1) }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Default.Add, contentDescription = "One higher")
                    }
                }
            }
            // what Save will do, book by book
            if (shown.size > 1 && name.isNotBlank()) RowGroup("Result") {
                seriesFor(shown, name, start, fromTitles)
                    .sortedBy { it.third ?: Double.MAX_VALUE }
                    .forEach { (shelved, _, at) ->
                        Text(
                            text = (at?.let { "${volume(it)}  ·  " } ?: "") + shelved.book.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
            }
            Text(
                text = "Clear the name to take " +
                        (if (shown.size == 1) "this book" else "these books") +
                        " out of its series.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        // stays in reach whatever is scrolled
        BouncyChip(
            onClick = {
                onSave(shown, name, start, fromTitles)
                onDismiss()
            },
            selected = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text("Save", style = MaterialTheme.typography.titleSmall)
        }
    }
}

// plain inside its card, which gives it its shape
@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    label: String, // said aloud: the card's title is all that shows
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    align: TextAlign = TextAlign.Start,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(hint, textAlign = align, modifier = Modifier.fillMaxWidth()) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = align),
        keyboardOptions = keyboard,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
    )
}

/** A volume's number as it is written: 2, or 2.5. */
internal fun volume(index: Double): String =
    if (index % 1.0 == 0.0) index.toLong().toString() else index.toString()
