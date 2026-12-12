package com.greenaltambe.folium.ui.reader.components

import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The reader's floating toolbar: opens the contents, the bookmarks and highlights, search and the appearance settings
 * (chapters are changed by pulling past the page edge).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderScreenBottomBar(
    onChaptersClicked: () -> Unit,
    isChaptersOpen: Boolean,
    onSavedClicked: () -> Unit,
    isSavedOpen: Boolean,
    onSearchClicked: () -> Unit,
    isSearchOpen: Boolean,
    onSettingsClicked: () -> Unit,
    isSettingsOpen: Boolean,
    onMoreClicked: () -> Unit,
    isMoreOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    // a pill floating over the page instead of a full-width bar
    HorizontalFloatingToolbar(
        expanded = true,
        contentPadding = PaddingValues(8.dp),
        modifier = modifier
            // unlike BottomAppBar it does not handle insets itself; ignore visibility so the
            // toolbar does not jump while the system bars are animating away
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .padding(bottom = 16.dp)
            // room for the shadow, so it is not cut off while the bar fades in and out
            .padding(start = 12.dp, top = 12.dp, end = 12.dp)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.5f),
            ),
        content = {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BouncyToolbarButton(
                icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                selectedIcon = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = "Contents",
                selected = isChaptersOpen,
                onClick = onChaptersClicked,
            )

            BouncyToolbarButton(
                icon = Icons.Outlined.Bookmarks,
                selectedIcon = Icons.Filled.Bookmarks,
                contentDescription = "Bookmarks and highlights",
                selected = isSavedOpen,
                onClick = onSavedClicked,
            )

            BouncyToolbarButton(
                icon = Icons.Default.Search,
                contentDescription = "Search",
                selected = isSearchOpen,
                onClick = onSearchClicked,
            )

            BouncyToolbarButton(
                icon = Icons.Default.TextFields,
                contentDescription = "Appearance",
                selected = isSettingsOpen,
                onClick = onSettingsClicked,
            )

            // everything that is not about how the text looks
            BouncyToolbarButton(
                icon = Icons.Outlined.Settings,
                selectedIcon = Icons.Filled.Settings,
                contentDescription = "Settings",
                selected = isMoreOpen,
                onClick = onMoreClicked,
            )
          }
        }
    )
}
