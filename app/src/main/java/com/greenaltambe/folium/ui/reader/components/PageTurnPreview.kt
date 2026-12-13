package com.greenaltambe.folium.ui.reader.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.greenaltambe.folium.data.preferences.TurnAnimation
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** A small book turning its page over and over, to show what an animation looks like. */
@Composable
internal fun PageTurnPreview(
    style: TurnAnimation,
    millis: Int?,
    vertical: Boolean,
    paper: Int,
    ink: Int,
    modifier: Modifier = Modifier,
) {
    val width = 116.dp
    val height = 164.dp
    val (w, h) = with(LocalDensity.current) { width.roundToPx() to height.roundToPx() }
    val first = remember(w, h, paper, ink) { samplePage(w, h, paper, ink, 1) }
    val second = remember(w, h, paper, ink) { samplePage(w, h, paper, ink, 2) }
    val curl = remember { PageCurl() }
    val bend = remember { PageBend() }
    val turned = remember { Animatable(0f) }

    // Shown slower than in the book so that it can be followed, by the same amount at any length
    val shown = if (millis == null || style.millis == 0) 1100 else 1100 * millis / style.millis

    // starts again whenever the choice changes
    LaunchedEffect(style, vertical, shown) {
        while (true) {
            turned.snapTo(0f)
            delay(600)
            if (style == TurnAnimation.NONE) turned.snapTo(1f)
            else turned.animateTo(1f, tween(shown, easing = FastOutSlowInEasing))
            delay(900)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth(),
    ) {
        val accent = MaterialTheme.colorScheme.primary
        Canvas(
            modifier = Modifier
                .size(width, height)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .clearAndSetSemantics {}, // the line below says it in words
        ) {
            val progress = turned.value
            val length = if (vertical) size.height else size.width
            fun shifted(by: Float) = if (vertical) Offset(0f, by) else Offset(by, 0f)

            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                fun page(bitmap: Bitmap, by: Float) {
                    val at = shifted(by)
                    native.drawBitmap(bitmap, at.x, at.y, null)
                }
                when (style) {
                    TurnAnimation.NONE -> page(if (progress < 1f) first else second, 0f)
                    TurnAnimation.SLIDE -> {
                        page(first, -progress * length)
                        page(second, (1f - progress) * length)
                    }

                    TurnAnimation.COVER -> {
                        page(second, 0f)
                        page(first, -progress * length)
                    }

                    TurnAnimation.BEND -> {
                        page(second, 0f)
                        bend.draw(native, first, progress, vertical, paper)
                    }

                    TurnAnimation.CURL -> {
                        page(second, 0f)
                        curl.draw(native, first, progress, 0.8f, 0f, vertical, paper)
                    }
                }
            }
            if (style == TurnAnimation.COVER && progress > 0f && progress < 1f) {
                val edge = length * (1f - progress)
                val reach = 14.dp.toPx()
                val colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent)
                drawRect(
                    brush = if (vertical) {
                        Brush.verticalGradient(colors, startY = edge, endY = edge + reach)
                    } else {
                        Brush.horizontalGradient(colors, startX = edge, endX = edge + reach)
                    },
                    topLeft = shifted(edge),
                    size = if (vertical) Size(size.width, reach) else Size(reach, size.height),
                )
            }
            // the finger: the way to swipe
            if (progress > 0f && progress < 1f) {
                val along = length * (0.8f - 0.6f * progress)
                drawCircle(
                    color = accent.copy(alpha = 0.55f),
                    radius = 9.dp.toPx(),
                    center = if (vertical) Offset(size.width * 0.75f, along)
                    else Offset(along, size.height * 0.75f),
                )
            }
        }
        Text(
            text = when (style) {
                TurnAnimation.NONE -> "The next page appears at once"
                TurnAnimation.SLIDE -> "Both pages move together"
                TurnAnimation.COVER -> "The page slides off the next one"
                TurnAnimation.CURL -> "The page rolls over, like paper"
                TurnAnimation.BEND -> "The page lifts towards you as it goes"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// lines standing in for text, and a number to tell the two pages apart
private fun samplePage(width: Int, height: Int, paper: Int, ink: Int, number: Int): Bitmap {
    val bitmap = createBitmap(width, height)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(paper)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }

    val margin = width * 0.12f
    val step = height * 0.065f
    val thick = (step * 0.3f).roundToInt().toFloat()
    paint.alpha = 0x90
    var y = height * 0.1f
    var line = number
    while (y < height * 0.82f) {
        // uneven ends, so it reads as paragraphs, and differently on each page
        val length = if (line % 5 == 4) 0.45f else 1f - (line * 7 % 3) * 0.04f
        canvas.drawRoundRect(
            margin, y, margin + (width - 2 * margin) * length, y + thick, thick, thick, paint
        )
        y += if (line % 5 == 4) step * 1.6f else step
        line++
    }
    paint.alpha = 0xFF
    paint.textSize = height * 0.09f
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText(number.toString(), width / 2f, height * 0.95f, paint)
    return bitmap
}
