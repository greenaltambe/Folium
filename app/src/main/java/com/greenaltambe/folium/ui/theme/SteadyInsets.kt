package com.greenaltambe.folium.ui.theme

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable

/**
 * The status bar's room, kept while the bar is away. The reader hides it, and a screen that only
 * made room once it was back would jump down as the book closes.
 */
@OptIn(ExperimentalLayoutApi::class)
val WindowInsets.Companion.steadyStatusBars: WindowInsets
    @Composable get() = statusBarsIgnoringVisibility
