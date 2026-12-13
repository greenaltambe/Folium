package com.greenaltambe.folium.ui.reader.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.ReadingPreferences
import com.greenaltambe.folium.data.preferences.RulerStyle
import com.greenaltambe.folium.data.preferences.RulerTap
import kotlin.math.roundToInt

private val rulerColors = listOf(Color(0xFF808080)) + statusColors
private val rulerColorNames = listOf("Grey", "Blue", "Green", "Amber", "Red")

private fun ReadingPreferences.color() =
    rulerColors.getOrElse(rulerColor) { Color(rulerCustomColor) }

// draws the ruler with its clear band starting at [top]; the previews use the same drawing
private fun DrawScope.drawRuler(
    style: RulerStyle,
    color: Color,
    strength: Int,
    dim: Int,
    top: Float,
    band: Float,
    scale: Float = 1f, // smaller in previews
) {
    val bottom = top + band
    val shade = Color.Black.copy(alpha = dim / 100f)
    val line = 1.5.dp.toPx() * scale
    fun dimOutside(above: Float, below: Float) {
        if (above > 0) drawRect(shade, size = Size(size.width, above))
        if (below < size.height) {
            drawRect(shade, Offset(0f, below), Size(size.width, size.height - below))
        }
    }
    fun edge(y: Float) =
        drawLine(color.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), line)

    when (style) {
        RulerStyle.WINDOW -> {
            dimOutside(top, bottom)
            edge(top)
            edge(bottom)
        }

        RulerStyle.TINT -> {
            dimOutside(top, bottom)
            drawRect(color.copy(alpha = strength / 100f), Offset(0f, top), Size(size.width, band))
        }

        RulerStyle.FRAME -> {
            val rim = 16.dp.toPx() * scale
            val side = 12.dp.toPx() * scale
            dimOutside(top - rim, bottom + rim)
            val solid = color.copy(alpha = (0.35f + strength / 150f).coerceAtMost(1f))
            drawRect(solid, Offset(0f, top - rim), Size(size.width, rim))
            drawRect(solid, Offset(0f, bottom), Size(size.width, rim))
            drawRect(solid, Offset(0f, top), Size(side, band))
            drawRect(solid, Offset(size.width - side, top), Size(side, band))
            // the marks along its top, as on a real one
            val step = 10.dp.toPx() * scale
            var x = side
            var count = 0
            while (x < size.width - side) {
                val length = if (count % 5 == 0) rim * 0.5f else rim * 0.28f
                drawLine(
                    Color.White.copy(alpha = 0.8f), Offset(x, top - rim),
                    Offset(x, top - rim + length), line * 0.7f,
                )
                x += step
                count++
            }
        }

        RulerStyle.LINE -> drawRoundRect(
            color,
            Offset(0f, bottom - line * 2),
            Size(size.width, line * 2),
            CornerRadius(line),
        )
    }
}

/**
 * The ruler over the page. It is dragged by the grip at the right edge, and tapping the grip
 * opens its settings; touches anywhere else go through to the page.
 */
@Composable
internal fun ReadingRuler(
    reading: ReadingPreferences,
    onMoved: (Float) -> Unit,
    onSettings: () -> Unit,
) {
    var dragged by remember { mutableStateOf<Float?>(null) } // where the finger has it
    // glides to a new place, but stays under a finger
    val place by animateFloatAsState(
        targetValue = dragged ?: reading.rulerAt,
        animationSpec = if (dragged != null) snap() else spring(),
        label = "ruler",
    )
    val latestMoved by rememberUpdatedState(onMoved)
    val latestAt by rememberUpdatedState(reading.rulerAt)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val total = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val band = with(density) { reading.rulerHeight.dp.toPx() }
        val grip = with(density) { 48.dp.toPx() }
        val top = (place * total - band / 2).coerceIn(0f, (total - band).coerceAtLeast(0f))

        Canvas(Modifier.fillMaxSize()) {
            drawRuler(
                reading.rulerStyle, reading.color(), reading.rulerStrength, reading.rulerDim,
                top, band,
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, (top + band / 2 - grip / 2).roundToInt()) }
                .size(width = 28.dp, height = 48.dp)
                .pointerInput(Unit) { detectTapGestures { onSettings() } }
                .pointerInput(total) {
                    detectDragGestures(
                        onDragStart = { dragged = latestAt },
                        onDragEnd = {
                            dragged?.let(latestMoved)
                            dragged = null
                        },
                        onDragCancel = { dragged = null },
                    ) { change, amount ->
                        change.consume()
                        dragged = ((dragged ?: latestAt) + amount.y / total).coerceIn(0f, 1f)
                    }
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.DragIndicator, contentDescription = "Move the reading ruler")
            }
        }
    }
}

