package com.greenaltambe.folium.ui.reader.components

import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.Button
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.TapAction
import com.greenaltambe.folium.data.preferences.TapLayout
import com.greenaltambe.folium.data.preferences.TapPreferences

private val rows = listOf("Top", "Middle", "Bottom")
private val columns = listOf("left", "middle", "right")

internal fun tapIcon(action: TapAction): ImageVector = when (action) {
    TapAction.PREVIOUS_PAGE -> Icons.AutoMirrored.Filled.ArrowBack
    TapAction.NEXT_PAGE -> Icons.AutoMirrored.Filled.ArrowForward
    TapAction.MENU -> Icons.Default.Menu
    TapAction.PREVIOUS_CHAPTER -> Icons.Default.SkipPrevious
    TapAction.NEXT_CHAPTER -> Icons.Default.SkipNext
    TapAction.CONTENTS -> Icons.AutoMirrored.Filled.List
    TapAction.BOOKMARK -> Icons.Default.Bookmark
    TapAction.SAVED -> Icons.Default.Bookmarks
    TapAction.SEARCH -> Icons.Default.Search
    TapAction.APPEARANCE -> Icons.Default.Palette
    TapAction.DAY_NIGHT -> Icons.Default.Brightness6
    TapAction.SETTINGS -> Icons.Default.Settings
    TapAction.LIBRARY -> Icons.Default.Home
    TapAction.NONE -> Icons.Default.Block
}

/** Which part of the page does what: nine squares, laid out like the screen. */
@Composable
internal fun TapSettings(
    taps: TapPreferences,
    onChange: (TapPreferences) -> Unit,
    onEditOnPage: () -> Unit,
) {
    var square by rememberSaveable { mutableIntStateOf(5) } // the middle of the right side
    fun name(index: Int) = "${rows[index / 3]} ${columns[index % 3]}"

    Button(onClick = onEditOnPage, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Fullscreen, contentDescription = null)
        Text("Set up on the full screen", modifier = Modifier.padding(start = 8.dp))
    }

    Text("Ready-made layouts", style = MaterialTheme.typography.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TapLayout.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { layout ->
                    val used = taps.zones == layout.zones
                    BouncyChip(
                        selected = used,
                        onClick = { onChange(taps.copy(zones = layout.zones)) },
                        horizontalPadding = 8.dp,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { selected = used },
                    ) {
                        Text(layout.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    Text("Or tap a square to change it", style = MaterialTheme.typography.titleSmall)
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        taps.zones.chunked(3).forEachIndexed { row, actions ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.width(300.dp),
            ) {
                actions.forEachIndexed { column, action ->
                    val index = row * 3 + column
                    val chosen = index == square
                    BouncyChip(
                        selected = chosen,
                        onClick = { square = index },
                        horizontalPadding = 2.dp,
                        minHeight = 88.dp, // tall, like the screen
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                selected = chosen
                                role = Role.Tab
                                contentDescription = "${name(index)}: ${action.label}"
                            },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val tint by animateColorAsState(
                                if (chosen) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                label = "tint",
                            )
                            Icon(tapIcon(action), contentDescription = null, tint = tint)
                            Text(
                                text = action.short,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    // the menu is how these settings are reached, so one square must keep it
    val lastMenu = taps.zones[square] == TapAction.MENU &&
            taps.zones.count { it == TapAction.MENU } == 1
    SettingsGroup("${name(square)} does", Icons.Default.TouchApp) {
        if (lastMenu) {
            Text(
                text = "This is the only square that shows the menu. Give another square " +
                        "“Show menu” before changing this one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MenuRow("Tap", TapAction.entries, taps.zones[square], { it.label }) { action ->
            if (lastMenu && action != TapAction.MENU) return@MenuRow
            onChange(
                taps.copy(zones = taps.zones.mapIndexed { i, old -> if (i == square) action else old })
            )
        }
    }

    SwitchRow("Bookmark in the top corner", taps.corner) { onChange(taps.copy(corner = it)) }

    SwitchRow("Use in Scroll mode too", taps.inScroll) { onChange(taps.copy(inScroll = it)) }
    Text(
        text = if (taps.inScroll) "In Scroll mode, Next and Back move by one screen."
        else "In Scroll mode, a tap anywhere shows the menu.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    TextButton(
        onClick = { onChange(TapPreferences()) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Default.RestartAlt, contentDescription = null)
        Text("Reset screen taps", modifier = Modifier.padding(start = 8.dp))
    }
}
