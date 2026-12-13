package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.theme.fadeThrough
import androidx.compose.material.icons.filled.Speed
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.filled.CleaningServices
import com.greenaltambe.folium.data.preferences.TurnAnimation
import com.greenaltambe.folium.data.preferences.ReaderFont
import androidx.compose.runtime.key
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.FolderOpen
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import java.io.File
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Margin
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.LineWeight
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TextFields
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.mutableStateOf
import com.greenaltambe.folium.data.preferences.ThemeMode
import com.greenaltambe.folium.data.preferences.ReaderThemes
import com.greenaltambe.folium.data.preferences.ReaderTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.greenaltambe.folium.data.preferences.ReaderFonts
import com.greenaltambe.folium.data.preferences.ReaderPreferences

/** The reader's appearance settings. The page behind updates live as they change. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderSettingsPopup(
    visible: Boolean,
    preferences: ReaderPreferences,
    themes: List<ReaderTheme>,
    useDarkSlot: Boolean,
    onDecreaseFontClicked: () -> Unit,
    onIncreaseFontClicked: () -> Unit,
    onFontFamilySelected: (String?) -> Unit,
    importedFonts: List<ReaderFont>,
    onImportFonts: (List<Uri>) -> Unit,
    onDeleteFont: (ReaderFont) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onThemeSelected: (darkSlot: Boolean, id: String) -> Unit,
    onThemeDeleted: (String) -> Unit,
    onEditTheme: (ReaderTheme?, forDark: Boolean) -> Unit, // null = create a new one
    onLayoutChanged: (ReaderPreferences) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // kept outside the popup so it reopens on the tab last used
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // lightly dimmed, so theme changes can still be judged on the page behind
    ReaderSheet(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.6f,
        dim = 0.08f,
        closeFromTopOnly = true,
        header = { SheetTitle("Appearance") },
    ) {
        Column {
            SlidingTabs(
                titles = listOf("Text", "Layout", "Theme"),
                icons = listOf(Icons.Default.TextFields, Icons.Default.Tune, Icons.Default.Palette),
                selected = tab,
                onSelected = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            // the tabs slide past each other, in the direction of the one picked
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val towards = if (targetState > initialState) 1 else -1
                    fadeThrough(towards)
                },
                label = "tab",
            ) { shown ->
                // each tab scrolls on its own and starts at its top
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    when (shown) {
                        0 -> {
                            SizeAndStyle(
                                preferences, onDecreaseFontClicked, onIncreaseFontClicked,
                                onLayoutChanged,
                            )
                            FontGroup(preferences.fontFamily, onFontFamilySelected)
                            YourFontsGroup(
                                preferences.fontFamily, importedFonts, onFontFamilySelected,
                                onImportFonts, onDeleteFont,
                            )
                        }

                        1 -> {
                            ReadingModeGroup(preferences, onLayoutChanged)
                            SpacingGroup(preferences, onLayoutChanged)
                            AlignmentGroup(preferences, onLayoutChanged)
                            MarginGroup(preferences, onLayoutChanged)
                            BookStylesGroup(preferences, onLayoutChanged)
                        }

                        else -> {
                            // which slot is in use: fixed light, fixed dark, or following the phone
                            SettingsGroup(title = "Mode", icon = Icons.Default.Contrast) {
                                SlidingTabs(
                                    titles = ThemeMode.entries.map { mode ->
                                        mode.name.lowercase().replaceFirstChar { it.uppercase() }
                                    },
                                    icons = ThemeMode.entries.map { mode ->
                                        when (mode) {
                                            ThemeMode.LIGHT -> Icons.Default.LightMode
                                            ThemeMode.SYSTEM -> Icons.Default.PhoneAndroid
                                            ThemeMode.DARK -> Icons.Default.DarkMode
                                        }
                                    },
                                    selected = preferences.themeMode.ordinal,
                                    onSelected = { onThemeModeSelected(ThemeMode.entries[it]) },
                                )
                            }
                            ThemeGroup(
                                preferences = preferences,
                                themes = themes,
                                useDarkSlot = useDarkSlot,
                                onThemeSelected = onThemeSelected,
                                onThemeDeleted = onThemeDeleted,
                                onEditTheme = onEditTheme,
                            )
                        }
                    }
                }
            }
        }
    }
}

// Tabs as one rounded track with a filled pill that slides to the selected title.
// Also used to pick one of a few values.
@Composable
internal fun SlidingTabs(
    titles: List<String>,
    selected: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null, // one per title
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(4.dp),
    ) {
        val tabWidth = maxWidth / titles.size
        val offset by animateDpAsState(
            targetValue = tabWidth * selected,
            animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
            label = "indicator",
        )

        // the sliding pill, drawn under the titles
        Box(
            modifier = Modifier
                .offset(x = offset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            titles.forEachIndexed { index, title ->
                val color by animateColorAsState(
                    targetValue = if (index == selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "title",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(
                            selected = index == selected,
                            role = Role.Tab,
                            onClick = { onSelected(index) },
                        ),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icons != null) {
                            Icon(icons[index], null, tint = color, modifier = Modifier.size(18.dp))
                        }
                        Text(text = title, color = color, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SizeAndStyle(
    preferences: ReaderPreferences,
    onDecreaseSize: () -> Unit,
    onIncreaseSize: () -> Unit,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Text", icon = Icons.Default.TextFields) {
        Stepper(
            icon = Icons.Default.FormatSize,
            label = "Size",
            valueText = "${preferences.fontScale}%",
            number = preferences.fontScale.toDouble(),
            onDecrease = onDecreaseSize,
            onIncrease = onIncreaseSize,
        )

        // from the book's own, the first tap steps from regular (400)
        fun stepWeight(by: Int) = onLayoutChanged(
            preferences.copy(
                fontWeight = ((preferences.fontWeight ?: 400) + by).coerceIn(200, 900)
            )
        )
        Stepper(
            icon = Icons.Default.LineWeight,
            label = "Weight",
            valueText = preferences.fontWeight?.toString() ?: "Default",
            number = (preferences.fontWeight ?: 400).toDouble(),
            onDecrease = { stepWeight(-50) },
            onIncrease = { stepWeight(50) },
            onReset = { onLayoutChanged(preferences.copy(fontWeight = null)) },
        )

        val bold = (preferences.fontWeight ?: 0) >= 700
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StyleToggle(Icons.Default.FormatBold, "Bold", bold) {
                // bold is a shortcut to the weight above
                onLayoutChanged(preferences.copy(fontWeight = if (bold) null else 700))
            }
            StyleToggle(Icons.Default.FormatItalic, "Italic", preferences.italic) {
                onLayoutChanged(preferences.copy(italic = !preferences.italic))
            }
            StyleToggle(Icons.Default.FormatUnderlined, "Underline", preferences.underline) {
                onLayoutChanged(preferences.copy(underline = !preferences.underline))
            }
            StyleToggle(Icons.Default.BlurOn, "Shadow", preferences.textShadow) {
                onLayoutChanged(preferences.copy(textShadow = !preferences.textShadow))
            }
        }
    }
}

// An icon over its name, filled while on
@Composable
private fun RowScope.StyleToggle(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    BouncyChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.weight(1f),
        horizontalPadding = 2.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

// Each font's name in its own typeface; null = the book's own font
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontGroup(selected: String?, onSelected: (String?) -> Unit) {
    val assets = LocalContext.current.assets
    val typefaces = remember(assets) {
        ReaderFonts.all.associate { font ->
            // the first face of each bundled font is the upright one
            font.cssName to FontFamily(Font(font.faces.first().path, assets))
        }
    }

    SettingsGroup(title = "Font", icon = Icons.Default.FontDownload) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BouncyChip(
                selected = selected == null,
                onClick = { onSelected(null) },
                horizontalPadding = 14.dp,
                minHeight = 48.dp,
            ) {
                ChipLabel("Default")
            }
            ReaderFonts.all.forEach { font ->
                BouncyChip(
                    selected = selected == font.cssName,
                    onClick = { onSelected(font.cssName) },
                    horizontalPadding = 14.dp,
                    minHeight = 48.dp,
                ) {
                    ChipLabel(font.cssName, typefaces[font.cssName])
                }
            }
        }
    }
}

// Fonts added from the phone: pick one, delete it, or add more
@Composable
private fun YourFontsGroup(
    selected: String?,
    fonts: List<ReaderFont>,
    onSelected: (String?) -> Unit,
    onImport: (List<Uri>) -> Unit,
    onDelete: (ReaderFont) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) onImport(uris) }
    val directory = File(LocalContext.current.filesDir, "fonts")
    // deleting takes a second tap
    var confirming by remember { mutableStateOf<String?>(null) }

    SettingsGroup(title = "Your fonts", icon = Icons.Default.FolderOpen) {
        fonts.forEach { font ->
            key(font.cssName, font.faces.size) {
                val typeface = remember(font) {
                    // a file the preview cannot read falls back to the usual typeface
                    runCatching {
                        FontFamily(Typeface.createFromFile(File(directory, font.faces.first().path)))
                    }.getOrNull()
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BouncyChip(
                        selected = selected == font.cssName,
                        onClick = { onSelected(font.cssName) },
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                        horizontalPadding = 14.dp,
                        minHeight = 48.dp,
                    ) {
                        ChipLabel(font.cssName, typeface)
                    }
                    if (confirming == font.cssName) {
                        TextButton(onClick = { onDelete(font) }) { Text("Delete?") }
                    } else {
                        IconButton(onClick = { confirming = font.cssName }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete ${font.cssName}")
                        }
                    }
                }
            }
        }

        BouncyChip(
            // many apps report font files as plain data, so any file can be picked and is checked
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
        ) {
            IconLabel(Icons.Default.Add, "Add .ttf or .otf files")
        }
    }
}

// Scrolling or turning pages; the page options only exist when there are pages
@Composable
private fun ReadingModeGroup(
    preferences: ReaderPreferences,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Reading mode", icon = Icons.AutoMirrored.Filled.MenuBook) {
        SlidingTabs(
            titles = listOf("Scroll", "Pages"),
            selected = if (preferences.paged) 1 else 0,
            onSelected = { onLayoutChanged(preferences.copy(paged = it == 1)) },
        )
        AnimatedVisibility(visible = preferences.paged) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Swipe to turn", style = MaterialTheme.typography.bodyMedium)
                SlidingTabs(
                    titles = listOf("Sideways", "Up and down"),
                    selected = if (preferences.turnVertical) 1 else 0,
                    onSelected = { onLayoutChanged(preferences.copy(turnVertical = it == 1)) },
                )
                Text("Animation", style = MaterialTheme.typography.bodyMedium)
                SlidingTabs(
                    titles = TurnAnimation.entries.map { it.label },
                    selected = preferences.turnAnimation.ordinal,
                    onSelected = {
                        onLayoutChanged(preferences.copy(turnAnimation = TurnAnimation.entries[it]))
                    },
                )
                if (preferences.turnAnimation != TurnAnimation.NONE) {
                    // as with the other steppers, tapping the value goes back to the default
                    val millis = preferences.turnMillis
                    val now = millis ?: preferences.turnAnimation.millis
                    fun last(value: Int) =
                        onLayoutChanged(preferences.copy(turnMillis = value.coerceIn(100, 1000)))
                    Stepper(
                        icon = Icons.Default.Speed,
                        label = "Duration",
                        valueText = millis?.let { "%.2f s".format(it / 1000f) } ?: "Default",
                        number = now.toDouble(),
                        // to the next round step, as the defaults are not all on one
                        onDecrease = { last((now - 1) / 50 * 50) },
                        onIncrease = { last((now / 50 + 1) * 50) },
                        onReset = { onLayoutChanged(preferences.copy(turnMillis = null)) },
                    )
                }
                PageTurnPreview(
                    style = preferences.turnAnimation,
                    millis = preferences.turnMillis,
                    vertical = preferences.turnVertical,
                    paper = preferences.backgroundColor ?: android.graphics.Color.WHITE,
                    ink = preferences.textColor ?: android.graphics.Color.BLACK,
                )
                Text(
                    text = "Or tap the left or right side of the page. Tap the middle for the menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

// Every change hands back an updated copy of the preferences
@Composable
private fun SpacingGroup(
    preferences: ReaderPreferences,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Spacing", icon = Icons.Default.FormatLineSpacing) {
        // for these, tapping the value goes back to the book's own style
        OptionalStepper(
            icon = Icons.Default.FormatLineSpacing,
            label = "Lines",
            value = preferences.lineHeight,
            start = 1.4, step = 0.01, range = 1.0..2.4,
            onChange = { onLayoutChanged(preferences.copy(lineHeight = it)) },
        )
        OptionalStepper(
            icon = Icons.Default.SpaceBar,
            label = "Letters",
            value = preferences.letterSpacing,
            start = 0.01, step = 0.01, range = -0.05..0.3,
            onChange = { onLayoutChanged(preferences.copy(letterSpacing = it)) },
        )
        OptionalStepper(
            icon = Icons.Default.Height,
            label = "Paragraphs",
            value = preferences.paragraphSpacing,
            start = 1.0, step = 0.01, range = 0.0..2.0,
            onChange = { onLayoutChanged(preferences.copy(paragraphSpacing = it)) },
        )
        OptionalStepper(
            icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
            label = "Indent",
            value = preferences.firstLineIndent,
            start = 1.5, step = 0.01, range = 0.0..3.0,
            onChange = { onLayoutChanged(preferences.copy(firstLineIndent = it)) },
        )
    }
}

// for badly made books: parts of their styling can be set aside
@Composable
private fun BookStylesGroup(
    preferences: ReaderPreferences,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Fix the book's styling", icon = Icons.Default.CleaningServices) {
        SwitchRow("Remove blank lines", preferences.trimBlankLines) {
            onLayoutChanged(preferences.copy(trimBlankLines = it))
        }
        SwitchRow("Ignore its font sizes", preferences.ignoreSizes) {
            onLayoutChanged(preferences.copy(ignoreSizes = it))
        }
        SwitchRow("Ignore its alignment", preferences.ignoreAlignment) {
            onLayoutChanged(preferences.copy(ignoreAlignment = it))
        }
        SwitchRow("Ignore its indents and gaps", preferences.ignoreSpacing) {
            onLayoutChanged(preferences.copy(ignoreSpacing = it))
        }
        Text(
            text = "Removing blank lines also removes the ones some books use between scenes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun AlignmentGroup(
    preferences: ReaderPreferences,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Alignment", icon = Icons.AutoMirrored.Filled.FormatAlignLeft) {
        val alignments = listOf(null, false, true) // justify
        SlidingTabs(
            titles = listOf("Default", "Left", "Justify"),
            icons = listOf(
                Icons.AutoMirrored.Filled.MenuBook,
                Icons.AutoMirrored.Filled.FormatAlignLeft,
                Icons.Default.FormatAlignJustify,
            ),
            selected = alignments.indexOf(preferences.justify),
            onSelected = { onLayoutChanged(preferences.copy(justify = alignments[it])) },
        )

        Text("Hyphenation", style = MaterialTheme.typography.bodyMedium)
        val hyphenation = listOf(null, false, true)
        SlidingTabs(
            titles = listOf("Default", "Off", "On"),
            selected = hyphenation.indexOf(preferences.hyphenate),
            onSelected = { onLayoutChanged(preferences.copy(hyphenate = hyphenation[it])) },
        )
        // the WebView misplaces the selection handles on hyphenated text: say so when it is on
        AnimatedVisibility(visible = preferences.hyphenate == true) {
            Text(
                text = "Highlighting may not work properly with hyphenation on. " +
                        "Tip: after holding a word, drag right first, then down.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun MarginGroup(
    preferences: ReaderPreferences,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Margins", icon = Icons.Default.Margin) {
        // tapping a value goes back to 16
        MarginStepper(Icons.AutoMirrored.Filled.ArrowBack, "Left", preferences.marginLeft) {
            onLayoutChanged(preferences.copy(marginLeft = it))
        }
        MarginStepper(Icons.AutoMirrored.Filled.ArrowForward, "Right", preferences.marginRight) {
            onLayoutChanged(preferences.copy(marginRight = it))
        }
        MarginStepper(Icons.Default.ArrowUpward, "Top", preferences.marginTop) {
            onLayoutChanged(preferences.copy(marginTop = it))
        }
        MarginStepper(Icons.Default.ArrowDownward, "Bottom", preferences.marginBottom) {
            onLayoutChanged(preferences.copy(marginBottom = it))
        }
    }
}

// A stepper for one margin, 1 at a time between 0 and 64
@Composable
private fun MarginStepper(icon: ImageVector, label: String, value: Int, onChange: (Int) -> Unit) {
    Stepper(
        icon = icon,
        label = label,
        valueText = "$value",
        number = value.toDouble(),
        onDecrease = { onChange((value - 1).coerceAtLeast(0)) },
        onIncrease = { onChange((value + 1).coerceAtMost(64)) },
        onReset = { onChange(16) },
    )
}

// A stepper for a setting that can be left to the book (null)
@Composable
private fun OptionalStepper(
    icon: ImageVector,
    label: String,
    value: Double?,
    start: Double,
    step: Double,
    range: ClosedFloatingPointRange<Double>,
    onChange: (Double?) -> Unit,
) {
    // round to 2 decimals so repeated steps don't show 1.5000000000000002
    fun stepped(delta: Double) =
        (((value?.plus(delta) ?: start).coerceIn(range) * 100).roundToInt()) / 100.0

    Stepper(
        icon = icon,
        label = label,
        valueText = value?.let { "%.2f".format(it) } ?: "Default",
        number = value ?: start,
        onDecrease = { onChange(stepped(-step)) },
        onIncrease = { onChange(stepped(step)) },
        onReset = { onChange(null) },
    )
}

// One line: icon and name, then minus, the value (tap to reset) and plus
@Composable
internal fun Stepper(
    icon: ImageVector,
    label: String,
    valueText: String,
    number: Double, // which way the value moved decides which way it rolls
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onReset: (() -> Unit)? = null,
) {
    // in a card it lines up with the rows around it, and its buttons keep clear of the next one's
    val inCard = LocalInCard.current
    val inset = if (inCard) 16.dp else 0.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = inset, end = if (inCard) 8.dp else 0.dp)
            .padding(vertical = if (inCard) 4.dp else 0.dp),
    ) {
        // rows in a card start with their name, like the switches beside them
        if (!inCard) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (inCard) 0.dp else 12.dp, end = 12.dp),
        )

        RepeatingButton(Icons.Default.Remove, "Less $label", onDecrease)
        AnimatedContent(
            targetState = number to valueText,
            transitionSpec = {
                val up = if (targetState.first >= initialState.first) 1 else -1
                (slideInVertically { it * up } + fadeIn()) togetherWith
                        (slideOutVertically { -it * up } + fadeOut())
            },
            contentAlignment = Alignment.Center,
            label = "value",
            modifier = Modifier
                .width(72.dp)
                .clip(CircleShape)
                .clickable(enabled = onReset != null, onClickLabel = "Reset") { onReset?.invoke() }
                .padding(vertical = 12.dp),
        ) { (_, text) ->
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                // the book's own value reads quieter than a chosen one
                color = if (text == "Default") MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RepeatingButton(Icons.Default.Add, "More $label", onIncrease)
    }
}

// A round button that changes shape when pressed, and keeps stepping while held
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RepeatingButton(icon: ImageVector, description: String, onStep: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep) // always steps from the newest value
    var repeated by remember { mutableStateOf(false) }

    LaunchedEffect(pressed) {
        if (pressed) {
            repeated = false
            delay(400)
            while (true) {
                repeated = true
                step()
                delay(120)
            }
        }
    }

    FilledTonalIconButton(
        // after a hold, lifting the finger must not add one more step
        onClick = { if (!repeated) step() },
        shapes = IconButtonDefaults.shapes(),
        interactionSource = interactionSource,
        modifier = Modifier.size(44.dp),
    ) {
        Icon(icon, contentDescription = description)
    }
}

// Assigns themes to the light and dark slots, and creates, edits or deletes custom ones
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeGroup(
    preferences: ReaderPreferences,
    themes: List<ReaderTheme>,
    useDarkSlot: Boolean,
    onThemeSelected: (darkSlot: Boolean, id: String) -> Unit,
    onThemeDeleted: (String) -> Unit,
    onEditTheme: (ReaderTheme?, forDark: Boolean) -> Unit,
) {
    // which mode's theme is being chosen; starts on the one showing now
    var darkSlot by remember(useDarkSlot) { mutableStateOf(useDarkSlot) }
    val selectedId = if (darkSlot) preferences.darkThemeId else preferences.lightThemeId
    val custom = themes.firstOrNull { theme ->
        theme.id == selectedId && ReaderThemes.builtIn.none { it.id == theme.id }
    }
    // deleting takes a second tap
    var confirmDelete by remember(selectedId) { mutableStateOf(false) }

    fun themeFor(id: String) = themes.firstOrNull { it.id == id } ?: ReaderThemes.find(id)

    SettingsGroup(title = "Colours", icon = Icons.Default.Palette) {
        // two previews, each painted in its own theme: they show what is assigned, and picking
        // one decides which of the two the list below changes
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SlotCard(
                label = "Light mode",
                icon = Icons.Default.LightMode,
                theme = themeFor(preferences.lightThemeId),
                selected = !darkSlot,
                onClick = { darkSlot = false },
                modifier = Modifier.weight(1f),
            )
            SlotCard(
                label = "Dark mode",
                icon = Icons.Default.DarkMode,
                theme = themeFor(preferences.darkThemeId),
                selected = darkSlot,
                onClick = { darkSlot = true },
                modifier = Modifier.weight(1f),
            )
        }

        val slotName = if (darkSlot) "dark" else "light"
        Text(
            text = "Choose the $slotName mode theme",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // tiles of one size, three to a line, each painted in its own theme; null = a new one
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            (themes + null).chunked(3).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { theme ->
                        ThemeTile(
                            theme = theme,
                            newLabel = "New $slotName theme",
                            selected = theme?.id == selectedId,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (theme == null) onEditTheme(null, darkSlot)
                            else onThemeSelected(darkSlot, theme.id)
                        }
                    }
                    // a short last line keeps the same widths
                    repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        AnimatedVisibility(visible = custom != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BouncyChip(
                    onClick = { custom?.let { onEditTheme(it, darkSlot) } },
                    modifier = Modifier.weight(1f),
                    minHeight = 48.dp,
                ) {
                    IconLabel(Icons.Default.Edit, "Edit")
                }
                BouncyChip(
                    onClick = {
                        if (confirmDelete) custom?.let { onThemeDeleted(it.id) }
                        else confirmDelete = true
                    },
                    modifier = Modifier.weight(1f),
                    minHeight = 48.dp,
                ) {
                    IconLabel(Icons.Default.Delete, if (confirmDelete) "Tap to confirm" else "Delete")
                }
            }
        }
    }
}

// One of the two modes, drawn in the colours of the theme assigned to it
@Composable
private fun SlotCard(
    label: String,
    icon: ImageVector,
    theme: ReaderTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        // the publisher theme has no colours of its own
        color = theme.backgroundColor?.let { Color(it) } ?: MaterialTheme.colorScheme.surface,
        contentColor = theme.textColor?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurface,
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = theme.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// A theme as a small page in its own colours, or the way to make one
@Composable
private fun ThemeTile(
    theme: ReaderTheme?,
    newLabel: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "scale",
    )
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        // the publisher theme has no colours of its own
        color = theme?.backgroundColor?.let { Color(it) }
            ?: if (theme == null) colors.surfaceContainerHighest else colors.surface,
        contentColor = theme?.textColor?.let { Color(it) } ?: colors.onSurface,
        border = if (selected) BorderStroke(3.dp, colors.primary)
        else BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier
            .heightIn(min = 76.dp)
            .scale(scale)
            .semantics { if (theme == null) contentDescription = newLabel },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .heightIn(min = 76.dp)
                .padding(8.dp),
        ) {
            if (theme == null) Icon(Icons.Default.Add, contentDescription = null)
            else Text("Aa", style = MaterialTheme.typography.titleLarge)
            Text(
                text = theme?.name ?: "New",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// A titled card that keeps related controls together
@Composable
internal fun SettingsGroup(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    if (LocalCardGroups.current) {
        RowGroup(title, content)
        return
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // cards grow and shrink smoothly when something in them appears
            modifier = Modifier
                .animateContentSize()
                .padding(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(text = title, style = MaterialTheme.typography.titleSmall)
            }
            content()
        }
    }
}

@Composable
private fun IconLabel(icon: ImageVector, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = text, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun ChipLabel(text: String, fontFamily: FontFamily? = null) {
    Text(text = text, fontFamily = fontFamily, style = MaterialTheme.typography.titleSmall)
}
