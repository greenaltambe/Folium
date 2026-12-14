package com.greenaltambe.folium.ui.navigation

import kotlinx.serialization.Serializable

/**
 * For defining route, a serializable class is used.
 * This is the first step in defining the navigation.
 */

@Serializable
sealed interface FoliumAppScreen {
    @Serializable
    data object Statistics : FoliumAppScreen
    @Serializable
    data object Library : FoliumAppScreen // Object class is used when no parameters are needed
    @Serializable
    data class Reader(
        val bookId: String,
        // a saved place to open at, over where reading stopped; -1 for none
        val chapter: Int = -1,
        val progress: Double = 0.0,
        val highlight: Long = -1,
        // a word to mark there, and the sentence it was met in
        val find: String = "",
        val sentence: String = "",
    ) : FoliumAppScreen

    @Serializable
    data object Journal : FoliumAppScreen

    @Serializable
    data object Discover : FoliumAppScreen

    @Serializable
    data object Settings : FoliumAppScreen
}
