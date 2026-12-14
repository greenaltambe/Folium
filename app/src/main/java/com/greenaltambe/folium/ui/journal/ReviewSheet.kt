package com.greenaltambe.folium.ui.journal

import androidx.compose.animation.AnimatedContent
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.Exercise
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.ReviewSession
import com.greenaltambe.folium.data.dictionary.daysToNext
import com.greenaltambe.folium.data.dictionary.due
import com.greenaltambe.folium.data.dictionary.exercise
import com.greenaltambe.folium.data.dictionary.isSound
import com.greenaltambe.folium.data.dictionary.sameLanguage
import com.greenaltambe.folium.data.dictionary.shortened
import com.greenaltambe.folium.data.dictionary.stage
import com.greenaltambe.folium.data.dictionary.typedGrade
import com.greenaltambe.folium.data.dictionary.wait
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.rememberSpeaker
import com.greenaltambe.folium.ui.theme.ARRIVE
import com.greenaltambe.folium.ui.theme.Glide
import com.greenaltambe.folium.ui.theme.fadeThrough
import java.io.Serializable

// a card in front, or none once all are done
private class Card(val word: SavedWord?, val turn: Int)

// an exercise that marks itself, once answered: what was picked or typed, and what it is worth
// kept when the phone is turned, hence Serializable
private class Marked(val turn: Int, val said: String, val grade: Grade) : Serializable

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
    onMore: () -> Unit, // starts another sitting of what is still due
    onUndo: (() -> Unit)?, // takes back the last answer, if there is one
) {
    val byWord = words.associateBy { it.word }
    // one deleted meanwhile is passed over
    val queue = sitting?.queue.orEmpty().mapNotNull { byWord[it] }
    val word = queue.firstOrNull()
    val turn = sitting?.turn ?: 0
    var turned by rememberSaveable(sitting?.id) { mutableStateOf<Int?>(null) } // the card that has been turned over
    val shown = turned == turn
    var result by rememberSaveable(sitting?.id) { mutableStateOf<Marked?>(null) }
    var typed by rememberSaveable(sitting?.id) { mutableStateOf("" to -1) } // and the card it was typed on

    // the same for a card however often it is drawn
    fun ask(card: SavedWord, at: Int) = exercise(
        card,
        // wrong meanings come from books in the same language
        words.filter { sameLanguage(language(it), language(card)) },
        sitting?.missed?.contains(card.word) == true,
        card.word.hashCode() + at + (sitting?.id ?: 0L).toInt(),
    )
    val asked = remember(sitting?.id, turn, word?.word) { word?.let { ask(it, turn) } }
    val outcome = result?.takeIf { it.turn == turn }
    // one already marked counts, though the sheet is closed before going on
    fun close() {
        if (word != null && outcome != null) {
            onAnswer(word, outcome.grade)
            result = null
        }
        onDismiss()
    }

    ReaderSheet(
        visible = visible,
        onDismiss = ::close,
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
            if (onUndo != null) BouncyToolbarButton(
                Ph.ArrowUUpLeft, "Undo last answer",
                {
                    // back to the card before, its meaning still showing
                    result = null
                    typed = "" to -1
                    turned = turn - 1
                    onUndo()
                },
                compact = true,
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
            if (here == null) {
                Summary(sitting, byWord, words)
                return@AnimatedContent
            }
            val kind = remember(sitting.id, card.turn) { ask(here, card.turn) }
            val marked = result?.takeIf { it.turn == card.turn }
            when (kind) {
                Exercise.Recall -> Flashcard(
                    here, language(here), turned == card.turn,
                    onTurn = { turned = card.turn }, onFind = onFind(here),
                )
                is Exercise.Choose -> ChoiceCard(
                    here, language(here), kind, marked, onFind(here),
                    onPick = {
                        val grade = if (it == kind.right) Grade.KNEW else Grade.FORGOT
                        result = Marked(card.turn, it, grade)
                    },
                )
                is Exercise.Fill -> FillCard(
                    here, language(here), kind, marked, onFind(here),
                    typed = typed.first.takeIf { typed.second == card.turn }.orEmpty(),
                    onType = { typed = it to card.turn },
                    onCheck = {
                        if (it.isNotBlank()) result = Marked(card.turn, it, typedGrade(it, here.word))
                    },
                )
            }
        }

        // the answers stay at the foot, under the thumb
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().imePadding().padding(24.dp),
        ) {
            val wide = Modifier.weight(1f)
            if (word == null) {
                val more = !sitting.practice && due(words, System.currentTimeMillis()).isNotEmpty()
                Choice(::close, wide, main = !more) { Text("Close") }
                if (more) Choice(onMore, wide, main = true) { Text("Keep going") }
            }
            else if (asked != Exercise.Recall && outcome != null) {
                val then = if (outcome.grade == Grade.FORGOT) "again soon"
                else if (sitting.practice || word.word in sitting.missed) null
                else inDays(wait(word, outcome.grade))
                Choice({ onAnswer(word, outcome.grade) }, wide, main = true) {
                    Answer("Continue", then)
                }
            } else if (asked != Exercise.Recall) {
                Choice({ result = Marked(turn, "", Grade.FORGOT) }, wide) { Text("I don't know") }
                if (asked is Exercise.Fill) {
                    val said = typed.first.takeIf { typed.second == turn }.orEmpty()
                    Choice(
                        {
                            if (said.isNotBlank()) {
                                result = Marked(turn, said, typedGrade(said, word.word))
                            }
                        },
                        if (said.isBlank()) wide.semantics { disabled() } else wide,
                        main = said.isNotBlank(),
                    ) {
                        Text(
                            "Check",
                            color = if (said.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                            else Color.Unspecified,
                        )
                    }
                }
            } else if (!shown) {
                Choice({ turned = turn }, wide, main = true) { Text("Show meaning") }
            } else {
                // when it would come again, where this answer is the one that says
                val settled = sitting.practice || word.word in sitting.missed
                fun after(grade: Grade) = if (settled) null else inDays(wait(word, grade))
                Choice({ onAnswer(word, Grade.FORGOT) }, wide) { Answer("Forgot", "again soon") }
                Choice({ onAnswer(word, Grade.HARD) }, wide) { Answer("Hard", after(Grade.HARD)) }
                Choice({ onAnswer(word, Grade.KNEW) }, wide, main = true) {
                    Answer("Knew it", after(Grade.KNEW))
                }
            }
        }
    }
}

