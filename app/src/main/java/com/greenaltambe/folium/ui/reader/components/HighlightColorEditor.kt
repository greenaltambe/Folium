package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Slider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

/** Sliders and hex for one highlight colour, with a sample on the page's own colours. */
@Composable
internal fun HighlightColorEditor(
    color: Int,
    sample: String,
    pageColor: Int?,
    textColor: Int?,
    onColorChanged: (Int) -> Unit,
) {
    var draft by remember { mutableIntStateOf(color) }
    // slider positions are kept apart from the colour: a grey would otherwise lose its hue
    val hsl = remember { FloatArray(3).also { ColorUtils.colorToHSL(color, it) } }
    var hue by remember { mutableFloatStateOf(hsl[0]) }
    var saturation by remember { mutableFloatStateOf(hsl[1]) }
    var lightness by remember { mutableFloatStateOf(hsl[2]) }

    val alpha = (draft ushr 24) / 255f

    fun fromSliders() {
        val solid = ColorUtils.HSLToColor(floatArrayOf(hue, saturation, lightness))
        draft = ColorUtils.setAlphaComponent(solid, draft ushr 24)
    }
    // saved when the finger lifts, not on every step of a drag
    val save = { onColorChanged(draft) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(background = Color(draft))) { append(sample) }
            },
            style = MaterialTheme.typography.bodyLarge,
            color = textColor?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(pageColor?.let { Color(it) } ?: MaterialTheme.colorScheme.surface)
                .padding(12.dp),
        )

        // each track is painted with what moving along it will give
        fun at(h: Float = hue, s: Float = saturation, l: Float = lightness) =
            Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))

        GradientSlider(
            label = "Hue",
            value = hue,
            range = 0f..360f,
            track = (0..360 step 60).map { at(h = it.toFloat(), s = 0.85f, l = 0.55f) },
            onFinished = save,
        ) {
            hue = it
            fromSliders()
        }
        GradientSlider(
            label = "Strength",
            value = saturation,
            range = 0f..1f,
            track = listOf(at(s = 0f), at(s = 1f)),
            onFinished = save,
        ) {
            saturation = it
            fromSliders()
        }
        GradientSlider(
            label = "Lightness",
            value = lightness,
            range = 0.15f..0.85f,
            track = listOf(at(l = 0.15f), at(l = 0.5f), at(l = 0.85f)),
            onFinished = save,
        ) {
            lightness = it
            fromSliders()
        }
        val solid = Color(draft or 0xFF000000.toInt())
        GradientSlider(
            label = "Opacity  ${(alpha * 100).roundToInt()}%",
            value = alpha,
            range = 0.1f..1f,
            track = listOf(solid.copy(alpha = 0.1f), solid),
            onFinished = save,
        ) {
            draft = ColorUtils.setAlphaComponent(draft, (it * 255).roundToInt())
        }

        HexField("Hex", draft or 0xFF000000.toInt(), Modifier.fillMaxWidth()) {
            draft = ColorUtils.setAlphaComponent(it, draft ushr 24)
            ColorUtils.colorToHSL(it, hsl)
            hue = hsl[0]
            saturation = hsl[1]
            lightness = hsl[2]
            save()
        }
    }
}

// a slider over a gradient: the slider's own track is made see-through
@Composable
internal fun GradientSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    track: List<Color>,
    note: String? = null, // shown opposite the label
    warn: Boolean = false,
    onFinished: () -> Unit = {},
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (warn) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(track))
                    // so a track in the panel's own colour can still be seen
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
            Slider(
                value = value,
                onValueChange = onChange,
                onValueChangeFinished = onFinished,
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onSurface,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                ),
                modifier = Modifier.height(32.dp),
            )
        }
    }
}