// a few lines of make-believe text with the ruler over the middle one
@Composable
private fun RulerPicture(
    reading: ReadingPreferences,
    style: RulerStyle,
    pageColor: Color,
    textColor: Color,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.clip(RoundedCornerShape(12.dp))) {
        drawRect(pageColor)
        val gap = size.height / 6
        val thick = gap * 0.28f
        repeat(5) { line ->
            drawRoundRect(
                textColor.copy(alpha = 0.55f),
                Offset(gap * 0.8f, gap * (line + 1) - thick / 2),
                Size((size.width - gap * 1.6f) * if (line == 4) 0.6f else 1f, thick),
                CornerRadius(thick / 2),
            )
        }
        val band = gap
        drawRuler(
            style, reading.color(), reading.rulerStrength, reading.rulerDim,
            gap * 3 - band / 2, band, scale,
        )
    }
}

/** Everything about the ruler, shown under its switch. */
@Composable
internal fun RulerSettings(
    reading: ReadingPreferences,
    onChange: (ReadingPreferences) -> Unit,
    pageColor: Color,
    textColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // as it will look, in the page's own colours
        RulerPicture(
            reading, reading.rulerStyle, pageColor, textColor, 1f,
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .semantics { contentDescription = "Preview of the ruler" },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            RulerStyle.entries.forEach { style ->
                BouncyChip(
                    selected = style == reading.rulerStyle,
                    onClick = { onChange(reading.copy(rulerStyle = style)) },
                    horizontalPadding = 4.dp,
                    minHeight = 72.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(vertical = 6.dp),
                    ) {
                        RulerPicture(
                            reading, style, pageColor, textColor, 0.4f,
                            Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                        )
                        Text(style.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Swatches(
            colors = rulerColors,
            names = rulerColorNames,
            custom = Color(reading.rulerCustomColor),
            selected = reading.rulerColor,
            pageColor = pageColor,
            onSelected = { onChange(reading.copy(rulerColor = it)) },
        )
        AnimatedVisibility(visible = reading.rulerColor == rulerColors.size) {
            ColorPicker(reading.rulerCustomColor) { onChange(reading.copy(rulerCustomColor = it)) }
        }

        val defaults = ReadingPreferences()
        fun height(value: Int) = onChange(reading.copy(rulerHeight = value.coerceIn(20, 200)))
        Stepper(
            Icons.Default.Height, "Height", "${reading.rulerHeight}",
            reading.rulerHeight.toDouble(),
            onDecrease = { height(reading.rulerHeight - 4) },
            onIncrease = { height(reading.rulerHeight + 4) },
            onReset = { height(defaults.rulerHeight) },
        )
        if (reading.rulerStyle == RulerStyle.TINT || reading.rulerStyle == RulerStyle.FRAME) {
            fun strength(value: Int) =
                onChange(reading.copy(rulerStrength = value.coerceIn(10, 100)))
            Stepper(
                Icons.Default.Opacity, "Strength", "${reading.rulerStrength}%",
                reading.rulerStrength.toDouble(),
                onDecrease = { strength(reading.rulerStrength - 10) },
                onIncrease = { strength(reading.rulerStrength + 10) },
                onReset = { strength(defaults.rulerStrength) },
            )
        }
        if (reading.rulerStyle != RulerStyle.LINE) {
            fun dim(value: Int) = onChange(reading.copy(rulerDim = value.coerceIn(0, 80)))
            Stepper(
                Icons.Default.BrightnessMedium, "Dim the rest", "${reading.rulerDim}%",
                reading.rulerDim.toDouble(),
                onDecrease = { dim(reading.rulerDim - 10) },
                onIncrease = { dim(reading.rulerDim + 10) },
                onReset = { dim(defaults.rulerDim) },
            )
        }
        MenuRow("Tapping the ruler", RulerTap.entries, reading.rulerTap, { it.label }) {
            onChange(reading.copy(rulerTap = it))
        }
        if (reading.rulerTap != RulerTap.NONE) {
            Text(
                text = "Tap its upper half to go back, its lower half to go on.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
