package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.theme.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** The books to draw for now, and how far in they are (0 to 1). */
class Rearranging<T>(val items: T, val changingPage: Boolean, val shown: () -> Float)

/**
 * When [arrangement] changes, the books there go out before the new ones come in. Other changes
 * to [items], such as a book moving along after being read, show at once.
 */
@Composable
fun <T> rearranging(arrangement: Any, items: T, page: Any? = null): Rearranging<T> {
    var current by remember { mutableStateOf(arrangement) }
    var currentPage by remember { mutableStateOf(page) }
    var changingPage by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf(items) }
    val shown = remember { Animatable(1f) }
    val settled = current == arrangement
    SideEffect { if (settled) last = items }
    LaunchedEffect(arrangement) {
        if (current != arrangement) {
            // Keep the same layer fading on both sides of the content swap.
            changingPage = currentPage != page
            if (Motion.extras) shown.animateTo(0f, tween(if (changingPage) 110 else 70))
            currentPage = page
            current = arrangement
        }
        if (Motion.extras) shown.animateTo(1f, tween(180, easing = LinearOutSlowInEasing))
        else shown.snapTo(1f)
        changingPage = false
    }
    return Rearranging(if (settled) items else last, changingPage) { shown.value }
}

// fading, and rising a little as it arrives
fun Modifier.arriving(shown: () -> Float): Modifier = graphicsLayer {
    alpha = shown()
    translationY = (1f - shown()) * 4.dp.toPx()
}
