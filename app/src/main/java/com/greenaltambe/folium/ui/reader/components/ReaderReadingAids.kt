package com.greenaltambe.folium.ui.reader.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * Moves a scrolling page along by itself. A finger on the page holds it still.
 *
 * @param waiting something is in front of the page, so it should not move on unseen
 */
@Composable
internal fun AutoScroll(
    pageState: WebViewBridgeState,
    chapterIndex: Int,
    speed: Int,
    onSpeed: (Int) -> Unit,
    waiting: Boolean,
    hasNextChapter: Boolean,
    onNextChapter: () -> Unit,
    showControls: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var playing by remember { mutableStateOf(true) }
    val density = LocalDensity.current.density
    val latestClose by rememberUpdatedState(onClose)
    val latestNext by rememberUpdatedState(onNextChapter)
    val latestHasNext by rememberUpdatedState(hasNextChapter)

    LaunchedEffect(playing, waiting, speed, chapterIndex) {
        if (!playing || waiting) return@LaunchedEffect
        delay(1200) // a moment to find the place
        var last = withFrameNanos { it }
        var owed = 0f // parts of a pixel not yet moved
        var atEnd = 0f // seconds spent at the foot of the chapter
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1e9f
            last = now
            val view = pageState.webView ?: continue
            if (!pageState.isPageLoaded || pageState.touching) continue
            if (!view.canScrollVertically(1)) {
                atEnd += seconds
                if (atEnd > 4f) { // time to read the last lines
                    if (latestHasNext) latestNext() else latestClose()
                    break
                }
                continue
            }
            atEnd = 0f
            owed += speed * 4 * density * seconds
            if (owed >= 1f) {
                view.scrollBy(0, owed.toInt())
                owed -= owed.toInt()
            }
        }
    }

    if (showControls) {
        BackHandler(onBack = onClose)
        PlayerPill(modifier) {
            PillButton(Icons.Default.Remove, "Slower") { onSpeed((speed - 1).coerceAtLeast(1)) }
            PillButton(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                if (playing) "Pause" else "Play",
            ) { playing = !playing }
            PillButton(Icons.Default.Add, "Faster") { onSpeed((speed + 1).coerceAtMost(15)) }
            Text("Speed $speed", style = MaterialTheme.typography.labelLarge)
            PillButton(Icons.Default.Close, "Stop auto scroll", onClose)
        }
    }
}

@Composable
private fun PlayerPill(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) { content() }
    }
}

@Composable
private fun PillButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = description) }
}

/**
 * Calls a break after [minutes] of reading. Five minutes away counts as having had one.
 *
 * @param onBreak says when the break screen comes and goes, so the book can wait
 */
@Composable
internal fun BreakReminder(minutes: Int, breakSeconds: Int, onBreak: (Boolean) -> Unit) {
    val latestOnBreak by rememberUpdatedState(onBreak)
    var seconds by remember { mutableIntStateOf(0) }
    var due by remember { mutableStateOf(false) }
    var leftAt by remember { mutableStateOf(0L) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(minutes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (leftAt > 0 && System.currentTimeMillis() - leftAt > 5 * 60_000) seconds = 0
            try {
                while (true) {
                    delay(10_000)
                    if (due) continue
                    seconds += 10
                    if (seconds >= minutes * 60) due = true
                }
            } finally {
                leftAt = System.currentTimeMillis()
            }
        }
    }

    DisposableEffect(due) {
        latestOnBreak(due)
        onDispose { latestOnBreak(false) }
    }

    if (due) {
        BreakScreen(
            readFor = minutes,
            seconds = breakSeconds,
            onSnooze = {
                seconds = (minutes * 60 - 5 * 60).coerceAtLeast(0)
                due = false
            },
            onDone = {
                due = false
                seconds = 0
            },
        )
    }
}
