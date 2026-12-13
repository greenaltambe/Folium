package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.material3.FilledTonalButton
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
    TapAction.PREVIOUS_PAGE -> Ph.ArrowLeft
    TapAction.NEXT_PAGE -> Ph.ArrowRight
    TapAction.MENU -> Ph.List
    TapAction.PREVIOUS_CHAPTER -> Ph.SkipBackFill
    TapAction.NEXT_CHAPTER -> Ph.SkipForwardFill
    TapAction.CONTENTS -> Ph.List
    TapAction.BOOKMARK -> Ph.BookmarkSimpleFill
    TapAction.SAVED -> Ph.BookmarksSimpleFill
    TapAction.SEARCH -> Ph.MagnifyingGlass
    TapAction.APPEARANCE -> Ph.Palette
    TapAction.DAY_NIGHT -> Ph.SunDim
    TapAction.SETTINGS -> Ph.Gear
    TapAction.LIBRARY -> Ph.House
    TapAction.AUTO_SCROLL -> Ph.CaretDoubleDown
    TapAction.READ_ALOUD -> Ph.UserSound
    TapAction.READING_RULER -> Ph.Ruler
    TapAction.STATUS_BAR -> Ph.Info
    TapAction.PAGES_MODE -> Ph.BookOpenText
    TapAction.TEXT_BIGGER -> Ph.Plus
    TapAction.TEXT_SMALLER -> Ph.Minus
    TapAction.KEEP_AWAKE -> Ph.Coffee
    TapAction.TAKE_BREAK -> Ph.PersonSimpleTaiChi
    TapAction.NONE -> Ph.Prohibit
}

/** A picture of what taps do now, ready-made layouts to swap to, and the way into the editor. */
@Composable
internal fun TapSettings(
    taps: TapPreferences,
    onChange: (TapPreferences) -> Unit,
    onEditOnPage: () -> Unit,
) {
    ScreenPicture(taps, onEditOnPage)

    if (TapLayout.entries.none { it.zones == taps.zones }) {
        Text(
            text = "Using your own layout",
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // four to a line, each with its name, so none is told apart by colour alone
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        TapLayout.entries.chunked(4).forEach { layouts ->
            Row(Modifier.fillMaxWidth()) {
                layouts.forEach { layout ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        LayoutPicture(
                            layout, used = taps.zones == layout.zones, DpSize(48.dp, 68.dp),
                        ) {
                            onChange(taps.copy(zones = layout.zones))
                        }
                        Text(
                            text = layout.label,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            // the picture already says it to a screen reader
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }
            }
        }
    }

    RowGroup {
        SwitchRow("Tap top corner to bookmark", taps.corner) { onChange(taps.copy(corner = it)) }
        SwitchRow("Use these taps when scrolling", taps.inScroll) { onChange(taps.copy(inScroll = it)) }
    }

    ResetButton("Reset screen taps") {
        onChange(TapPreferences(volumeUp = taps.volumeUp, volumeDown = taps.volumeDown))
    }
}

// "nothing" leaves the key changing the volume, so it is drawn as that
private fun keyIcon(action: TapAction) =
    if (action == TapAction.NONE) Ph.SpeakerHigh else tapIcon(action)

@Composable
internal fun VolumeKeySettings(taps: TapPreferences, onChange: (TapPreferences) -> Unit) {
    // "nothing" for a volume key means it keeps its usual job
    val name = { action: TapAction ->
        if (action == TapAction.NONE) "Change volume" else action.label
    }
    RowGroup {
        MenuRow("Volume up", TapAction.entries, taps.volumeUp, name, icon = ::keyIcon) {
            onChange(taps.copy(volumeUp = it))
        }
        MenuRow("Volume down", TapAction.entries, taps.volumeDown, name, icon = ::keyIcon) {
            onChange(taps.copy(volumeDown = it))
        }
    }
    ResetButton("Reset volume keys") {
        val defaults = TapPreferences()
        onChange(taps.copy(volumeUp = defaults.volumeUp, volumeDown = defaults.volumeDown))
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
                .size(150.dp, 230.dp)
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
                    Ph.BookmarkSimpleFill,
                    contentDescription = "Bookmark corner",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 10.dp),
                )
            }
        }
        FilledTonalButton(onClick = onClick) {
            Icon(Ph.PencilSimple, contentDescription = null, Modifier.size(18.dp))
            Text("Change areas", modifier = Modifier.padding(start = 8.dp))
        }
    }
}
