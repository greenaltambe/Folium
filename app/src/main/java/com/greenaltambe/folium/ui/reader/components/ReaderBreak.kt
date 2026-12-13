package com.greenaltambe.folium.ui.reader.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

private val restIdeas = listOf(
    "Look at something far away, about six metres off.",
    "Blink slowly a few times.",
    "Roll your shoulders and stretch your neck.",
    "Stand up and have some water.",
    "Close your eyes and take a slow breath.",
)

/** "45 s", "1 min", "1 min 30 s". */
internal fun breakLength(seconds: Int): String = listOfNotNull(
    (seconds / 60).takeIf { it > 0 }?.let { "$it min" },
    (seconds % 60).takeIf { it > 0 }?.let { "$it s" },
).joinToString(" ")

/**
 * The break itself: a ring that empties as the time runs out, with something to do meanwhile.
 *
 * @param readFor minutes read before it, or null for a break that was asked for
 * @param onSnooze null when there is nothing to put off, as in the preview
 */
@Composable
internal fun BreakScreen(
    readFor: Int?,
    seconds: Int,
    onSnooze: (() -> Unit)?,
    onDone: () -> Unit,
) {
    val total = seconds * 1000L
    // from the clock, so it stays right even if the app is left for a while
    val started = remember { SystemClock.elapsedRealtime() }
    var passed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (passed < total) {
            delay(50)
            passed = (SystemClock.elapsedRealtime() - started).coerceAtMost(total)
        }
    }
    val over = passed >= total
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(over) { if (over) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    // a tap beside it must not end the break by accident
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(dismissOnClickOutside = false),
    ) {
        // the screen must not sleep part way through
        val view = LocalView.current
        DisposableEffect(view) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            ) {
                Text(
                    text = if (over) "Well rested" else "Time for a break",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (readFor != null) {
                    Text(
                        text = "You've been reading for $readFor minutes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                CountdownRing(
                    left = 1f - passed.toFloat() / total,
                    secondsLeft = ((total - passed + 999) / 1000).toInt(),
                    over = over,
                )
                // a new idea every while
                AnimatedContent(
                    targetState = if (over) "Back to the story whenever you like."
                    else restIdeas[(passed / 12_000).toInt() % restIdeas.size],
                    transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(300)) },
                    label = "idea",
                ) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                    )
                }
                if (over) {
                    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                        Text("Back to reading")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDone) { Text("Skip") }
                        if (onSnooze != null) {
                            TextButton(onClick = onSnooze) { Text("In 5 minutes") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownRing(left: Float, secondsLeft: Int, over: Boolean) {
    val ring = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    // a slow swell and fall inside the ring, at an easy breathing pace
    val breath by rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse
        ),
        label = "breath",
    )
    val spoken = if (over) "Break over" else "${breakLength(secondsLeft)} left"
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(208.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 12.dp.toPx()
            val radius = (size.minDimension - width) / 2
            drawCircle(ring.copy(alpha = 0.08f), radius * 0.85f * breath)
            drawCircle(track, radius, style = Stroke(width))
            drawArc(
                color = ring,
                startAngle = -90f,
                sweepAngle = 360f * if (over) 1f else left,
                useCenter = false,
                topLeft = center.copy(center.x - radius, center.y - radius),
                size = size.copy(radius * 2, radius * 2),
                style = Stroke(width, cap = StrokeCap.Round),
            )
        }
        if (over) {
            Icon(Icons.Default.Check, contentDescription = null, Modifier.size(72.dp), tint = ring)
        } else {
            Text(
                text = if (secondsLeft < 60) "$secondsLeft"
                else "%d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                style = MaterialTheme.typography.displayLarge,
            )
        }
    }
}
