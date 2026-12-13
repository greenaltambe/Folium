package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.theme.fadeThrough
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.CallToAction
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.CompositionLocalProvider
import com.greenaltambe.folium.data.preferences.TapLayout
import com.greenaltambe.folium.data.preferences.TapAction
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.ui.graphics.vector.ImageVector
import com.greenaltambe.folium.data.preferences.ReaderFonts
import com.greenaltambe.folium.data.preferences.ReaderFont
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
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

// the pages of the settings sheet; HOME is the list that leads to the others
private enum class Page(val title: String) {
    HOME("Settings"),
    STATUS("Status bar"),
    BOTTOM_BAR("Bottom bar"),
    RULER("Reading ruler"),
    TAPS("Screen taps"),
    VOLUME("Volume keys"),
    SCREEN("Screen and breaks"),
    DICTIONARY("Dictionary"),
    ADD_DICTIONARIES("Add dictionaries"),
    STATUS_PART("Status bar part"), // titled by the part in hand
    STATUS_TEXT("Text"),
    STATUS_SIZE("Size and spacing"),
    STATUS_BAND("Background band"),
    STATUS_LINE("Progress line"),
    RULER_LOOK("Colour and shading"),
}

private val statusPages =
    setOf(Page.STATUS_PART, Page.STATUS_TEXT, Page.STATUS_SIZE, Page.STATUS_BAND, Page.STATUS_LINE)

