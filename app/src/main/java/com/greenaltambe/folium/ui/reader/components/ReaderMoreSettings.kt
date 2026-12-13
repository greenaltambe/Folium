package com.greenaltambe.folium.ui.reader.components

import androidx.compose.runtime.LaunchedEffect
import com.greenaltambe.folium.data.preferences.ReadingPreferences
import com.greenaltambe.folium.data.preferences.TapPreferences
import androidx.compose.material.icons.filled.LineWeight
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.RadioButton
import androidx.compose.material3.LeadingIconTab
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Rectangle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.FontDownload
import com.greenaltambe.folium.data.preferences.ReaderFonts
import com.greenaltambe.folium.data.preferences.ReaderFont
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.StatusAction
import com.greenaltambe.folium.data.preferences.StatusBarPreferences
import com.greenaltambe.folium.data.preferences.StatusClock
import com.greenaltambe.folium.data.preferences.StatusItem
import com.greenaltambe.folium.data.preferences.StatusSlot

private val places = listOf("Left", "Middle", "Right")

/** Settings for the app around the book, as opposed to how the text itself looks. */
@Composable
internal fun ReaderMoreSettings(
    visible: Boolean,
    statusBar: StatusBarPreferences,
    info: StatusInfo,
    importedFonts: List<ReaderFont>,
    pageColor: Color,
    textColor: Color,
    onChange: (StatusBarPreferences) -> Unit,
    taps: TapPreferences,
    onTapsChange: (TapPreferences) -> Unit,
    onEditTapsOnPage: () -> Unit,
    reading: ReadingPreferences,
    onReadingChange: (ReadingPreferences) -> Unit,
    paged: Boolean,
    onReadAloud: () -> Unit,
    onAutoScroll: () -> Unit,
    openOnReading: Boolean,
    onDismiss: () -> Unit,
) {
    var section by rememberSaveable { mutableIntStateOf(0) } // status bar, or screen taps
    LaunchedEffect(visible) { if (visible && openOnReading) section = 2 }
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.8f,
        header = { SheetTitle("Settings") },
    ) {
        SlidingTabs(
            titles = listOf("Status bar", "Controls", "Reading", "Dictionary"),
            selected = section,
            onSelected = { section = it },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        if (section != 0) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                when (section) {
                    1 -> TapSettings(taps, onTapsChange, onEditTapsOnPage)
                    2 -> ReadingSettings(
                        reading, onReadingChange, paged, onReadAloud, onAutoScroll,
                        pageColor, textColor,
                    )
                    else -> DictionarySettings()
                }
            }
            return@ReaderSheet
        }

        var tab by rememberSaveable { mutableIntStateOf(0) }
        // which place is being set up, shared by "Shows" and "Taps"
        var place by rememberSaveable { mutableIntStateOf(0) }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        ) {
            SwitchRow("Show status bar", statusBar.enabled) { onChange(statusBar.copy(enabled = it)) }
            AnimatedVisibility(
                visible = statusBar.enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // the real bar on the page's colours, always in view while changing it
                    Surface(
                        color = pageColor,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(16.dp),
                            ),
                    ) {
                        ReaderStatusBar(statusBar, info, textColor, onAction = {})
                    }
                    SecondaryTabRow(
                        selectedTabIndex = tab,
                        containerColor = Color.Transparent,
                    ) {
                        listOf(
                            "Shows" to Icons.Default.ViewColumn,
                            "Look" to Icons.Default.Palette,
                            "Taps" to Icons.Default.TouchApp,
                        ).forEachIndexed { index, (title, icon) ->
                            LeadingIconTab(
                                selected = tab == index,
                                onClick = { tab = index },
                                text = { Text(title) },
                                icon = { Icon(icon, contentDescription = null, Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }
        }

        if (!statusBar.enabled) return@ReaderSheet

        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val side = if (targetState > initialState) 1 else -1
                (slideInHorizontally { it * side / 4 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally { -it * side / 4 } + fadeOut(tween(90)))
            },
            label = "tab",
        ) { shown ->
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            ) {
                fun changeSlot(change: StatusSlot.() -> StatusSlot) = onChange(
                    statusBar.copy(
                        slots = statusBar.slots.mapIndexed { index, slot ->
                            if (index == place) slot.change() else slot
                        }
                    )
                )
                val slot = statusBar.slots[place]

                when (shown) {
                    0 -> {
                        Places(statusBar, place, { place = it }) { it.item.label }
                        SettingsGroup("${places[place]} shows", iconOf(slot.item)) {
                            SwitchRow("Show icon", slot.icon) { changeSlot { copy(icon = it) } }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.selectableGroup(),
                            ) {
                                StatusItem.entries.forEach { item ->
                                    RadioRow(item.label, iconOf(item), item == slot.item) {
                                        changeSlot { copy(item = item) }
                                    }
                                }
                            }
                        }
                    }

                    1 -> Look(statusBar, importedFonts, textColor, pageColor, onChange)

                    else -> {
                        Places(statusBar, place, { place = it }) { it.tap.label }
                        SettingsGroup("${places[place]} side", Icons.Default.TouchApp) {
                            MenuRow("Tap", StatusAction.entries, slot.tap, { it.label }) {
                                changeSlot { copy(tap = it) }
                            }
                            MenuRow("Touch and hold", StatusAction.entries, slot.hold, { it.label }) {
                                changeSlot { copy(hold = it) }
                            }
                        }
                    }
                }

                TextButton(
                    onClick = { onChange(StatusBarPreferences()) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Text("Reset status bar", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun Look(
    bar: StatusBarPreferences,
    importedFonts: List<ReaderFont>,
    textColor: Color,
    pageColor: Color,
    onChange: (StatusBarPreferences) -> Unit,
) {
    MenuRow("Position", listOf(false, true), bar.atTop, { if (it) "Top" else "Bottom" }) {
        onChange(bar.copy(atTop = it))
    }

    SettingsGroup("Size and space", Icons.Default.Height) {
        fun size(value: Int) = onChange(bar.copy(textSize = value.coerceIn(9, 20)))
        fun sides(value: Int) = onChange(bar.copy(sideMargin = value.coerceIn(0, 80)))
        fun space(value: Int) = onChange(bar.copy(padding = value.coerceIn(0, 24)))
        val defaults = StatusBarPreferences()
        Stepper(
            Icons.Default.FormatSize, "Text size", "${bar.textSize}", bar.textSize.toDouble(),
            onDecrease = { size(bar.textSize - 1) },
            onIncrease = { size(bar.textSize + 1) },
            onReset = { size(defaults.textSize) },
        )
        Stepper(
            Icons.Default.SwapHoriz, "Sides", "${bar.sideMargin}", bar.sideMargin.toDouble(),
            onDecrease = { sides(bar.sideMargin - 4) },
            onIncrease = { sides(bar.sideMargin + 4) },
            onReset = { sides(defaults.sideMargin) },
        )
        Stepper(
            Icons.Default.Height, "Thickness", "${bar.padding}", bar.padding.toDouble(),
            onDecrease = { space(bar.padding - 2) },
            onIncrease = { space(bar.padding + 2) },
            onReset = { space(defaults.padding) },
        )
        // plus is up, wherever the bar is
        fun raise(value: Int) = onChange(bar.copy(raise = value.coerceIn(-48, 120)))
        Stepper(
            Icons.Default.SwapVert, "Up / down", "${bar.raise}", bar.raise.toDouble(),
            onDecrease = { raise(bar.raise - 4) },
            onIncrease = { raise(bar.raise + 4) },
            onReset = { raise(defaults.raise) },
        )
    }

    SwitchRow("Match the book's text", bar.matchBook) { onChange(bar.copy(matchBook = it)) }

    // with the book's look copied there is nothing left to choose here
    AnimatedVisibility(
        visible = !bar.matchBook,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val fonts = listOf(StatusBarPreferences.PHONE_FONT, StatusBarPreferences.BOOK_FONT) +
                    (ReaderFonts.all + importedFonts).map { it.cssName }
            MenuRow(
                label = "Font",
                options = fonts,
                selected = bar.font,
                name = {
                    when (it) {
                        StatusBarPreferences.PHONE_FONT -> "Phone's"
                        StatusBarPreferences.BOOK_FONT -> "Same as book"
                        else -> it
                    }
                },
                font = { rememberReaderFontFamily(it) },
            ) { onChange(bar.copy(font = it)) }

            SettingsGroup("Text colour", Icons.Default.Palette) {
                Swatches(
                    colors = listOf(textColor.copy(alpha = 0.65f), textColor) + statusColors,
                    names = listOf("Soft text", "Full text") + colorNames,
                    custom = Color(bar.customColor),
                    selected = bar.color,
                    pageColor = pageColor,
                    onSelected = { onChange(bar.copy(color = it)) },
                )
                AnimatedVisibility(visible = bar.color == StatusBarPreferences.CUSTOM_TEXT) {
                    ColorPicker(bar.customColor) { onChange(bar.copy(customColor = it)) }
                }
                SwitchRow("Bold", bar.bold) { onChange(bar.copy(bold = it)) }
            }
        }
    }

    SettingsGroup("Background band", Icons.Default.Rectangle) {
        SwitchRow("Show band", bar.tinted) { onChange(bar.copy(tinted = it)) }
        if (bar.tinted) {
            Swatches(
                colors = listOf(textColor) + statusColors,
                names = listOf("Text colour") + colorNames,
                custom = Color(bar.bandCustomColor),
                selected = bar.bandColor,
                pageColor = pageColor,
                onSelected = { onChange(bar.copy(bandColor = it)) },
            )
            if (bar.bandColor == StatusBarPreferences.CUSTOM_BAND) {
                ColorPicker(bar.bandCustomColor) { onChange(bar.copy(bandCustomColor = it)) }
            }
            fun strength(value: Int) = onChange(bar.copy(bandStrength = value.coerceIn(5, 100)))
            Stepper(
                Icons.Default.Opacity, "Strength", "${bar.bandStrength}%",
                bar.bandStrength.toDouble(),
                onDecrease = { strength(bar.bandStrength - 5) },
                onIncrease = { strength(bar.bandStrength + 5) },
                onReset = { strength(StatusBarPreferences().bandStrength) },
            )
            MenuRow(
                "Shape", listOf(false, true), bar.bandRounded,
                { if (it) "Rounded" else "Edge to edge" },
            ) { onChange(bar.copy(bandRounded = it)) }
        }
    }

    SettingsGroup("Progress", Icons.Default.LinearScale) {
        SwitchRow("Progress line", bar.progressLine) { onChange(bar.copy(progressLine = it)) }
        if (bar.progressLine) {
            fun thickness(value: Int) = onChange(bar.copy(progressThickness = value.coerceIn(1, 8)))
            Stepper(
                Icons.Default.LineWeight, "Thickness", "${bar.progressThickness}",
                bar.progressThickness.toDouble(),
                onDecrease = { thickness(bar.progressThickness - 1) },
                onIncrease = { thickness(bar.progressThickness + 1) },
                onReset = { thickness(StatusBarPreferences().progressThickness) },
            )
        }
    }

    SettingsGroup("Clock", Icons.Default.Schedule) {
        MenuRow("Format", StatusClock.entries, bar.clock, { it.label }) {
            onChange(bar.copy(clock = it))
        }
    }
}

private val colorNames = listOf("Blue", "Green", "Amber", "Red")

// ready colours on the page's own colour, and one more for any colour at all
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Swatches(
    colors: List<Color>,
    names: List<String>,
    custom: Color,
    selected: Int, // colors.size = the custom one
    pageColor: Color,
    onSelected: (Int) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        (colors + custom).forEachIndexed { index, color ->
            val isCustom = index == colors.size
            BouncyChip(
                selected = selected == index,
                onClick = { onSelected(index) },
                horizontalPadding = 0.dp,
                minHeight = 48.dp,
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = if (isCustom) "Custom colour" else names[index]
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(pageColor)
                        .padding(if (isCustom) 0.dp else 5.dp)
                        .clip(CircleShape)
                        .background(color),
                ) {
                    if (isCustom) {
                        Icon(
                            Icons.Default.Colorize,
                            contentDescription = null,
                            tint = if (color.luminance() > 0.4f) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

// hue, saturation and lightness, or a hex code
@Composable
internal fun ColorPicker(color: Int, onColor: (Int) -> Unit) {
    // the sliders keep their own numbers: a grey has no hue to read back
    var hsl by remember {
        mutableStateOf(FloatArray(3).also { ColorUtils.colorToHSL(color, it) }.toList())
    }
    fun colorOf(hue: Float, saturation: Float, lightness: Float) =
        ColorUtils.HSLToColor(floatArrayOf(hue, saturation, lightness))
    fun set(index: Int, value: Float) {
        hsl = hsl.toMutableList().also { it[index] = value }
        onColor(colorOf(hsl[0], hsl[1], hsl[2]))
    }
    val (hue, saturation, lightness) = hsl

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GradientSlider(
            label = "Hue",
            value = hue,
            range = 0f..360f,
            track = List(7) { Color(colorOf((it * 60f) % 360f, 0.8f, 0.55f)) },
        ) { set(0, it) }
        GradientSlider(
            label = "Saturation",
            value = saturation,
            range = 0f..1f,
            track = listOf(Color(colorOf(hue, 0f, lightness)), Color(colorOf(hue, 1f, lightness))),
        ) { set(1, it) }
        GradientSlider(
            label = "Lightness",
            value = lightness,
            range = 0f..1f,
            track = List(3) { Color(colorOf(hue, saturation, it / 2f)) },
        ) { set(2, it) }
        HexField("Hex code", color, Modifier.fillMaxWidth()) {
            hsl = FloatArray(3).also { values -> ColorUtils.colorToHSL(it, values) }.toList()
            onColor(it)
        }
    }
}

// the three places drawn where they are on the bar, each saying what it holds
@Composable
private fun Places(
    bar: StatusBarPreferences,
    selected: Int,
    onSelected: (Int) -> Unit,
    holds: (StatusSlot) -> String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Choose a side to change", style = MaterialTheme.typography.titleSmall)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            places.forEachIndexed { index, name ->
                BouncyChip(
                    selected = index == selected,
                    onClick = { onSelected(index) },
                    horizontalPadding = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            this.selected = index == selected
                            role = Role.Tab
                        },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(name, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = holds(bar.slots[index]),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// A line that squeezes and squares off while pressed, then springs back, like the app's buttons.
// [action] adds what pressing it does.
@Composable
internal fun BouncyRow(
    color: Color,
    action: Modifier.(MutableInteractionSource) -> Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 24.dp,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "corner",
    )
    val fill by animateColorAsState(color, label = "fill")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .action(interactionSource)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        content = content,
    )
}

// one of a list: the whole line is the radio button
@Composable
private fun RadioRow(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    // the chosen one's picture pops out
    val size by animateFloatAsState(
        targetValue = if (selected) 1.25f else 1f,
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        label = "icon",
    )
    val colors = MaterialTheme.colorScheme
    val indication = LocalIndication.current
    BouncyRow(
        color = if (selected) colors.secondaryContainer else Color.Transparent,
        action = {
            selectable(selected, it, indication, role = Role.RadioButton, onClick = onClick)
        },
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = size
                    scaleY = size
                },
        )
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        RadioButton(selected = selected, onClick = null)
    }
}

// a setting's name and its current value; tapping the line opens the list
@Composable
internal fun <T> MenuRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    font: @Composable (T) -> FontFamily? = { null },
    onSelected: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    // the arrow turns over while the list is out
    val turn by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
        label = "arrow",
    )
    val indication = LocalIndication.current
    Box {
        BouncyRow(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            action = {
                clickable(it, indication, role = Role.DropdownList, onClickLabel = "Change") {
                    open = true
                }
            },
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                text = name(selected),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = font(selected),
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.graphicsLayer { rotationZ = turn },
            )
        }
        // opens at the value's end of the line
        Box(modifier = Modifier.align(Alignment.BottomEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(name(option), fontFamily = font(option)) },
                        trailingIcon = {
                            if (option == selected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected")
                            }
                        },
                        onClick = {
                            onSelected(option)
                            open = false
                        },
                    )
                }
            }
        }
    }
}

// the whole line is the switch
@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val indication = LocalIndication.current
    BouncyRow(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        action = {
            toggleable(checked, it, indication, role = Role.Switch, onValueChange = onChange)
        },
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = {
                // the tick pops in as it turns on
                AnimatedVisibility(checked, enter = scaleIn(), exit = scaleOut()) {
                    Icon(Icons.Default.Check, contentDescription = null, Modifier.size(16.dp))
                }
            },
        )
    }
}
