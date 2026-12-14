package com.greenaltambe.folium.ui.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.db.ReviewLog
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.dayAfter
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SavedEmpty
import com.greenaltambe.folium.ui.reader.components.SheetTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The words gone over on one day, and how each went. */
@Composable
internal fun DaySheet(
    day: Long?, // its start; null closes the sheet
    log: List<ReviewLog>,
    canOpen: (String) -> Boolean, // whether a word is still here to look into
    onWord: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(day) }
    if (day != null) last = day
    val shown = last ?: return
    val answers = log.filter { dayAfter(it.at, 0) == shown }.sortedBy { it.at }

    ReaderSheet(
        visible = day != null,
        onDismiss = onDismiss,
        heightFraction = 0.6f,
        header = {
            SheetTitle(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(shown)))
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (answers.isEmpty()) Modifier
                    else Modifier.verticalScroll(rememberScrollState())
                )
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            if (answers.isEmpty()) SavedEmpty(Ph.ClockCounterClockwise, "No review on this day")
            else RowGroup(if (answers.size == 1) "1 answer" else "${answers.size} answers") {
                answers.forEach {
                    val (said, icon) = when (Grade.entries.getOrNull(it.grade)) {
                        Grade.KNEW -> "Knew it" to Ph.Check
                        Grade.HARD -> "Hard" to Ph.CircleHalf
                        else -> "Forgot" to Ph.X
                    }
                    val open = canOpen(it.word)
                    ActionRow(
                        it.word, icon, detail = said,
                        trailing = if (open) Ph.CaretRight else null,
                        enabled = open,
                        onClick = { onWord(it.word) },
                    )
                }
            }
        }
    }
}
