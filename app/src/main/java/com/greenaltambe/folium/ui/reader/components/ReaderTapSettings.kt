package com.greenaltambe.folium.ui.reader.components

import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.TapAction
import com.greenaltambe.folium.data.preferences.TapLayout
import com.greenaltambe.folium.data.preferences.TapPreferences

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
    TapAction.AUTO_SCROLL -> Icons.Default.KeyboardDoubleArrowDown
    TapAction.READ_ALOUD -> Icons.Default.RecordVoiceOver
    TapAction.NONE -> Icons.Default.Block
}

/** A picture of what taps do now, ready-made layouts to swap to, and the way into the editor. */
@Composable
internal fun TapSettings(
    taps: TapPreferences,
    onChange: (TapPreferences) -> Unit,
    onEditOnPage: () -> Unit,
) {
    ScreenPicture(taps, onEditOnPage)

    Text(
        text = TapLayout.entries.firstOrNull { it.zones == taps.zones }?.label ?: "Your own layout",
        style = MaterialTheme.typography.titleSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        TapLayout.entries.forEach { layout ->
            LayoutPicture(layout, used = taps.zones == layout.zones) {
                onChange(taps.copy(zones = layout.zones))
            }
        }
    }

    SwitchRow("Bookmark in the top corner", taps.corner) { onChange(taps.copy(corner = it)) }
    SwitchRow("Use in Scroll mode too", taps.inScroll) { onChange(taps.copy(inScroll = it)) }

    SettingsGroup("Volume keys", Icons.AutoMirrored.Filled.VolumeUp) {
        // "nothing" for a volume key means it keeps its usual job
        val name = { action: TapAction ->
            if (action == TapAction.NONE) "Change volume" else action.label
        }
        MenuRow("Volume up", TapAction.entries, taps.volumeUp, name) {
            onChange(taps.copy(volumeUp = it))
        }
        MenuRow("Volume down", TapAction.entries, taps.volumeDown, name) {
            onChange(taps.copy(volumeDown = it))
        }
    }

    TextButton(
        onClick = { onChange(TapPreferences()) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Default.RestartAlt, contentDescription = null)
        Text("Reset controls", modifier = Modifier.padding(start = 8.dp))
    }
}

// a small phone screen showing each area with its picture; tapping it opens the full editor
@Composable
private fun ScreenPicture(taps: TapPreferences, onClick: () -> Unit) {
    val names = remember(taps.zones) { namedSquares(taps.zones) }
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(180.dp, 300.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                .clickable(onClickLabel = "Change on the full screen", onClick = onClick),
        ) {
            Column(Modifier.fillMaxSize()) {
                taps.zones.chunked(3).forEachIndexed { row, actions ->
                    Row(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        actions.forEachIndexed { column, action ->
                            val index = row * 3 + column
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(tintOf(action).copy(alpha = 0.3f)),
                            ) {
                                if (index in names) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(tapIcon(action), contentDescription = null)
                                        Text(
                                            text = action.short,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (taps.corner) {
                Icon(
                    Icons.Default.Bookmark,
                    contentDescription = "Bookmark corner",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 10.dp),
                )
            }
        }
        FilledTonalButton(onClick = onClick) {
            Icon(Icons.Default.Edit, contentDescription = null, Modifier.size(18.dp))
            Text("Change areas", modifier = Modifier.padding(start = 8.dp))
        }
    }
}
