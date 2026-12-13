package com.greenaltambe.folium.ui.reader.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Drags through the whole book, with a button for each neighbouring chapter.
 * [fraction] is how far in the reader is, or null while that is still being worked out.
 */
@Composable
internal fun ReaderSeekBar(
    fraction: Float?,
    placeAt: (Float) -> String,
    onSeek: (Float) -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    // the last place known, so the handle does not jump to the start while a chapter loads
    var known by remember { mutableFloatStateOf(fraction ?: 0f) }
    LaunchedEffect(fraction) { fraction?.let { known = it } }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(horizontal = 16.dp),
    ) {
        // where letting go would land
        var last by remember { mutableFloatStateOf(0f) } // kept while it fades away
        dragged?.let { last = it }
        AnimatedVisibility(
            visible = dragged != null,
            enter = scaleIn(initialScale = 0.9f) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 4.dp,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = placeAt(last),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${(last * 100).roundToInt()}% of the book",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 8.dp,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(6.dp),
            ) {
                ChapterButton(previous = true, enabled = hasPrevious, onClick = onPrevious)
                Slider(
                    value = dragged ?: known,
                    onValueChange = { dragged = it },
                    onValueChangeFinished = {
                        dragged?.let {
                            known = it
                            onSeek(it)
                        }
                        dragged = null
                    },
                    enabled = fraction != null || dragged != null,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Place in the book" },
                )
                ChapterButton(previous = false, enabled = hasNext, onClick = onNext)
            }
        }
    }
}

@Composable
private fun ChapterButton(previous: Boolean, enabled: Boolean, onClick: () -> Unit) {
    BouncyChip(
        onClick = { if (enabled) onClick() },
        horizontalPadding = 12.dp,
        minHeight = 44.dp,
    ) {
        Icon(
            if (previous) Icons.Default.SkipPrevious else Icons.Default.SkipNext,
            contentDescription = if (previous) "Previous chapter" else "Next chapter",
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(22.dp),
        )
    }
}
