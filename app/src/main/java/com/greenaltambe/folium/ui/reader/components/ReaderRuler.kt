package com.greenaltambe.folium.ui.reader.components

import kotlin.math.abs
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.composed
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.animation.core.Spring
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.preferences.ReadingPreferences
import com.greenaltambe.folium.data.preferences.RulerStyle
import com.greenaltambe.folium.data.preferences.RulerTap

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

/** The ruler over the page. It only draws: [rulerDrag], on the page under it, moves it. */
@Composable
internal fun ReadingRuler(
    reading: ReadingPreferences,
    dragged: Float?, // where a finger has it, if one does
) {
    // glides to a new place, but stays under a finger
    val place by animateFloatAsState(
        targetValue = dragged ?: reading.rulerAt,
        animationSpec = if (dragged != null) snap() else spring(),
        label = "ruler",
    )
    Canvas(Modifier.fillMaxSize()) {
        val band = reading.rulerHeight.dp.toPx()
        val top = (place * size.height - band / 2).coerceIn(0f, (size.height - band).coerceAtLeast(0f))
        drawRuler(
            reading.rulerStyle, reading.color(), reading.rulerStrength, reading.rulerDim,
            top, band,
        )
    }
}

/**
 * Lets a drag up or down that starts anywhere on the ruler move it. Taps, sideways swipes and long
 * presses there still reach the page underneath.
 */
internal fun Modifier.rulerDrag(
    reading: ReadingPreferences?, // null when there is no ruler to move
    onDrag: (Float?) -> Unit,
    onMoved: (Float) -> Unit,
): Modifier = composed {
    val latest by rememberUpdatedState(reading)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestMoved by rememberUpdatedState(onMoved)
    pointerInput(Unit) {
        awaitEachGesture {
            // looked at before the page gets it, so the drag can be taken from it
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val ruler = latest ?: return@awaitEachGesture
            val total = size.height.toFloat()
            val band = ruler.rulerHeight.dp.toPx()
            val start = (ruler.rulerAt * total - band / 2)
                .coerceIn(0f, (total - band).coerceAtLeast(0f)) + band / 2
            // a thin ruler still needs room for a finger
            if (abs(down.position.y - start) > maxOf(band, 48.dp.toPx()) / 2) return@awaitEachGesture
            // the left edge stays with the brightness swipe
            if (ruler.brightnessSwipe && down.position.x < size.width * 0.1f) return@awaitEachGesture

            var at = start / total
            var dragging = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (dragging) change.consume()
                    break
                }
                val moved = change.position - down.position
                if (!dragging) {
                    // two fingers, a sideways swipe or a hold are the page's
                    val held = change.uptimeMillis - down.uptimeMillis >
                            viewConfiguration.longPressTimeoutMillis
                    if (event.changes.size > 1 || held) break
                    // starts a little sooner than the page's own scrolling would
                    if (abs(moved.y) > viewConfiguration.touchSlop * 0.7f &&
                        abs(moved.y) > abs(moved.x)
                    ) dragging = true
                    else if (abs(moved.x) > viewConfiguration.touchSlop) break
                }
                if (dragging) {
                    change.consume()
                    at = ((start + moved.y) / total).coerceIn(0f, 1f)
                    latestDrag(at)
                }
            }
            if (dragging) {
                latestMoved(at)
                latestDrag(null)
            }
        }
    }
}

/** The ruler as it will look, in the page's own colours. */
@Composable
internal fun RulerPreview(
    reading: ReadingPreferences,
    pageColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    RulerPicture(
        reading, reading.rulerStyle, pageColor, textColor, 1f,
        modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = "Preview of the ruler" },
    )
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

/** The ruler's page: how it looks at a glance, its size and taps, and the way to its colours. */
@Composable
internal fun RulerSettings(
    reading: ReadingPreferences,
    onChange: (ReadingPreferences) -> Unit,
    pageColor: Color,
    textColor: Color,
    onLook: () -> Unit,
) {
    RowGroup("Style") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .selectableGroup(),
        ) {
            RulerStyle.entries.forEach { style ->
                StyleTile(
                    reading, style, pageColor, textColor,
                    selected = style == reading.rulerStyle,
                    modifier = Modifier.weight(1f),
                ) { onChange(reading.copy(rulerStyle = style)) }
            }
        }
    }

    RowGroup("Size and taps") {
        fun height(value: Int) = onChange(reading.copy(rulerHeight = value.coerceIn(20, 200)))
        Stepper(
            Icons.Default.Height, "Height", "${reading.rulerHeight}",
            reading.rulerHeight.toDouble(),
            onDecrease = { height(reading.rulerHeight - 4) },
            onIncrease = { height(reading.rulerHeight + 4) },
            onReset = { height(ReadingPreferences().rulerHeight) },
        )
        MenuRow("Tapping the ruler", RulerTap.entries, reading.rulerTap, { it.label }) {
            onChange(reading.copy(rulerTap = it))
        }
        if (reading.rulerTap != RulerTap.NONE) {
            Text(
                text = "Tap its upper half to go back, its lower half to go on.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.cardInset(),
            )
        }
    }

    RowGroup {
        ActionRow(
            "Colour and shading", icon = null,
            detail = rulerColorNames.getOrElse(reading.rulerColor) { "Your own colour" },
            trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            onClick = onLook,
        )
    }
}

// a small picture of one style; the ring round the chosen one follows the picture's own curve
@Composable
private fun StyleTile(
    reading: ReadingPreferences,
    style: RulerStyle,
    pageColor: Color,
    textColor: Color,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "scale",
    )
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp),
    ) {
        // the picture's corner, 12, plus the 4 between them
        Box(
            Modifier
                .border(
                    if (selected) 2.5.dp else 1.dp,
                    if (selected) colors.primary else colors.outlineVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(4.dp)
        ) {
            RulerPicture(
                reading, style, pageColor, textColor, 0.4f,
                Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            )
        }
        Text(
            text = style.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else null,
            maxLines = 1,
        )
    }
}

/** The ruler's colour, and how strongly it and the dimming show. */
@Composable
internal fun RulerLook(
    reading: ReadingPreferences,
    onChange: (ReadingPreferences) -> Unit,
    pageColor: Color,
) {
    val defaults = ReadingPreferences()
    RowGroup("Colour") {
        Swatches(
            colors = rulerColors,
            names = rulerColorNames,
            custom = Color(reading.rulerCustomColor),
            selected = reading.rulerColor,
            pageColor = pageColor,
            onSelected = { onChange(reading.copy(rulerColor = it)) },
        )
        AnimatedVisibility(visible = reading.rulerColor == rulerColors.size) {
            ColorPicker(reading.rulerCustomColor) {
                onChange(reading.copy(rulerCustomColor = it))
            }
        }
    }

    val hasStrength =
        reading.rulerStyle == RulerStyle.TINT || reading.rulerStyle == RulerStyle.FRAME
    val hasDim = reading.rulerStyle != RulerStyle.LINE
    if (!hasStrength && !hasDim) return
    RowGroup("Shading") {
        if (hasStrength) {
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
        if (hasDim) {
            fun dim(value: Int) = onChange(reading.copy(rulerDim = value.coerceIn(0, 80)))
            Stepper(
                Icons.Default.BrightnessMedium, "Dim the rest", "${reading.rulerDim}%",
                reading.rulerDim.toDouble(),
                onDecrease = { dim(reading.rulerDim - 10) },
                onIncrease = { dim(reading.rulerDim + 10) },
                onReset = { dim(defaults.rulerDim) },
            )
        }
    }
}
