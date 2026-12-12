package com.greenaltambe.folium.ui.reader.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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

/**
 * A toolbar button that springs and morphs:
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // Width and shape follow [selected] only, so each tap is one continuous movement. Driving the
    // width from the press as well made it grow and then snap back, which looked like jitter.
    val width by animateDpAsState(
        targetValue = if (selected) 72.dp else 48.dp,
        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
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
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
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
            .width(width)
            .height(48.dp)
            .scale(scale),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Crossfade(targetState = if (selected) selectedIcon else icon, label = "icon") {
                Icon(imageVector = it, contentDescription = contentDescription)
            }
        }
    }
}
