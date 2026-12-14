package com.greenaltambe.folium.ui.journal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.Stage
import com.greenaltambe.folium.data.dictionary.dayAfter
import com.greenaltambe.folium.data.dictionary.daysToNext
import com.greenaltambe.folium.data.dictionary.stage
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.components.CountPill
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * The words' own page: what there is to do said large, the week's reviews, the next words side by
 * side, and then all of them.
 */

private const val STEPS = 5 // of a word's strength

private val SIDE = 16.dp

// how far a word has come, of STEPS; any answered one shows at least a step
private fun steps(word: SavedWord) =
    if (stage(word) == Stage.NEW) 0 else word.box.coerceIn(1, STEPS)

private fun comes(word: SavedWord, now: Long) = when (val days = daysToNext(listOf(word), now)) {
    null -> if (word.asideAt > 0) "Set aside" else "Due now"
    1 -> "Next: tomorrow"
    else -> "Next: in $days days"
}

@Composable
private fun edge() = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

@Composable
internal fun WordsHeadline(due: Int, learning: Boolean, onReview: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().padding(start = SIDE, top = 16.dp, end = SIDE),
    ) {
        Text(
            when (due) {
                0 -> "All caught\nup for now"
                1 -> "1 word is\nwaiting for you"
                else -> "$due words are\nwaiting for you"
            },
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        // with only translations saved there is nothing to go over
        if (learning) BouncyChip(
            onClick = onReview,
            selected = due > 0,
            restColor = MaterialTheme.colorScheme.surface,
            border = if (due > 0) null else edge(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (due > 0) "Review" else "Practise anyway")
        }
    }
}

/** The last seven days, ticked where there was a review. */
@Composable
internal fun WordsWeek(reviewed: List<Long>, streak: Int, now: Long, onDay: (Long) -> Unit) {
    val days = reviewed.mapTo(mutableSetOf()) { dayAfter(it, 0) }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = SIDE),
    ) {
        SectionTitle("This week", if (streak > 0) "$streak-day streak" else null)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (6 downTo 0).forEach { back ->
                val day = dayAfter(now, -back)
                val done = day in days
                val today = back == 0
                val said = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(day)) +
                        if (done) ", reviewed" else ", not reviewed"
                Surface(
                    onClick = { onDay(day) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (today) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    else null,
                    modifier = Modifier.weight(1f).semantics { contentDescription = said },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        // the day is said as a whole above
                        modifier = Modifier
                            .clearAndSetSemantics {}
                            .padding(top = 10.dp, bottom = 6.dp),
                    ) {
                        Text(
                            SimpleDateFormat("EEE", Locale.getDefault()).format(Date(day)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            SimpleDateFormat("d", Locale.getDefault()).format(Date(day)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (done) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface
                                ),
                        ) {
                            if (done) Icon(
                                Ph.Check, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SectionTitle(title: String, detail: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (detail != null) Text(
            detail,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The words to come next, side by side, each under the cover of its book. */
@Composable
internal fun NextWords(
    title: String,
    words: List<SavedWord>,
    book: (SavedWord) -> Book?,
    meaning: (SavedWord) -> String,
    onOpen: (SavedWord) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = SIDE)) { SectionTitle(title) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = SIDE),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(words, key = { it.word }) { word ->
                Surface(
                    onClick = { onOpen(word) },
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.width(220.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            book(word)?.let { Cover(it, Modifier.size(width = 36.dp, height = 54.dp)) }
                            Box(Modifier.weight(1f))
                            Ring(word)
                        }
                        Text(
                            word.word,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            meaning(word),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 3,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// the strength of a word as a ring, ticked once it is mastered
@Composable
private fun Ring(word: SavedWord) {
    val stage = stage(word)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).clearAndSetSemantics { contentDescription = stage.label },
    ) {
        CircularProgressIndicator(
            progress = { steps(word) / STEPS.toFloat() },
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            strokeWidth = 4.dp,
            gapSize = 0.dp,
            modifier = Modifier.size(40.dp),
        )
        if (stage == Stage.MASTERED) Icon(
            Ph.Check, contentDescription = null, modifier = Modifier.size(18.dp),
        )
    }
}

/** What the list can be narrowed to: a stage, or the words that want a look. */
internal enum class Narrow(val label: String, val icon: ImageVector, val stage: Stage? = null) {
    NEW("New", Ph.Plus, Stage.NEW),
    LEARNING("Learning", Ph.BookOpen, Stage.LEARNING),
    STRONG("Strong", Ph.ChartDonut, Stage.STRONG),
    MASTERED("Mastered", Ph.Check, Stage.MASTERED),
    TRICKY("Tricky", Ph.SealWarning),
    ASIDE("Set aside", Ph.Prohibit);

    // one set aside is only that
    fun takes(word: SavedWord, tricky: Set<String>): Boolean = when (this) {
        ASIDE -> word.asideAt > 0
        TRICKY -> word.asideAt <= 0 && word.word in tricky
        else -> word.asideAt <= 0 && stage(word) == stage
    }
}

/** Narrows the list; the pills slide sideways. */
@Composable
internal fun StagePills(
    words: List<SavedWord>,
    tricky: Set<String>,
    picked: Narrow?,
    onPick: (Narrow?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(horizontal = SIDE)) { SectionTitle("All words") }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = SIDE),
        ) {
            CountPill(
                "All", Ph.ListBullets, words.size,
                selected = picked == null, onClick = { onPick(null) },
            )
            Narrow.entries.forEach { narrow ->
                val many = words.count { narrow.takes(it, tricky) }
                // the last two only when there is something to show
                if (narrow.stage != null || many > 0 || picked == narrow) CountPill(
                    narrow.label, narrow.icon, many,
                    selected = picked == narrow, onClick = { onPick(narrow) },
                )
            }
        }
    }
}

/** In the middle of the room under the pills, when a stage has no words. */
@Composable
internal fun NoWordsHere() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 32.dp),
    ) {
        Icon(
            Ph.TextAa, contentDescription = null, // the words say it
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(48.dp),
        )
        Text("No words here yet", style = MaterialTheme.typography.titleMedium)
    }
}

/** A word in the list: its ring, the word and what it means, and where it came from. */
@Composable
internal fun WordRow(
    word: SavedWord?, // null for a translated passage, which is not learnt
    text: String,
    meaning: String,
    from: String,
    now: Long,
    tricky: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().padding(horizontal = SIDE),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClickLabel = "Show details", onClick = onClick)
                    .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
            ) {
                if (word != null) Ring(word)
                Column {
                    Text(
                        text,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meaning.isNotEmpty()) Text(
                        meaning,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            "Tricky".takeIf { tricky }, word?.let { comes(it, now) },
                            from.ifEmpty { null },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Ph.X, contentDescription = "Delete word",
                    tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
