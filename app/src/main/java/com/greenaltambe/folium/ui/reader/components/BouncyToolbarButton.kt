package com.greenaltambe.folium.ui.reader.components

import androidx.compose.material3.minimumInteractiveComponentSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import com.greenaltambe.folium.ui.theme.Crossfade
import com.greenaltambe.folium.ui.theme.animateColorAsState
import androidx.compose.animation.core.Spring
import com.greenaltambe.folium.ui.theme.animateDpAsState
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

private const val PRESS_LINGER = 300L // milliseconds

/**
 * A toolbar button that morphs smoothly:
 * resting = soft circle, pressed = squeezes and squares off, selected = wide filled rounded square.
 * The other buttons in the row slide aside as its width changes.
 */
@Composable
internal fun BouncyToolbarButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    selectedIcon: ImageVector = icon,
    compact: Boolean = false, // drawn smaller, with the same 48dp to touch
) {
    val interactionSource = remember { MutableInteractionSource() }
    // the pressed shape stays a moment after a quick tap, which is otherwise over before it shows.
    // Each press is read as it comes, as a tap can report down and up at the same instant.
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collectLatest {
            when (it) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    delay(PRESS_LINGER)
                    pressed = false
                }
            }
        }
    }

    // Width and shape follow [selected] only, so each tap is one continuous movement. Driving the
    // width from the press as well made it grow and then snap back, which looked like jitter.
    val width by animateDpAsState(
        targetValue = when {
            compact -> if (selected) 56.dp else 40.dp
            else -> if (selected) 72.dp else 48.dp
        },
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "width",
    )
    // circle at rest, rounded square when selected, squarer still while held
    val corner by animateDpAsState(
        targetValue = when {
            pressed -> 10.dp
            selected -> 16.dp
            else -> 24.dp
        },
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "corner",
    )
    // the press squeeze only scales the drawing, so it never pushes the other buttons around
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium),
        label = "scale",
    )
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHighest,
        label = "container",
    )
    val content by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "content",
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        // the spring can overshoot, and a negative corner size would crash
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = content,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(width)
            .height(if (compact) 40.dp else 48.dp)
            .scale(scale),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Crossfade(targetState = if (selected) selectedIcon else icon, label = "icon") {
                Icon(imageVector = it, contentDescription = contentDescription)
            }
        }
    }
}
