package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.unit.DpSize
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.ui.draw.drawBehind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.TapAction
import com.greenaltambe.folium.data.preferences.TapLayout
import com.greenaltambe.folium.data.preferences.TapPreferences

// one colour each for going back, going on and the menu, and one for everything else
internal fun tintOf(action: TapAction) = when (action) {
    TapAction.PREVIOUS_PAGE, TapAction.PREVIOUS_CHAPTER -> Color(0xFFC0A030)
    TapAction.NEXT_PAGE, TapAction.NEXT_CHAPTER -> Color(0xFF4A6FD0)
    TapAction.MENU -> Color(0xFF707070)
    TapAction.NONE -> Color.Transparent
    else -> Color(0xFF2E9E7A)
}

/** The tap areas drawn over the page itself, at their real size, to be changed in place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderTapEditor(
    taps: TapPreferences,
    onChange: (TapPreferences) -> Unit,
    onDone: () -> Unit,
) {
    BackHandler(onBack = onDone)
    var open by remember { mutableStateOf<Int?>(null) } // the square whose list is out
    val menus = taps.zones.count { it == TapAction.MENU }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val names = remember(taps.zones) { namedSquares(taps.zones) }
        // the page stays just visible underneath, so the names stand clear of its text
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
        ) {
            taps.zones.chunked(3).forEachIndexed { row, actions ->
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    actions.forEachIndexed { column, action ->
                        val index = row * 3 + column
                        val right = column < 2 && taps.zones[index + 1] != action
                        val below = row < 2 && taps.zones[index + 3] != action
                        Box(
                            // the panel covers the foot of the screen: keep the bottom names clear
                            contentAlignment = if (row == 2) Alignment.TopCenter else Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(tintOf(action).copy(alpha = 0.4f))
                                // the one being changed lights up
                                .background(Color.White.copy(alpha = if (open == index) 0.25f else 0f))
                                .drawBehind {
                                    val line = Color.White.copy(alpha = 0.6f)
                                    val width = 1.dp.toPx()
                                    if (right) {
                                        drawLine(line, Offset(size.width, 0f), Offset(size.width, size.height), width)
                                    }
                                    if (below) {
                                        drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), width)
                                    }
                                }
                                .clickable(role = Role.DropdownList, onClickLabel = "Change") {
                                    open = index
                                }
                                .semantics { contentDescription = action.label },
                        ) {
                            Box(Modifier.padding(top = if (row == 2) 32.dp else 0.dp)) {
                                if (index in names) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(tapIcon(action), contentDescription = null, tint = Color.White)
                                        Text(
                                            text = action.short,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                        )
                                    }
                                }
                                DropdownMenu(expanded = open == index, onDismissRequest = { open = null }) {
                                    // the menu is how these settings are reached: one square keeps it
                                    val lastMenu = action == TapAction.MENU && menus == 1
                                    if (lastMenu) {
                                        Text(
                                            text = "Give another square “Show menu” first",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        )
                                    }
                                    TapAction.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            leadingIcon = {
                                                Icon(tapIcon(option), contentDescription = null)
                                            },
                                            trailingIcon = {
                                                if (option == action) {
                                                    Icon(Icons.Default.Check, "Selected")
                                                }
                                            },
                                            enabled = !lastMenu || option == action,
                                            onClick = {
                                                onChange(
                                                    taps.copy(
                                                        zones = taps.zones.mapIndexed { i, old ->
                                                            if (i == index) option else old
                                                        }
                                                    )
                                                )
                                                open = null
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (taps.corner) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(maxWidth * TapPreferences.CORNER_WIDTH, maxHeight * TapPreferences.CORNER_HEIGHT)
                    .background(MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f)),
            ) {
                Icon(
                    Icons.Default.Bookmark,
                    contentDescription = "Bookmark corner",
                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                .padding(12.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = TapLayout.entries.firstOrNull { it.zones == taps.zones }?.label
                                ?: "Your own",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Tap the screen to change a spot",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconToggleButton(
                        checked = taps.corner,
                        onCheckedChange = { onChange(taps.copy(corner = it)) },
                    ) {
                        Icon(
                            if (taps.corner) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark corner",
                        )
                    }
                    Button(onClick = onDone) { Text("Done") }
                }
            }
        }
    }
}

// The square that carries each area's name: of those that touch and do the same, the middle one
internal fun namedSquares(zones: List<TapAction>): Set<Int> {
    val seen = mutableSetOf<Int>()
    return zones.indices.mapNotNull { start ->
        if (start in seen) return@mapNotNull null
        val area = mutableListOf(start)
        seen += start
        var next = 0
        while (next < area.size) {
            val at = area[next++]
            listOfNotNull(
                (at - 1).takeIf { at % 3 > 0 },
                (at + 1).takeIf { at % 3 < 2 },
                (at - 3).takeIf { at >= 3 },
                (at + 3).takeIf { at < 6 },
            ).filter { it !in seen && zones[it] == zones[start] }.forEach {
                seen += it
                area += it
            }
        }
        val row = area.map { it / 3 }.average()
        val column = area.map { it % 3 }.average()
        area.minByOrNull { (it / 3 - row) * (it / 3 - row) + (it % 3 - column) * (it % 3 - column) }
    }.toSet()
}

// a little screen showing a ready-made layout
@Composable
internal fun LayoutPicture(
    layout: TapLayout,
    used: Boolean,
    box: DpSize = DpSize(34.dp, 52.dp),
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Canvas(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = layout.label }
            .size(box)
            .border(
                if (used) 2.5.dp else 1.dp,
                if (used) colors.primary else colors.outlineVariant,
                RoundedCornerShape(6.dp),
            )
            .padding(4.dp)
    ) {
        val cell = Size(size.width / 3, size.height / 3)
        layout.zones.forEachIndexed { index, action ->
            drawRect(
                color = tintOf(action).copy(alpha = 0.75f),
                topLeft = Offset(index % 3 * cell.width, index / 3 * cell.height),
                size = cell,
            )
        }
    }
}
