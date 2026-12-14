package com.greenaltambe.folium.ui.library.components

import androidx.compose.ui.semantics.selected
import com.greenaltambe.folium.ui.library.numberedByHand
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.DragList
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import com.greenaltambe.folium.ui.theme.togetherWith
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import com.greenaltambe.folium.ui.reader.components.SheetSearchField
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.library.matchRank
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.activity.compose.BackHandler
import com.greenaltambe.folium.ui.library.usualSpelling
import com.greenaltambe.folium.ui.library.looseName
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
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
import com.greenaltambe.folium.ui.reader.components.ReaderSheet

// how the books picked are to be numbered
private enum class Numbering { TITLES, GIVEN, MANUAL, NONE }

/** Puts [books] in a series: first which one, then how they are numbered in it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SeriesSheet(
    books: List<ShelvedBook>?,
    library: List<ShelvedBook>,
    onSave: (List<ShelvedBook>, String, Double?, Boolean, Map<String, Double>) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(books) }
    if (!books.isNullOrEmpty()) last = books
    val shown = last?.takeIf { it.isNotEmpty() } ?: return
    val open = !books.isNullOrEmpty()

    // a fresh start each time it opens, and nothing changed while it slides away
    var times by remember { mutableIntStateOf(0) }
    LaunchedEffect(open) { if (open) times++ }
    var query by remember(times) { mutableStateOf("") }
    var chosen by remember(times) { mutableStateOf<String?>(null) } // null while choosing
    val name = chosen.orEmpty()
    val series = remember(library) {
        library.filter { it.series != null }.groupBy { looseName(it.series!!) }.values
            .map { theirs -> usualSpelling(theirs.map { it.series!! }) to theirs.size }
            .sortedBy { it.first.lowercase() }
    }
    // until one is typed, the number follows the series: what the book has or says, else the
    // first place free in it
    var typed by remember(times, chosen) { mutableStateOf<String?>(null) }
    fun inIt(book: ShelvedBook) = book.series?.let(::looseName) == looseName(name)
    val there = library.filter { other ->
        inIt(other) && shown.none { it.book.uri == other.book.uri }
    }.mapNotNull { it.seriesIndex }
    val own = shown.singleOrNull()?.let { only ->
        only.seriesIndex.takeIf { inIt(only) } ?: volumeIn(only.book.title)
    }
    val number = typed ?: volume(own ?: firstFree(there))
    val titled = shown.size > 1 && shown.all { volumeIn(it.book.title) != null }
    // a book already in this series without a number stays that way unless changed
    val bare = shown.all { inIt(it) && it.seriesIndex == null }
    var mode by remember(times, chosen) {
        mutableStateOf(
            when {
                bare -> Numbering.NONE
                titled -> Numbering.TITLES
                else -> Numbering.GIVEN
            }
        )
    }
    // one book has nothing to be put in order with
    val modes = Numbering.entries.filter {
        (it != Numbering.TITLES || titled) && (it != Numbering.MANUAL || shown.size > 1)
    }
    val fromTitles = mode == Numbering.TITLES
    val manual = mode == Numbering.MANUAL
    // by hand begins from the numbers they have, or else say in their titles
    var order by remember(times, chosen) {
        mutableStateOf(
            shown.sortedWith(
                compareBy<ShelvedBook> {
                    it.seriesIndex ?: volumeIn(it.book.title) ?: Double.MAX_VALUE
                }.thenBy { it.book.title.lowercase() }
            ).map { it.book.uri }
        )
    }
    val books = if (manual) order.mapNotNull { uri -> shown.find { it.book.uri == uri } } else shown
    // those standing between two volumes: to begin with, the ones numbered that way already
    var extras by remember(times, chosen) {
        mutableStateOf(
            shown.filter { it.seriesIndex?.let { at -> at % 1.0 != 0.0 } == true }
                .map { it.book.uri }.toSet()
        )
    }
    val typedStart = number.replace(',', '.').toDoubleOrNull()
    val start = when (mode) {
        Numbering.GIVEN -> typedStart
        Numbering.MANUAL -> typedStart ?: 1.0
        else -> null
    }
    val byHand = if (!manual) emptyMap() else books.map { it.book.uri }.zip(
        numberedByHand(
            books.map { it.seriesIndex to (it.book.uri in extras) }, start ?: 1.0,
        )
    ).toMap()
    val what = shown.singleOrNull()?.book?.title ?: "${shown.size} books"

    ReaderSheet(
        visible = open,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        header = {
            if (chosen != null) {
                IconButton(onClick = { chosen = null }) {
                    Icon(Ph.ArrowLeft, contentDescription = "Choose another series")
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    text = chosen ?: "Add to series",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = what,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        BackHandler(enabled = chosen != null) { chosen = null }
        AnimatedContent(
            targetState = chosen == null,
            transitionSpec = { fadeIn(tween(220, 60)) togetherWith fadeOut(tween(120)) },
            label = "page",
        ) { choosing ->
            Column(Modifier.fillMaxSize()) {
                if (choosing) {
                    SheetSearchField(query, { query = it }, "Find or name a series")
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    ) {
                        val typedName = query.trim()
                        if (typedName.isNotEmpty() && series.none { looseName(it.first) == looseName(typedName) }) {
                            RowGroup {
                                ActionRow("New series", Ph.Plus, typedName, Ph.CaretRight) { chosen = typedName }
                            }
                        }
                        val matching = series.filter { typedName.isEmpty() || matchRank(it.first, typedName) != null }
                        if (matching.isNotEmpty()) RowGroup("Your series") {
                            matching.forEach { (existing, count) ->
                                val current = shown.all { it.series?.let(::looseName) == looseName(existing) }
                                val books = if (count == 1) "1 book" else "$count books"
                                ActionRow(
                                    existing,
                                    Ph.Books,
                                    if (current) "$books · current" else books,
                                    if (current) Ph.Check else Ph.CaretRight,
                                ) { chosen = existing }
                            }
                        } else if (typedName.isEmpty()) {
                            Text(
                                "Type a name above to start your first series.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                        if (shown.any { it.series != null }) RowGroup {
                            ActionRow("Take out of series", Ph.Minus) {
                                onSave(shown, "", null, false, emptyMap())
                                onDismiss()
                            }
                        }
                    }
                    return@Column
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    SlidingTabs(
                        titles = modes.map {
                            when (it) {
                                Numbering.TITLES -> "Titles"
                                Numbering.GIVEN -> if (shown.size == 1) "Numbered" else "In order"
                                Numbering.MANUAL -> "Manual"
                                Numbering.NONE -> "No number"
                            }
                        },
                        selected = modes.indexOf(mode),
                        onSelected = { mode = modes[it] },
                    )
                    if (mode == Numbering.GIVEN || manual) RowGroup(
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
                                Icon(Ph.Minus, contentDescription = "One lower")
                            }
                            Field(
                                number, { typed = it }, "None",
                                label = "Number in the series",
                                keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                align = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalIconButton({ step(1) }, shapes = IconButtonDefaults.shapes()) {
                                Icon(Ph.Plus, contentDescription = "One higher")
                            }
                        }
                    }
                    // what Save will do, book by book; by hand, the list is also where it is done
                    if (manual) RowGroup("Drag into order · ½ for an extra in between") {
                        DragList(
                            items = books.map { it.book.uri to it.book.title },
                            onOrder = { order = it },
                            detail = { uri -> byHand[uri]?.let { "Book ${volume(it)}" } },
                            handleFirst = true,
                            trailing = { uri ->
                                val extra = uri in extras
                                BouncyChip(
                                    onClick = { extras = if (extra) extras - uri else extras + uri },
                                    selected = extra,
                                    minHeight = 40.dp,
                                    horizontalPadding = 14.dp,
                                    modifier = Modifier.padding(end = 8.dp).semantics {
                                        contentDescription = "An extra, between two volumes"
                                        selected = extra
                                    },
                                ) { Text("½", style = MaterialTheme.typography.titleMedium) }
                            },
                        )
                    } else RowGroup("Result") {
                        seriesFor(shown, name, start, fromTitles)
                            .sortedBy { it.third ?: Double.MAX_VALUE }
                            .forEach { (shelved, _, at) ->
                                Text(
                                    text = (at?.let { "${volume(it)}  ·  " } ?: "") + shelved.book.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                    }
                }
                // stays in reach whatever is scrolled
                Button(
                    onClick = {
                        onSave(books, name, start, fromTitles, byHand)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .heightIn(min = 56.dp),
                ) {
                    Text("Save", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

// plain inside its card, which gives it its shape
@Composable
internal fun Field(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    label: String, // said aloud: the card's title is all that shows
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    align: TextAlign = TextAlign.Start,
    lines: Int = 1, // more for what may be long
) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = lines == 1,
        maxLines = lines,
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
