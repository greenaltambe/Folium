package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.theme.Motion
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.material3.ripple
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import com.greenaltambe.folium.ui.theme.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material3.HorizontalDivider
import android.text.format.DateUtils
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * The look shared by the bookmark and highlight lists: entries grouped
 * under their chapter, and one quiet card per entry.
 */

/** Shown when a list has nothing in it: an icon and a few words, in the middle of the space left. */
@Composable
internal fun SavedEmpty(icon: ImageVector, title: String, hint: String? = null) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxSize()
            // the keyboard can leave very little room
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // the words say it
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** [items] must be in reading order: a chapter's name is shown once, above its first entry. */
@Composable
internal fun <T> SavedList(
    items: List<T>,
    key: (T) -> Any,
    chapterTitle: (T) -> String,
    state: LazyListState = rememberLazyListState(),
    row: @Composable (T) -> Unit,
) {
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        var previous: String? = null
        items.forEach { entry ->
            val title = chapterTitle(entry)
            if (title != previous) {
                previous = title
                item(key = "chapter-${key(entry)}") {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .then(if (Motion.extras) Modifier.animateItem() else Modifier)
                            .padding(start = 12.dp, top = 16.dp, bottom = 2.dp),
                    )
                }
            }
            item(key = key(entry)) {
                Box(modifier = (if (Motion.extras) Modifier.animateItem() else Modifier)) { row(entry) }
            }
        }
    }
}

/** One entry: flat, with a hairline below it. Pressing it shows a rounded shape. */
@Composable
internal fun SavedCard(
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null, // null = no delete button
    deleteLabel: String = "",
    content: @Composable ColumnScope.() -> Unit,
) {
    // a slight squeeze, rounding further while held, like the buttons elsewhere
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 28.dp else 18.dp,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "corner",
    )

    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp) // keeps the pressed shape off the hairlines
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(corner)) // before clickable, so the press is clipped
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    onClick = onClick,
                )
                .padding(start = 12.dp, end = if (onDelete == null) 12.dp else 0.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                content = content,
            )
            // small and faded: there when wanted, without competing with the text
            if (onDelete != null) {
                // up with the first line, however long the passage
                IconButton(onClick = onDelete, modifier = Modifier.align(Alignment.Top)) {
                    Icon(
                        imageVector = Ph.X,
                        contentDescription = deleteLabel,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        // inset to line up with the text
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/** A saved entry, with where it is and when it was made underneath. */
@Composable
internal fun SavedRow(
    place: String,
    createdAt: Long,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    deleteLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier) {
        SavedCard(onClick = onClick, onDelete = onDelete, deleteLabel = deleteLabel) {
            content()
            Row {
                Text(
                    text = place,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    // "Today", "Yesterday", "3 days ago"
                    text = DateUtils.getRelativeTimeSpanString(
                        createdAt, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS
                    ).toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
