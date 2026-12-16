package com.greenaltambe.folium.ui.reader

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether the reader has finished coming in. Setting out a book holds up the screen for a moment, which
 * in the middle of a fade leaves it stuck half way.
 */
val LocalScreenSettled = compositionLocalOf { true }
