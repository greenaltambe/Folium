package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.theme.shrinkVertically
import com.greenaltambe.folium.ui.theme.expandVertically
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.core.graphics.ColorUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.reader.backgroundFor
import com.greenaltambe.folium.ui.reader.contrastOf
import com.greenaltambe.folium.ui.reader.inkFor
import com.greenaltambe.folium.ui.reader.parseHex
import com.greenaltambe.folium.ui.reader.sliderPositionsFor
import com.greenaltambe.folium.ui.reader.toHex

/** A theme being created or edited. The page shows it live; nothing is stored until Save. */
data class ThemeDraft(
    val id: String?, // null = a new theme
    val name: String,
    val background: Int,
    val text: Int,
    val forDark: Boolean, // which slot it is saved into
)

/**
 * A compact panel at the bottom of the reader, with no dimming, so the real page is the preview.
 */
@Composable
fun ReaderThemeEditor(
    draft: ThemeDraft,
    onDraftChange: (ThemeDraft) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onCancel)

    // slider positions; they only change the colours once they are moved
    val darkRange = remember { ColorUtils.calculateLuminance(draft.background) < 0.2 }
    val start = remember { sliderPositionsFor(draft.background, darkRange) }
    var warmth by remember { mutableFloatStateOf(start.first) }
    var lightness by remember { mutableFloatStateOf(start.second) }
    var contrast by remember {
        mutableFloatStateOf(contrastOf(draft.text, draft.background).coerceIn(4.5f, 15f))
    }

    // new background from the sliders, with matching ink
    fun applySliders() {
        val background = backgroundFor(warmth, lightness, darkRange)
        onDraftChange(draft.copy(background = background, text = inkFor(background, contrast)))
    }

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 12.dp,
        modifier = modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth(),
    ) {
        var showHex by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.ime)
                )
                .heightIn(max = 400.dp), // leaves the page visible above
        ) {
            // header: close on the left, one clear action on the right; it never scrolls away
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Ph.X, contentDescription = "Cancel")
                }
                Text(
                    text = (if (draft.id == null) "New " else "Edit ") +
                            (if (draft.forDark) "dark" else "light") + " theme",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                )
                Button(onClick = onSave, enabled = draft.name.isNotBlank()) { Text("Save") }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                ThemeField(
                    value = draft.name,
                    onValueChange = { onDraftChange(draft.copy(name = it.take(24))) },
                    label = "Name",
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // the two colours together, as the theme will look in the list
                    Swatch(Color(draft.background)) {
                        Text("Aa", style = MaterialTheme.typography.labelSmall, color = Color(draft.text))
                    }
                }

                // each track shows what its slider does
                GradientSlider(
                    label = "Warmth",
                    value = warmth,
                    range = -1f..1f,
                    // stronger than the real tints, which are too faint to tell apart here
                    track = listOf(Color(0xFF6FA8DC), Color(0xFFBDBDBD), Color(0xFFF2B45A)),
                ) {
                    warmth = it
                    applySliders()
                }
                GradientSlider(
                    label = "Lightness",
                    value = lightness,
                    range = 0f..1f,
                    // the actual backgrounds, at the chosen warmth
                    track = List(5) { Color(backgroundFor(warmth, it / 4f, darkRange)) },
                ) {
                    lightness = it
                    applySliders()
                }
                // the readability score sits with the slider that controls it;
                // only the ink changes here, so a hand picked background survives
                val ratio = contrastOf(draft.text, draft.background)
                GradientSlider(
                    label = "Ink contrast",
                    value = contrast,
                    range = 4.5f..15f,
                    // the actual text colours, from faintest to strongest
                    track = List(4) { Color(inkFor(draft.background, 4.5f + it * 3.5f)) },
                    note = "%.1f:1 · %s".format(ratio, if (ratio < 4.5f) "Hard to read" else "Comfortable"),
                    warn = ratio < 4.5f,
                ) {
                    contrast = it
                    onDraftChange(draft.copy(text = inkFor(draft.background, it)))
                }

                // exact colours are for the few who want them, so they start closed
                TextButton(onClick = { showHex = !showHex }) {
                    Text(if (showHex) "Hide hex codes" else "Enter hex codes")
                }
                AnimatedVisibility(visible = showHex, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        HexField("Background", draft.background, Modifier.weight(1f)) {
                            onDraftChange(draft.copy(background = it))
                        }
                        HexField("Text", draft.text, Modifier.weight(1f)) {
                            onDraftChange(draft.copy(text = it))
                        }
                    }
                }
            }
        }
    }
}

// shows the colour as a swatch and as hex; a complete, valid code is applied as it is typed
@Composable
internal fun HexField(label: String, color: Int, modifier: Modifier, onColor: (Int) -> Unit) {
    var typed by remember(color) { mutableStateOf(color.toHex()) }
    ThemeField(
        value = typed,
        onValueChange = {
            typed = it.take(7).uppercase()
            parseHex(typed)?.let { parsed -> if (parsed != color) onColor(parsed) }
        },
        label = label,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
        isError = parseHex(typed) == null,
        modifier = modifier,
    ) {
        Swatch(Color(color))
    }
}

// a filled, rounded field with something visual in front of the text
@Composable
private fun ThemeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    isError: Boolean = false,
    leading: @Composable () -> Unit,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = leading,
        textStyle = textStyle,
        isError = isError,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        // no underline: the rounded fill is the field
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            errorContainerColor = MaterialTheme.colorScheme.errorContainer,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
        ),
        modifier = modifier,
    )
}

// a round colour sample; the outline keeps white and black visible on any panel
@Composable
private fun Swatch(color: Color, content: @Composable () -> Unit = {}) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    ) {
        content()
    }
}
