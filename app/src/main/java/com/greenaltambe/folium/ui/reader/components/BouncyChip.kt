package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.Color
import com.greenaltambe.folium.ui.theme.animateColorAsState
import androidx.compose.animation.core.Spring
import com.greenaltambe.folium.ui.theme.animateDpAsState
import com.greenaltambe.folium.ui.theme.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

// A large button that shrinks slightly when pressed, eases back, and morphs into a pill when selected.
// Used by both reader popups.
@Composable
internal fun BouncyChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    pressedScale: Float = 0.96f,
    contentAlignment: Alignment = Alignment.Center,
    horizontalPadding: Dp = 20.dp,
    minHeight: Dp = 56.dp,
    // when not selected; Unspecified for the usual grey, which suits a chip on a sheet
    restColor: Color = Color.Unspecified,
    border: BorderStroke? = null, // where the fill alone would not show its edge
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // settles without bouncing
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "scale",
    )
    val corner by animateDpAsState(
        targetValue = when {
            pressed -> 8.dp
            selected -> 28.dp
            else -> 16.dp
        },
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "corner",
    )
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else restColor.takeOrElse { MaterialTheme.colorScheme.surfaceContainerHighest },
        label = "container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface,
        label = "content",
    )

    Surface(
        selected = selected,
        onClick = onClick,
        interactionSource = interactionSource,
        // the spring can overshoot, and a negative corner size would crash
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        border = border,
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = minHeight) // grows for long chapter titles
            .scale(scale),
    ) {
        Box(
            contentAlignment = contentAlignment,
            modifier = Modifier
                .heightIn(min = minHeight)
                .padding(horizontal = horizontalPadding),
        ) {
            content()
        }
    }
}