// where the back arrow leads
private val Page.parent
    get() = when (this) {
        Page.ADD_DICTIONARIES -> Page.DICTIONARY
        in statusPages -> Page.STATUS
        Page.RULER_LOOK -> Page.RULER
        else -> Page.HOME
    }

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
    onDismiss: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    var place by rememberSaveable { mutableIntStateOf(0) } // the part of the status bar in hand
    // keeps how far each page was scrolled, for coming back to it
    val pages = rememberSaveableStateHolder()
    fun back() {
        pages.removeState(page) // so it starts at the top the next time it is opened
        page = page.parent
    }
    // each opening starts from the list
    LaunchedEffect(visible) {
        if (visible) {
            Page.entries.forEach { pages.removeState(it) }
            page = Page.HOME
        }
    }

    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.92f,
        closeFromTopOnly = true,
        header = {
            if (page != Page.HOME) {
                IconButton(onClick = { back() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to ${page.parent.title}",
                    )
                }
            }
            SheetTitle(if (page == Page.STATUS_PART) "${places[place]} part" else page.title)
        },
    ) {
        BackHandler(enabled = page != Page.HOME) { back() }
        if ((page == Page.STATUS || page in statusPages) && statusBar.enabled) {
            StatusPreview(
                statusBar, info, pageColor, textColor,
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        AnimatedContent(
            targetState = page,
            // further in comes from the right, and back the other way
            transitionSpec = {
                val side = if (targetState.ordinal < initialState.ordinal) -1 else 1
                fadeThrough(side)
            },
            label = "page",
        ) { shown ->
            pages.SaveableStateProvider(shown) {
                CompositionLocalProvider(LocalCardGroups provides true) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        // what is being set up stays in sight while its options scroll under it
                        val pinned = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                        when {
                            (shown == Page.RULER || shown == Page.RULER_LOOK) && reading.ruler ->
                                RulerPreview(reading, pageColor, textColor, pinned)

                            shown == Page.BOTTOM_BAR -> ToolbarPreview(reading, pinned)
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        ) {
                            when (shown) {
                                Page.HOME -> Home(
                                    statusBar, taps, reading, paged, onReadAloud, onAutoScroll
                                ) { page = it }

                                Page.STATUS -> StatusBarPage(
                                    statusBar, importedFonts, onChange,
                                    onPart = {
                                        place = it
                                        page = Page.STATUS_PART
                                    },
                                ) { page = it }

                                Page.STATUS_PART -> StatusPart(statusBar, place, onChange)
                                Page.STATUS_TEXT -> StatusText(
                                    statusBar, importedFonts, textColor, pageColor, onChange
                                )

                                Page.STATUS_SIZE -> StatusSize(statusBar, onChange)
                                Page.STATUS_BAND -> StatusBand(statusBar, textColor, pageColor, onChange)
                                Page.STATUS_LINE -> StatusLine(statusBar, onChange)

                                Page.BOTTOM_BAR -> ToolbarSettings(reading, onReadingChange)
                                Page.RULER -> RulerPage(
                                    reading, onReadingChange, pageColor, textColor
                                ) { page = Page.RULER_LOOK }

                                Page.RULER_LOOK -> RulerLook(reading, onReadingChange, pageColor)
                                Page.TAPS -> TapSettings(taps, onTapsChange, onEditTapsOnPage)
                                Page.VOLUME -> VolumeKeySettings(taps, onTapsChange)
                                Page.SCREEN -> ScreenSettings(reading, onReadingChange)
                                Page.DICTIONARY, Page.ADD_DICTIONARIES -> DictionarySettings(
                                    adding = shown == Page.ADD_DICTIONARIES,
                                    onAdd = { page = Page.ADD_DICTIONARIES },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// what can be started, then every page with what it is set to now
@Composable
private fun Home(
    statusBar: StatusBarPreferences,
    taps: TapPreferences,
    reading: ReadingPreferences,
    paged: Boolean,
    onReadAloud: () -> Unit,
    onAutoScroll: () -> Unit,
    open: (Page) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StartButton("Read aloud", null, Icons.Default.RecordVoiceOver, onReadAloud)
        // says why it cannot be started, where it cannot
        StartButton(
            "Auto scroll", "Needs Scroll mode".takeIf { paged },
            Icons.Default.KeyboardDoubleArrowDown, onAutoScroll,
        )
    }

    @Composable
    fun Entry(page: Page, icon: ImageVector, now: String) =
        ActionRow(
            page.title, icon, detail = now,
            trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        ) { open(page) }

    val dictionaries = dictionarySummary()

    RowGroup("On screen") {
    Entry(
        Page.STATUS, Icons.Default.Info,
        if (!statusBar.enabled) "Off" else {
            val shows = statusBar.slots.map { it.item }.filter { it != StatusItem.NONE }
                .joinToString { it.label }
            listOf(if (statusBar.atTop) "Top" else "Bottom", shows)
                .filter { it.isNotEmpty() }.joinToString(" · ")
        },
    )
    val buttons = reading.toolbar.map { it.label } + "Settings"
    Entry(
        Page.BOTTOM_BAR, Icons.Default.CallToAction,
        if (buttons.size <= 3) buttons.joinToString()
        else "${buttons.take(2).joinToString()} and ${buttons.size - 2} more",
    )
    Entry(
        Page.RULER, Icons.Default.Straighten,
        if (reading.ruler) reading.rulerStyle.label else "Off",
    )

    }

    RowGroup("Controls") {
    Entry(
        Page.TAPS, Icons.Default.TouchApp,
        TapLayout.entries.firstOrNull { it.zones == taps.zones }?.let { "${it.label} layout" }
            ?: "Your own layout",
    )
    val keys = taps.volumeUp to taps.volumeDown
    Entry(
        Page.VOLUME, Icons.AutoMirrored.Filled.VolumeUp,
        when (keys) {
            TapAction.PREVIOUS_PAGE to TapAction.NEXT_PAGE -> "Turn pages"
            TapAction.NONE to TapAction.NONE -> "Change volume"
            else -> "${taps.volumeUp.short}, ${taps.volumeDown.short}"
        },
    )

    }

    RowGroup("Comfort") {
    Entry(
        Page.SCREEN, Icons.Default.Visibility,
        listOfNotNull(
            "Stays awake".takeIf { reading.keepAwake },
            "Brightness swipe".takeIf { reading.brightnessSwipe },
            "Breaks every ${reading.breakMinutes} min".takeIf { reading.breakReminder },
        ).joinToString(" · ").ifEmpty { "Nothing on" },
    )
    Entry(Page.DICTIONARY, Icons.AutoMirrored.Filled.MenuBook, dictionaries)
    }
}

@Composable
private fun RowScope.StartButton(
    label: String,
    unavailable: String?, // why not, or null when it can be started
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, contentDescription = null, Modifier.size(20.dp))
        Column(Modifier.padding(start = 8.dp)) {
            Text(label)
            if (unavailable != null) {
                Text(unavailable, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    val modifier = Modifier
        .weight(1f)
        .heightIn(min = 56.dp)
    // an empty outline, so it cannot pass for the one that works
    if (unavailable == null) {
        FilledTonalButton(onClick = onClick, modifier = modifier, content = content)
    } else {
        OutlinedButton(onClick = onClick, enabled = false, modifier = modifier, content = content)
    }
}

// the real bar on the page's own colours
@Composable
private fun StatusPreview(
    statusBar: StatusBarPreferences,
    info: StatusInfo,
    pageColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = pageColor,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            // only to look at: the parts are picked with the buttons below
            .clearAndSetSemantics { contentDescription = "Preview of the status bar" },
    ) {
        Box(Modifier.padding(vertical = 8.dp)) {
            ReaderStatusBar(statusBar, info, textColor, onAction = {})
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(Unit) { detectTapGestures { } }
            )
        }
    }
}

// an overview: what the three places hold, and the ways into how it looks
@Composable
private fun StatusBarPage(
    statusBar: StatusBarPreferences,
    importedFonts: List<ReaderFont>,
    onChange: (StatusBarPreferences) -> Unit,
    onPart: (Int) -> Unit,
    open: (Page) -> Unit,
) {
    RowGroup {
        SwitchRow("Show status bar", statusBar.enabled) { onChange(statusBar.copy(enabled = it)) }
        if (statusBar.enabled) {
            MenuRow(
                "Position", listOf(false, true), statusBar.atTop,
                { if (it) "Top" else "Bottom" },
            ) { onChange(statusBar.copy(atTop = it)) }
        }
    }
    if (!statusBar.enabled) return

    val more = Icons.AutoMirrored.Filled.KeyboardArrowRight
    RowGroup("What it shows") {
        places.forEachIndexed { index, name ->
            val slot = statusBar.slots[index]
            ActionRow(
                title = "$name: ${slot.item.label}",
                icon = null,
                detail = when {
                    slot.tap != StatusAction.NONE -> "Tap: ${slot.tap.label}"
                    slot.hold != StatusAction.NONE -> "Hold: ${slot.hold.label}"
                    else -> "Tapping does nothing"
                },
                trailing = more,
            ) { onPart(index) }
        }
    }

    RowGroup("Look") {
        ActionRow(
            "Text", icon = null,
            detail = if (statusBar.matchBook) "Same as the book"
            else fontName(statusBar.font) + if (statusBar.bold) ", bold" else "",
            trailing = more,
        ) { open(Page.STATUS_TEXT) }
        ActionRow(
            "Size and spacing", icon = null,
            detail = "Text size ${statusBar.textSize}",
            trailing = more,
        ) { open(Page.STATUS_SIZE) }
        OpenOrSwitchRow(
            "Background band", statusBar.tinted,
            onSwitch = { onChange(statusBar.copy(tinted = it)) },
        ) { open(Page.STATUS_BAND) }
        OpenOrSwitchRow(
            "Progress line", statusBar.progressLine,
            onSwitch = { onChange(statusBar.copy(progressLine = it)) },
        ) { open(Page.STATUS_LINE) }
    }

    ResetButton("Reset status bar") { onChange(StatusBarPreferences()) }
}

// an ordinary switch line with an arrow: the switch turns it on, the rest of the line opens its page
@Composable
private fun OpenOrSwitchRow(
    title: String,
    checked: Boolean,
    onSwitch: (Boolean) -> Unit,
    onOpen: () -> Unit,
) {
    val indication = LocalIndication.current
    BouncyRow(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        action = {
            clickable(it, indication, role = Role.Button, onClickLabel = "Open", onClick = onOpen)
        },
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onSwitch,
            thumbContent = {
                AnimatedVisibility(checked, enter = scaleIn(initialScale = 0.9f), exit = scaleOut(targetScale = 0.9f)) {
                    Icon(Icons.Default.Check, contentDescription = null, Modifier.size(16.dp))
                }
            },
            modifier = Modifier.semantics { contentDescription = title },
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

// one of the three places: what it shows, and what touching it does
@Composable
private fun StatusPart(
    statusBar: StatusBarPreferences,
    place: Int,
    onChange: (StatusBarPreferences) -> Unit,
) {
    fun changeSlot(change: StatusSlot.() -> StatusSlot) = onChange(
        statusBar.copy(
            slots = statusBar.slots.mapIndexed { index, slot ->
                if (index == place) slot.change() else slot
            }
        )
    )
    val slot = statusBar.slots[place]
    RowGroup {
        val itemName = { item: StatusItem ->
            if (item == StatusItem.BOOK_PAGE) "${item.label} (Pages mode)" else item.label
        }
        MenuRow(
            "Shows", StatusItem.entries, slot.item, itemName,
            // as the bar itself would have them, when icons are on
            icon = if (slot.icon) ::iconOf else null,
        ) {
            changeSlot { copy(item = it) }
        }
        if (slot.item != StatusItem.NONE) {
            SwitchRow("Show icon", slot.icon) { changeSlot { copy(icon = it) } }
        }
        // only where there is a time to write
        if (slot.item == StatusItem.TIME || slot.item == StatusItem.BATTERY_TIME) {
            MenuRow("Clock", StatusClock.entries, statusBar.clock, { it.label }) {
                onChange(statusBar.copy(clock = it))
            }
        }
    }
    RowGroup("Touching it") {
        MenuRow(
            "When tapped", StatusAction.entries, slot.tap, { it.label },
            icon = if (slot.icon) ::actionIcon else null,
        ) {
            changeSlot { copy(tap = it) }
        }
        MenuRow(
            "When held", StatusAction.entries, slot.hold, { it.label },
            icon = if (slot.icon) ::actionIcon else null,
        ) {
            changeSlot { copy(hold = it) }
        }
    }
}

// the same pictures these have on the bottom bar and in the tap areas
private fun actionIcon(action: StatusAction) = tapIcon(
    when (action) {
        StatusAction.NONE -> TapAction.NONE
        StatusAction.MENU -> TapAction.MENU
        StatusAction.CONTENTS -> TapAction.CONTENTS
        StatusAction.SAVED -> TapAction.SAVED
        StatusAction.BOOKMARK -> TapAction.BOOKMARK
        StatusAction.SEARCH -> TapAction.SEARCH
        StatusAction.APPEARANCE -> TapAction.APPEARANCE
        StatusAction.SETTINGS -> TapAction.SETTINGS
    }
)

private fun fontName(font: String) = when (font) {
    StatusBarPreferences.PHONE_FONT -> "Phone's"
    StatusBarPreferences.BOOK_FONT -> "Same as book"
    else -> font
}

@Composable
private fun StatusText(
    bar: StatusBarPreferences,
    importedFonts: List<ReaderFont>,
    textColor: Color,
    pageColor: Color,
    onChange: (StatusBarPreferences) -> Unit,
) {
    RowGroup {
        SwitchRow("Same style as the book", bar.matchBook) { onChange(bar.copy(matchBook = it)) }
        TransparencyStepper(bar.textFade) { onChange(bar.copy(textFade = it)) }
    }
    // with the book's look copied there is nothing left to choose here
    if (bar.matchBook) return

    val fonts = listOf(StatusBarPreferences.PHONE_FONT, StatusBarPreferences.BOOK_FONT) +
            (ReaderFonts.all + importedFonts).map { it.cssName }
    RowGroup {
        MenuRow(
            label = "Font",
            options = fonts,
            selected = bar.font,
            name = ::fontName,
            font = { rememberReaderFontFamily(it) },
        ) { onChange(bar.copy(font = it)) }
        SwitchRow("Bold", bar.bold) { onChange(bar.copy(bold = it)) }
    }
    RowGroup("Colour") {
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
    }
}

@Composable
private fun StatusSize(bar: StatusBarPreferences, onChange: (StatusBarPreferences) -> Unit) {
    RowGroup {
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
            Icons.Default.SwapHoriz, "Side margin", "${bar.sideMargin}", bar.sideMargin.toDouble(),
            onDecrease = { sides(bar.sideMargin - 4) },
            onIncrease = { sides(bar.sideMargin + 4) },
            onReset = { sides(defaults.sideMargin) },
        )
        Stepper(
            Icons.Default.Height, "Bar height", "${bar.padding}", bar.padding.toDouble(),
            onDecrease = { space(bar.padding - 2) },
            onIncrease = { space(bar.padding + 2) },
            onReset = { space(defaults.padding) },
        )
        // plus is up, wherever the bar is
        fun raise(value: Int) = onChange(bar.copy(raise = value.coerceIn(-48, 120)))
        Stepper(
            Icons.Default.SwapVert, "Raise", "${bar.raise}", bar.raise.toDouble(),
            onDecrease = { raise(bar.raise - 4) },
            onIncrease = { raise(bar.raise + 4) },
            onReset = { raise(defaults.raise) },
        )
    }
}

@Composable
private fun StatusBand(
    bar: StatusBarPreferences,
    textColor: Color,
    pageColor: Color,
    onChange: (StatusBarPreferences) -> Unit,
) {
    RowGroup {
        SwitchRow("Background band", bar.tinted) { onChange(bar.copy(tinted = it)) }
        if (bar.tinted) {
            Text(
                text = "Fill colour",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            )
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
            // saved as how strong it is, shown the same way round as the others
            val clear = 100 - bar.bandStrength
            fun fill(value: Int) = onChange(bar.copy(bandStrength = 100 - value.coerceIn(0, 95)))
            Stepper(
                Icons.Default.Opacity, "Transparency", "$clear%", clear.toDouble(),
                onDecrease = { fill(clear - 5) },
                onIncrease = { fill(clear + 5) },
                onReset = { fill(100 - StatusBarPreferences().bandStrength) },
            )
            MenuRow(
                "Shape", listOf(false, true), bar.bandRounded,
                { if (it) "Rounded" else "Edge to edge" },
            ) { onChange(bar.copy(bandRounded = it)) }
        }
    }
    if (!bar.tinted) return

    RowGroup("Border") {
        SwitchRow("Show border", bar.bandBorder) { onChange(bar.copy(bandBorder = it)) }
        if (bar.bandBorder) {
            Swatches(
                colors = listOf(textColor) + statusColors,
                names = listOf("Text colour") + colorNames,
                custom = Color(bar.borderCustomColor),
                selected = bar.borderColor,
                pageColor = pageColor,
                onSelected = { onChange(bar.copy(borderColor = it)) },
            )
            if (bar.borderColor == StatusBarPreferences.CUSTOM_BAND) {
                ColorPicker(bar.borderCustomColor) { onChange(bar.copy(borderCustomColor = it)) }
            }
            TransparencyStepper(bar.borderFade) { onChange(bar.copy(borderFade = it)) }
        }
    }
}

@Composable
private fun StatusLine(bar: StatusBarPreferences, onChange: (StatusBarPreferences) -> Unit) {
    RowGroup {
        SwitchRow("Progress line", bar.progressLine) { onChange(bar.copy(progressLine = it)) }
        if (bar.progressLine) {
            fun thickness(value: Int) = onChange(bar.copy(progressThickness = value.coerceIn(1, 8)))
            Stepper(
                Icons.Default.LineWeight, "Line width", "${bar.progressThickness}",
                bar.progressThickness.toDouble(),
                onDecrease = { thickness(bar.progressThickness - 1) },
                onIncrease = { thickness(bar.progressThickness + 1) },
                onReset = { thickness(StatusBarPreferences().progressThickness) },
            )
            TransparencyStepper(bar.lineFade) { onChange(bar.copy(lineFade = it)) }
        }
    }
}

/** How see-through one part of the status bar is; never so much that it cannot be seen. */
@Composable
private fun TransparencyStepper(percent: Int, onChange: (Int) -> Unit) {
    fun set(value: Int) = onChange(value.coerceIn(0, 90))
    Stepper(
        Icons.Default.Opacity, "Transparency", "$percent%", percent.toDouble(),
        onDecrease = { set(percent - 10) },
        onIncrease = { set(percent + 10) },
        onReset = { set(0) },
    )
}

@Composable
internal fun ResetButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.RestartAlt, contentDescription = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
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
        modifier = Modifier
            .fillMaxWidth()
            .cardInset(),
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.cardInset()) {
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

// A line that squeezes and squares off while pressed, then eases back, like the app's buttons.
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
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "scale",
    )
    val inCard = LocalInCard.current
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else if (inCard) 20.dp else 24.dp,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "corner",
    )
    val plain = inCard && color == MaterialTheme.colorScheme.surfaceContainerHighest
    val fill by animateColorAsState(if (plain) Color.Transparent else color, label = "fill")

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

// a setting's name and its current value; tapping the line opens the list
@Composable
internal fun <T> MenuRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    font: @Composable (T) -> FontFamily? = { null },
    icon: ((T) -> ImageVector)? = null, // beside each choice in the list
    onSelected: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    // the arrow turns over while the list is out
    val turn by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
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
                        leadingIcon = icon?.let {
                            { Icon(it(option), contentDescription = null) }
                        },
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
                AnimatedVisibility(checked, enter = scaleIn(initialScale = 0.9f), exit = scaleOut(targetScale = 0.9f)) {
                    Icon(Icons.Default.Check, contentDescription = null, Modifier.size(16.dp))
                }
            },
        )
    }
}
