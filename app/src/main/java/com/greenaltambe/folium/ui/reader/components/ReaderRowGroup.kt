package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.theme.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** True inside a card of rows, where they sit together without backgrounds of their own. */
internal val LocalInCard = compositionLocalOf { false }

/** True in the settings pages, where every group is drawn as one card. */
internal val LocalCardGroups = compositionLocalOf { false }

/** Rows that belong together, as one card, with their name above it. */
@Composable
internal fun RowGroup(title: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 20.dp, top = 8.dp, bottom = 8.dp)
                    .semantics { heading() },
            )
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            CompositionLocalProvider(LocalInCard provides true) {
                Column(
                    Modifier
                        .animateContentSize()
                        .padding(4.dp)
                ) { content() }
            }
        }
    }
}

/** Room at the sides for what is not a row, such as chips or a note, when it is in a card. */
@Composable
internal fun Modifier.cardInset(): Modifier =
    if (LocalInCard.current) padding(horizontal = 12.dp, vertical = 6.dp) else this
