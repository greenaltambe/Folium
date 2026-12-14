package com.greenaltambe.folium.ui.journal

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.ReviewLog
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.daysToNext
import com.greenaltambe.folium.data.dictionary.isPassage
import com.greenaltambe.folium.data.dictionary.stage
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import com.greenaltambe.folium.ui.reader.components.rememberSpeaker

private const val SHOWN = 10 // past answers

/** All there is about one word: what it means, where it was met and how it has gone so far. */
@Composable
internal fun WordSheet(
    word: SavedWord?, // null closes it
    language: String,
    bookTitle: String,
    log: List<ReviewLog>,
    tricky: Boolean,
    onFind: (() -> Unit)?, // null where its book is gone
    onKnown: (SavedWord) -> Unit,
    onReset: (SavedWord) -> Unit,
    onDelete: (SavedWord) -> Unit,
    onDismiss: () -> Unit,
    onLookUp: () -> Unit,
    onAside: (SavedWord, Boolean) -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(word) }
    if (word != null) last = word
    val shown = last ?: return
    val speak = rememberSpeaker(language)
    val learnt = !isPassage(shown.word) // a translated passage is not

    ReaderSheet(
        visible = word != null,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        header = { SheetTitle(if (learnt) stage(shown).label else "Passage") },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        shown.word,
                        style = if (learnt) MaterialTheme.typography.displaySmall
                        else MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    BouncyToolbarButton(
                        Ph.SpeakerHigh, "Say the word", { speak(shown.word) }, compact = true,
                    )
                }
                if (learnt) Text(
                    when (val days = daysToNext(listOf(shown), System.currentTimeMillis())) {
                        null -> if (shown.asideAt > 0) "Set aside from review" else "Due now"
                        1 -> "Next review tomorrow"
                        else -> "Next review in $days days"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (tricky) Text(
                    "You keep forgetting this one. Another meaning may stick better, or set it " +
                            "aside for now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shown.meaning.isNotEmpty()) Meaning(shown.meaning)
            }

            Section("Where you met it") {
                if (shown.sentence.isNotEmpty()) Sentence(shown)
                Text(
                    bookTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onFind != null) InBook(onFind)
            }

            val past = log.filter { it.word == shown.word }.sortedByDescending { it.at }
            if (past.isNotEmpty()) Section("Past answers") {
                past.take(SHOWN).forEach {
                    Row {
                        Text(
                            when (Grade.entries.getOrNull(it.grade)) {
                                Grade.KNEW -> "Knew it"
                                Grade.HARD -> "Hard"
                                else -> "Forgot"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            DateUtils.getRelativeTimeSpanString(
                                it.at, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS
                            ).toString(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            RowGroup {
                if (learnt) {
                    ActionRow(
                        "Mark as known", Ph.Check, detail = "Comes back in 90 days",
                        onClick = { onKnown(shown) },
                    )
                    val aside = shown.asideAt > 0
                    ActionRow(
                        if (aside) "Bring back" else "Set aside",
                        if (aside) Ph.Plus else Ph.Prohibit,
                        detail = if (aside) "Review it again" else "Keep it, but stop reviewing it",
                        onClick = { onAside(shown, !aside) },
                    )
                    ActionRow(
                        "Start over", Ph.ArrowCounterClockwise, detail = "Learn it again as new",
                        onClick = { onReset(shown) },
                    )
                }
                ActionRow(
                    "Look up again", Ph.MagnifyingGlass, detail = "Choose another meaning",
                    onClick = onLookUp,
                )
                ActionRow("Delete word", Ph.Trash, onClick = { onDelete(shown) })
            }
        }
    }
}