// one of the answers, as the app's own pills; the main one filled
@Composable
private fun Choice(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    main: Boolean = false,
    content: @Composable () -> Unit,
) {
    BouncyChip(
        onClick = onClick, modifier = modifier, selected = main,
        horizontalPadding = 8.dp, content = content,
        restColor = MaterialTheme.colorScheme.surface,
        border = if (main) null else edge(),
    )
}

// the edge of what can be pressed or typed in, clear against the card and the sheet
@Composable
private fun edge() = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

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
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
            Top(stage(word).label) { speak(word.word) }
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
                if (onFind != null) InBook(onFind)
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

// a card's face for the exercises that do not turn over
@Composable
private fun Face(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            content = content,
        )
    }
}

@Composable
private fun Top(stage: String, onSpeak: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(
            stage,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (onSpeak != null) {
            BouncyToolbarButton(Ph.SpeakerHigh, "Say the word", onSpeak, compact = true)
        }
    }
}

// green for right and red for wrong, always beside a mark or words as well
private class Tone(val fill: Color, val edge: Color)

@Composable
private fun tone(right: Boolean): Tone {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when {
        right && dark -> Tone(Color(0xFF14532D), Color(0xFF6DD58C))
        right -> Tone(Color(0xFFC4EED0), Color(0xFF146C2E))
        dark -> Tone(Color(0xFF7A1C17), Color(0xFFF2B8B5))
        else -> Tone(Color(0xFFF9DEDC), Color(0xFFB3261E))
    }
}

