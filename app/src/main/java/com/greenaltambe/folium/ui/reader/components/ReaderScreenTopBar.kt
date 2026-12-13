package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The reader's top bar: a back button, the book title and the current chapter.
 * Shown and hidden together with the bottom bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreenTopBar(
    title: String,
    chapterTitle: String?,
    onBackClicked: () -> Unit,
    isBookmarked: Boolean,
    onBookmarkClicked: () -> Unit,
    onTitleClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.surfaceContainer
    TopAppBar(
        modifier = modifier
            // more of the bar above the screen's edge, so no gap opens when it slides down
            .drawBehind {
                val extra = 64.dp.toPx()
                drawRect(barColor, topLeft = Offset(0f, -extra), size = Size(size.width, extra))
            }
            // room for the shadow, so it is not cut off while the bar fades in and out
            .padding(bottom = 12.dp)
            .shadow(
                elevation = 8.dp,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.5f),
            ),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = barColor
        ),
        // the same buttons as the bottom toolbar, so both bars respond alike
        navigationIcon = {
            Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                BouncyToolbarButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBackClicked,
                )
            }
        },
        actions = {
            Box(modifier = Modifier.padding(start = 4.dp, end = 8.dp)) {
                // filled and wider when this screen has a bookmark; tapping again removes it
                BouncyToolbarButton(
                    icon = Icons.Default.BookmarkBorder,
                    selectedIcon = Icons.Default.Bookmark,
                    contentDescription = if (isBookmarked) "Remove bookmark"
                    else "Bookmark this place",
                    selected = isBookmarked,
                    onClick = onBookmarkClicked,
                )
            }
        },
        title = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Book information", onClick = onTitleClicked)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (chapterTitle != null) {
                    Text(
                        text = chapterTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    )
}
