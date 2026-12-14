package com.greenaltambe.folium.ui.journal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.ReviewSession
import com.greenaltambe.folium.data.dictionary.daysToNext
import com.greenaltambe.folium.data.dictionary.shortened
import com.greenaltambe.folium.data.dictionary.stage
import com.greenaltambe.folium.data.dictionary.wait
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.rememberSpeaker
import com.greenaltambe.folium.ui.theme.ARRIVE
import com.greenaltambe.folium.ui.theme.Glide
import com.greenaltambe.folium.ui.theme.fadeThrough

// a card in front, or none once all are done
private class Card(val word: SavedWord?, val turn: Int)

/**
 * Words to recall, one at a time: a card with the word and where it was met, which turns over to
 * the meaning, then how well it came back. A summary closes the sitting.
 */
@Composable
internal fun ReviewSheet(
    visible: Boolean,
    sitting: ReviewSession?,
    words: List<SavedWord>,
    language: (SavedWord) -> String, // of the book it was met in, "" if unknown
    onAnswer: (SavedWord, Grade) -> Unit,
    onFind: (SavedWord) -> (() -> Unit)?, // opens the book at it, where that can be done
    onDismiss: () -> Unit,
) {
    val byWord = words.associateBy { it.word }
    // one deleted meanwhile is passed over
    val queue = sitting?.queue.orEmpty().mapNotNull { byWord[it] }
    val word = queue.firstOrNull()
    val turn = sitting?.turn ?: 0
    var turned by remember { mutableStateOf<Int?>(null) } // the card that has been turned over
    val shown = turned == turn

    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        header = {
            Text(
                when {
                    word == null -> "Done"
                    sitting?.practice == true -> "Practice"
                    else -> "Review"
                },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            // the count stands by the close button, which keeps to the end
            if (word != null) Text(
                "${queue.size} left",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
        },
    ) {
        if (sitting == null) return@ReaderSheet
        val done = if (sitting.total == 0) 1f else 1f - queue.size.toFloat() / sitting.total
        val filled by animateFloatAsState(done, tween(ARRIVE, easing = Glide), label = "done")
        LinearProgressIndicator(
            progress = { filled },
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        )
        AnimatedContent(
            targetState = Card(word, turn),
            contentKey = { if (it.word == null) -1 else it.turn },
            transitionSpec = { fadeThrough(1) },
            label = "card",
            modifier = Modifier.weight(1f),
        ) { card ->
            val here = card.word
            if (here == null) Summary(sitting, byWord, words)
            else Flashcard(
                here, language(here), turned == card.turn,
                onTurn = { turned = card.turn }, onFind = onFind(here),
            )
        }

        // the answers stay at the foot, under the thumb
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(24.dp),
        ) {
            val tall = Modifier.weight(1f).heightIn(min = 56.dp)
            if (word == null) Button(onClick = onDismiss, modifier = tall) { Text("Close") }
            else if (!shown) Button(onClick = { turned = turn }, modifier = tall) {
                Text("Show meaning")
            } else {
                // when it would come again, where this answer is the one that says
                val settled = sitting.practice || word.word in sitting.missed
                fun after(grade: Grade) = if (settled) null else inDays(wait(word, grade))
                val narrow = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                OutlinedButton(
                    onClick = { onAnswer(word, Grade.FORGOT) }, modifier = tall,
                    contentPadding = narrow,
                ) { Answer("Forgot", "again soon") }
                FilledTonalButton(
                    onClick = { onAnswer(word, Grade.HARD) }, modifier = tall,
                    contentPadding = narrow,
                ) { Answer("Hard", after(Grade.HARD)) }
                Button(
                    onClick = { onAnswer(word, Grade.KNEW) }, modifier = tall,
                    contentPadding = narrow,
                ) { Answer("Knew it", after(Grade.KNEW)) }
            }
        }
    }
}

private fun inDays(days: Int) = if (days == 1) "tomorrow" else "in $days days"

