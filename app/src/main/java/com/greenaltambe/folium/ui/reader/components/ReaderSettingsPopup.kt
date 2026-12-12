package com.greenaltambe.folium.ui.reader.components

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
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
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
    isDarkTheme: Boolean,
    onDecreaseFontClicked: () -> Unit,
    onIncreaseFontClicked: () -> Unit,
    onFontFamilySelected: (String?) -> Unit,
    onThemeSelected: (dark: Boolean) -> Unit,
    onLayoutChanged: (ReaderPreferences) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ReaderPopup(visible = visible, originX = 0.58f, onDismiss = onDismiss, modifier = modifier) {
        Column(
            // groups are separate cards with a gap between them
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )

            // text size: smaller / current / bigger
            SettingsGroup(title = "Text size") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BouncyChip(onClick = onDecreaseFontClicked, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.TextDecrease, contentDescription = "Decrease Font Size")
                    }
                    Text(
                        text = "${preferences.fontScale}%",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(64.dp),
                    )
                    BouncyChip(onClick = onIncreaseFontClicked, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.TextIncrease, contentDescription = "Increase Font Size")
                    }
                }
            }

            // font: one big chip each, written in its own typeface; null = the book's own font
            SettingsGroup(title = "Font") {
                val assets = LocalContext.current.assets
                val typefaces = remember(assets) {
                    ReaderFonts.all.associate { font ->
                        // the first face of each bundled font is the upright one
                        font.cssName to FontFamily(Font(font.faces.first().assetPath, assets))
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BouncyChip(
                        selected = preferences.fontFamily == null,
                        onClick = { onFontFamilySelected(null) },
                    ) {
                        ChipLabel("Publisher default")
                    }
                    ReaderFonts.all.forEach { font ->
                        BouncyChip(
                            selected = preferences.fontFamily == font.cssName,
                            onClick = { onFontFamilySelected(font.cssName) },
                        ) {
                            ChipLabel(font.cssName, typefaces[font.cssName])
                        }
                    }
                }
            }

            SettingsGroup(title = "Theme") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BouncyChip(
                        selected = preferences.backgroundColor != null && !isDarkTheme,
                        onClick = { onThemeSelected(false) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // decorative: the label next to it already says it
                            Icon(Icons.Default.LightMode, contentDescription = null)
                            ChipLabel("Light")
                        }
                    }
                    BouncyChip(
                        selected = isDarkTheme,
                        onClick = { onThemeSelected(true) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // decorative: the label next to it already says it
                            Icon(Icons.Default.DarkMode, contentDescription = null)
                            ChipLabel("Dark")
                        }
                    }
                }
            }

            LayoutGroups(preferences, onLayoutChanged)
        }
    }
}

// Spacing, alignment and margin cards. Every change hands back an updated copy of the preferences.
@Composable
private fun LayoutGroups(
    preferences: ReaderPreferences,
    onLayoutChanged: (ReaderPreferences) -> Unit,
) {
    SettingsGroup(title = "Spacing") {
        // for these, tapping the value goes back to the publisher's own style
        OptionalStepper(
            label = "Line height",
            value = preferences.lineHeight,
            start = 1.4, step = 0.01, range = 1.0..2.4,
            onChange = { onLayoutChanged(preferences.copy(lineHeight = it)) },
        )
        OptionalStepper(
            label = "Paragraph gap",
            value = preferences.paragraphSpacing,
            start = 1.0, step = 0.01, range = 0.0..2.0,
            onChange = { onLayoutChanged(preferences.copy(paragraphSpacing = it)) },
        )
        OptionalStepper(
            label = "First line indent",
            value = preferences.firstLineIndent,
            start = 1.5, step = 0.01, range = 0.0..3.0,
            onChange = { onLayoutChanged(preferences.copy(firstLineIndent = it)) },
        )
    }

    SettingsGroup(title = "Alignment") {
        ChoiceRow(
            options = listOf("Default" to null, "Left" to false, "Justify" to true),
            selected = preferences.justify,
            onSelected = { onLayoutChanged(preferences.copy(justify = it)) },
        )
    }

    SettingsGroup(title = "Hyphenation") {
        ChoiceRow(
            options = listOf("Default" to null, "Off" to false, "On" to true),
            selected = preferences.hyphenate,
            onSelected = { onLayoutChanged(preferences.copy(hyphenate = it)) },
        )
    }

    SettingsGroup(title = "Margins") {
        // tapping a value goes back to 16
        MarginStepper("Left", preferences.marginLeft) {
            onLayoutChanged(preferences.copy(marginLeft = it))
        }
        MarginStepper("Right", preferences.marginRight) {
            onLayoutChanged(preferences.copy(marginRight = it))
        }
        MarginStepper("Top", preferences.marginTop) {
            onLayoutChanged(preferences.copy(marginTop = it))
        }
        MarginStepper("Bottom", preferences.marginBottom) {
            onLayoutChanged(preferences.copy(marginBottom = it))
        }
    }
}

// A stepper for one margin, 1 at a time between 0 and 64
@Composable
private fun MarginStepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Stepper(
        label = label,
        valueText = "$value",
        onDecrease = { onChange((value - 1).coerceAtLeast(0)) },
        onIncrease = { onChange((value + 1).coerceAtMost(64)) },
        onReset = { onChange(16) },
    )
}

// A stepper for a setting that can be left to the publisher (null)
@Composable
private fun OptionalStepper(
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
        label = label,
        valueText = value?.toString() ?: "Default",
        onDecrease = { onChange(stepped(-step)) },
        onIncrease = { onChange(stepped(step)) },
        onReset = { onChange(null) },
    )
}

// label, then: minus / current value (tap to reset) / plus
@Composable
private fun Stepper(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            BouncyChip(onClick = onDecrease, modifier = Modifier.weight(1f)) { ChipLabel("−") }
            BouncyChip(onClick = onReset, modifier = Modifier.weight(1.4f), horizontalPadding = 4.dp) {
                ChipLabel(valueText)
            }
            BouncyChip(onClick = onIncrease, modifier = Modifier.weight(1f)) { ChipLabel("+") }
        }
    }
}

// A row of equal buttons where exactly one value is selected
@Composable
private fun ChoiceRow(
    options: List<Pair<String, Boolean?>>,
    selected: Boolean?,
    onSelected: (Boolean?) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { (label, value) ->
            BouncyChip(
                selected = selected == value,
                onClick = { onSelected(value) },
                modifier = Modifier.weight(1f),
                horizontalPadding = 4.dp,
            ) {
                ChipLabel(label)
            }
        }
    }
}

// A titled card that keeps related controls together
@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.labelLarge)
            content()
        }
    }
}

@Composable
private fun ChipLabel(text: String, fontFamily: FontFamily? = null) {
    Text(text = text, fontFamily = fontFamily, style = MaterialTheme.typography.titleMedium)
}
