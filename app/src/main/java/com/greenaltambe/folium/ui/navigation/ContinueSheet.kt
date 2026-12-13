package com.greenaltambe.folium.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.ShelvedBook
import com.greenaltambe.folium.ui.library.components.Cover
import com.greenaltambe.folium.ui.library.components.volume
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.ui.reader.components.ReaderSheet
import kotlin.math.roundToInt

/** Which book the continue button leads back into. */
@Composable
internal fun ContinueSheet(
    visible: Boolean,
    book: ShelvedBook?,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    // kept while the sheet slides away
    var last by remember { mutableStateOf(book) }
    if (book != null) last = book
    val shown = last ?: return

    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.4f,
        header = {
            Cover(shown.book, Modifier.size(width = 64.dp, height = 96.dp))
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = shown.book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = shown.book.author.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                shown.series?.let { series ->
                    Text(
                        text = series + shown.seriesIndex?.let { " · book ${volume(it)}" }.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            shown.fraction?.let { read ->
                Text(
                    "${(read * 100).roundToInt()}% read",
                    style = MaterialTheme.typography.labelLarge,
                )
                LinearProgressIndicator(progress = { read }, modifier = Modifier.fillMaxWidth())
            }
            BouncyChip(onClick = onContinue, selected = true, modifier = Modifier.fillMaxWidth()) {
                Text("Continue reading", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