@Composable
private fun Flashcard(
    word: SavedWord,
    language: String,
    turned: Boolean,
    onTurn: () -> Unit,
    onFind: (() -> Unit)?,
) {
    val speak = rememberSpeaker(language)
    val angle by animateFloatAsState(
        if (turned) 180f else 0f, tween(ARRIVE, easing = Glide), label = "turn",
    )
    val back = angle > 90f // edge on, the faces change over
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                // the second half comes round from the other side, so nothing reads backwards
                rotationY = if (back) angle - 180f else angle
                cameraDistance = 16f * density
            },
    ) {
        // each face starts at its top
        val scroll = remember(back) { ScrollState(0) }
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .then(
                    if (turned) Modifier
                    else Modifier.clickable(onClickLabel = "Show meaning", onClick = onTurn)
                )
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stage(word).label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { speak(word.word) }) {
                    Icon(Ph.SpeakerHigh, contentDescription = "Say the word")
                }
            }
            Text(
                word.word,
                style = if (back) MaterialTheme.typography.headlineMedium
                else MaterialTheme.typography.displaySmall,
                // each new word is spoken by a screen reader
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (back) {
                Meaning(word.meaning)
                if (word.sentence.isNotEmpty()) Sentence(word)
                if (onFind != null) TextButton(onClick = onFind) { Text("Show in book") }
            } else {
                if (word.sentence.isNotEmpty()) Sentence(word)
                Text(
                    "What does it mean here?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// where it was met, with the word picked out
@Composable
private fun Sentence(word: SavedWord) {
    val accent = MaterialTheme.colorScheme.primary
    Text(
        buildAnnotatedString {
            append(word.sentence)
            val at = word.sentence.indexOf(word.word, ignoreCase = true)
            if (at >= 0) addStyle(
                SpanStyle(color = accent, fontWeight = FontWeight.Bold), at, at + word.word.length,
            )
        },
        style = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = FontFamily.Serif, lineHeight = 26.sp,
        ),
    )
}

// a line for each sense, set apart; the examples under one are quieter
@Composable
private fun Meaning(meaning: String) {
    // one saved at the old length broke off in the middle of a line
    val whole = if (meaning.length == 400) shortened(meaning, 399) else meaning
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        whole.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { at, line ->
            val example = line.first() in "\"“‘'"
            Text(
                line,
                style = if (example) MaterialTheme.typography.bodyMedium
                else MaterialTheme.typography.bodyLarge,
                color = if (example) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    start = if (example) 16.dp else 0.dp,
                    top = if (!example && at > 0) 10.dp else 0.dp,
                ),
            )
        }
    }
}

// how the sitting went, and when to come back
@Composable
private fun Summary(sitting: ReviewSession, byWord: Map<String, SavedWord>, words: List<SavedWord>) {
    fun many(grade: Grade) = sitting.first.values.count { it == grade }
    val watch = sitting.first.filterValues { it == Grade.FORGOT }.keys.filter { it in byWord }
    // only those that have just reached a new stage
    val raised = sitting.first.filterValues { it == Grade.KNEW }.keys.mapNotNull { byWord[it] }
        .filter { (it.box == 3 || it.box == 5) && it.box > (sitting.boxes[it.word] ?: it.box) }
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Text(
            when {
                sitting.first.isEmpty() -> "Nothing to review."
                watch.isEmpty() -> "All recalled."
                else -> "Sitting finished."
            },
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Count("Knew", many(Grade.KNEW))
            Count("Hard", many(Grade.HARD))
            Count("Forgot", many(Grade.FORGOT))
        }
        if (watch.isNotEmpty()) Section("To watch") { watch.forEach { Text(it) } }
        if (raised.isNotEmpty() && !sitting.practice) Section("Moved up") {
            raised.forEach { Text("${it.word} is now ${stage(it).label.lowercase()}") }
        }
        Text(
            if (sitting.practice) "Practice leaves the schedule as it was."
            else daysToNext(words, System.currentTimeMillis())
                ?.let { "Next review ${inDays(it)}." } ?: "No words are waiting.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RowScope.Count(label: String, many: Int) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
            contentDescription = "$label $many"
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 16.dp),
        ) {
            Text("$many", style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

// the answer, and under it what becomes of the word
@Composable
private fun Answer(said: String, then: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(said, maxLines = 1)
        if (then != null) Text(then, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
