package com.greenaltambe.folium.ui.reader

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether the reader has finished coming in. Building a page view holds up the screen for a moment,
 * which in the middle of a fade leaves it stuck half way.
 */
val LocalScreenSettled = compositionLocalOf { true }
