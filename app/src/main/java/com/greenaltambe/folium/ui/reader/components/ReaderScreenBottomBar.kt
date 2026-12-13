package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.data.preferences.TapAction
import androidx.compose.runtime.key
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.outlined.Bookmarks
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The reader's floating toolbar: the chosen buttons, then settings.
 *
 * @param isOn whether what a button opens or starts is showing now
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReaderScreenBottomBar(
    actions: List<TapAction>,
    isOn: (TapAction) -> Boolean,
    onAction: (TapAction) -> Unit,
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
          // scrolls only on a screen too narrow for them all
          Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState()),
          ) {
            actions.forEach { action ->
                key(action) {
                    val (icon, selectedIcon) = when (action) {
                        TapAction.CONTENTS -> Icons.AutoMirrored.Outlined.FormatListBulleted to
                                Icons.AutoMirrored.Filled.FormatListBulleted

                        TapAction.SAVED -> Icons.Outlined.Bookmarks to Icons.Filled.Bookmarks
                        else -> tapIcon(action) to tapIcon(action)
                    }
                    BouncyToolbarButton(
                        icon = icon,
                        selectedIcon = selectedIcon,
                        contentDescription = action.label,
                        selected = isOn(action),
                        onClick = { onAction(action) },
                    )
                }
            }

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
