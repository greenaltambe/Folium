package com.greenaltambe.folium.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * What keeps the clock readable over whatever scrolls beneath it. All but solid: any more of the
 * text behind it shows through as a second set of letters.
 */
@Composable
fun StatusShade() {
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.steadyStatusBars)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
    )
}
