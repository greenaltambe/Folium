package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The three dots in a cover's corner: white, each with a thin dark rim so they show on any
 * picture. The touch target is 48dp reaching inwards from the corner, and the ripple is a circle
 * on the dots.
 */
@Composable
internal fun MoreButton(title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val press = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.BottomEnd,
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = press, indication = null,
                role = Role.Button, onClick = onClick,
            )
            .semantics { contentDescription = "Options for $title" },
    ) {
        Canvas(
            Modifier
                .padding(end = 5.dp, bottom = 7.dp) // clear of the progress line
                .size(width = 16.dp, height = 18.dp)
                .indication(press, ripple(bounded = false, radius = 14.dp, color = Color.White))
        ) {
            val radius = 1.6.dp.toPx()
            for (step in -1..1) {
                val dot = center + Offset(0f, 5.dp.toPx() * step)
                drawCircle(Color.Black.copy(alpha = 0.65f), radius + 1.dp.toPx(), dot)
                drawCircle(Color.White, radius, dot)
            }
        }
    }
}