// right or wrong, said with a mark and in words
@Composable
private fun Verdict(grade: Grade, said: String) {
    val tone = tone(grade != Grade.FORGOT)
    Surface(
        shape = CircleShape,
        color = tone.fill,
        border = BorderStroke(1.dp, tone.edge),
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Icon(
                if (grade == Grade.FORGOT) Ph.X else Ph.Check, contentDescription = null,
                tint = tone.edge,
            )
            Text(said, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ChoiceCard(
    word: SavedWord,
    language: String,
    ask: Exercise.Choose,
    marked: Marked?,
    onFind: (() -> Unit)?,
    onPick: (String) -> Unit,
) {
    val speak = rememberSpeaker(language)
    Face {
        Top(stage(word).label) { speak(word.word) }
        Text(
            word.word,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (word.sentence.isNotEmpty()) Sentence(word)
        if (marked != null) Verdict(
            marked.grade, if (marked.grade == Grade.KNEW) "Right" else "Not that one",
        )
        ask.options.forEach { option ->
            val right = marked != null && option == ask.right
            val wrong = marked != null && option == marked.said && !right
            val tone = if (right || wrong) tone(right) else null
            BouncyChip(
                onClick = { if (marked == null) onPick(option) },
                restColor = tone?.fill ?: MaterialTheme.colorScheme.surface,
                border = tone?.let { BorderStroke(2.dp, it.edge) } ?: edge(),
                contentAlignment = Alignment.CenterStart,
                horizontalPadding = 16.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 12.dp),
                ) {
                    Text(option, Modifier.weight(1f))
                    if (right) Icon(Ph.Check, contentDescription = "The meaning", tint = tone!!.edge)
                    if (wrong) Icon(Ph.X, contentDescription = "Your pick", tint = tone!!.edge)
                }
            }
        }
        if (marked != null && onFind != null) InBook(onFind)
    }
}

@Composable
private fun FillCard(
    word: SavedWord,
    language: String,
    ask: Exercise.Fill,
    marked: Marked?,
    onFind: (() -> Unit)?,
    typed: String,
    onType: (String) -> Unit,
    onCheck: (String) -> Unit,
) {
    val speak = rememberSpeaker(language)
    Face {
        // saying it before it is answered would give it away
        Top(stage(word).label, marked?.let { { speak(word.word) } })
        Text("Which word is missing?", style = MaterialTheme.typography.titleMedium)
        if (marked == null) Text(
            ask.sentence,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Serif, lineHeight = 26.sp,
            ),
        ) else Sentence(word)
        if (ask.hint.isNotEmpty()) Text(
            "It means: ${ask.hint}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (marked == null) OutlinedTextField(
            value = typed,
            onValueChange = onType,
            singleLine = true,
            placeholder = { Text("Type the word") },
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false, imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onCheck(typed) }),
            modifier = Modifier.fillMaxWidth(),
        ) else {
            Verdict(
                marked.grade,
                when (marked.grade) {
                    Grade.KNEW -> "Right"
                    Grade.HARD -> "Nearly: one letter out"
                    Grade.FORGOT -> "It was “${word.word}”"
                },
            )
            if (marked.said.isNotEmpty() && marked.grade != Grade.KNEW) {
                Text("You wrote “${marked.said}”.")
            }
            if (onFind != null) InBook(onFind)
        }
    }
}

// where it was met, with the word picked out
@Composable
internal fun Sentence(word: SavedWord) {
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
internal fun Meaning(meaning: String) {
    // one saved at the old length broke off in the middle of a line
    val whole = if (meaning.length == 400) shortened(meaning, 399) else meaning
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        whole.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { at, line ->
            // the sound of it, and examples, are set quietly
            val sound = isSound(line)
            val example = line.first() in "\"“‘'"
            Text(
                line,
                style = if (example || sound) MaterialTheme.typography.bodyMedium
                else MaterialTheme.typography.bodyLarge,
                color = if (example || sound) MaterialTheme.colorScheme.onSurfaceVariant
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
        val still = due(words, System.currentTimeMillis()).size
        Text(
            if (sitting.practice) "Practice leaves the schedule as it was."
            else if (still > 0) "$still more due."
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
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    RowGroup(title) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            content = content,
        )
    }
}

@Composable
internal fun InBook(onClick: () -> Unit) {
    ActionRow("Show in book", Ph.BookOpen, trailing = Ph.CaretRight, onClick = onClick)
}

// the answer, and under it what becomes of the word
@Composable
private fun Answer(said: String, then: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(said, maxLines = 1)
        if (then != null) Text(then, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
