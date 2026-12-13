package com.greenaltambe.folium.ui.navigation

import kotlinx.serialization.Serializable

/**
 * For defining route, a serializable class is used.
 * This is the first step in defining the navigation.
 */

@Serializable
sealed interface FoliumAppScreen {
    @Serializable
    data object Library : FoliumAppScreen // Object class is used when no parameters are needed
    @Serializable
    data class Reader(val bookId: String) : FoliumAppScreen // Data class is used to be able to pass parameters to a route

    @Serializable
    data object Folders : FoliumAppScreen

    @Serializable
    data object Settings : FoliumAppScreen
}
