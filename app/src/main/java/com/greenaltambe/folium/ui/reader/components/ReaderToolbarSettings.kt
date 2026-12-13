package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.ReadingPreferences
import com.greenaltambe.folium.data.preferences.TOOLBAR_MOST
import com.greenaltambe.folium.data.preferences.TapAction
import com.greenaltambe.folium.data.preferences.toolbarChoices
import com.greenaltambe.folium.data.preferences.toolbarGroups

/** The bar as it will be. */
@Composable
internal fun ToolbarPreview(reading: ReadingPreferences, modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription =
                    "The bar: " + (reading.toolbar.map { it.label } + "Settings").joinToString()
            },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                reading.toolbar.forEach { Icon(tapIcon(it), contentDescription = null) }
                Icon(Icons.Default.Settings, contentDescription = null)
            }
        }
    }
}

/** Which buttons the bottom bar has, and in what order. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ToolbarSettings(reading: ReadingPreferences, onChange: (ReadingPreferences) -> Unit) {
    val chosen = reading.toolbar
    val full = chosen.size >= TOOLBAR_MOST

    val others = toolbarChoices - chosen.toSet()
    RowGroup {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp),
        ) {
            Text(
                text = "My buttons (${chosen.size + 1} of ${TOOLBAR_MOST + 1})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            var adding by remember { mutableStateOf(false) }
            Box {
                FilledTonalIconButton(
                    onClick = { adding = true },
                    shapes = IconButtonDefaults.shapes(),
                    enabled = !full && others.isNotEmpty(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add a button")
                }
                DropdownMenu(expanded = adding, onDismissRequest = { adding = false }) {
                    // under headings, as there are many
                    toolbarGroups.forEach { (group, actions) ->
                        val left = actions.filter { it in others }
                        if (left.isEmpty()) return@forEach
                        Text(
                            text = group,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(start = 12.dp, top = 8.dp, bottom = 4.dp)
                                .semantics { heading() },
                        )
                        left.forEach { action ->
                            DropdownMenuItem(
                                text = { Text(action.label) },
                                leadingIcon = { Icon(tapIcon(action), contentDescription = null) },
                                onClick = {
                                    adding = false
                                    onChange(reading.copy(toolbar = chosen + action))
                                },
                            )
                        }
                    }
                }
            }
        }
        // says why the plus is off, where it is
        Text(
            text = if (full) "The bar is full. Remove one to add another."
            else "Drag a handle to reorder.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        DragList(
            items = chosen.map { it.name to it.label },
            onOrder = { names ->
                onChange(reading.copy(toolbar = names.map { TapAction.valueOf(it) }))
            },
            handleFirst = true,
            leading = { name ->
                Icon(
                    tapIcon(TapAction.valueOf(name)),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(20.dp),
                )
            },
        ) { name ->
            val action = TapAction.valueOf(name)
            val at = chosen.indexOf(action)
            var menu by remember { mutableStateOf(false) }
            fun moveTo(to: Int) {
                val order = chosen.toMutableList()
                order.add(to, order.removeAt(at))
                onChange(reading.copy(toolbar = order))
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "More for ${action.label}",
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    @Composable
                    fun item(label: String, run: () -> Unit) = DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            menu = false
                            run()
                        },
                    )
                    if (at > 0) item("Move up") { moveTo(at - 1) }
                    if (at < chosen.lastIndex) item("Move down") { moveTo(at + 1) }
                    item("Remove") { onChange(reading.copy(toolbar = chosen - action)) }
                }
            }
        }
        // the one that stays put, so there is always a way back here
        if (chosen.isNotEmpty()) HorizontalDivider(Modifier.padding(horizontal = 12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 48.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Icon(
                Icons.Default.Settings,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(20.dp),
            )
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Always last",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    ResetButton("Reset bottom bar") {
        onChange(reading.copy(toolbar = ReadingPreferences().toolbar))
    }
}
