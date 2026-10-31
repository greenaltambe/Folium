package com.greenaltambe.folium.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.greenaltambe.folium.ui.library.LibraryScreen
import com.greenaltambe.folium.ui.reader.ReaderScreen

/**
* Navigator for the application navigation. This is the place where the navigation is defined.
* @param navController: [NavHostController]
*/
@Composable
fun Navigator(navController: NavHostController) {
    NavHost(startDestination = FoliumAppScreen.Library.name, navController = navController, modifier = Modifier.fillMaxSize()) {
        composable(route = FoliumAppScreen.Library.name) {
            LibraryScreen()
        }

        composable(route = FoliumAppScreen.Reader.name) {
            ReaderScreen()
        }
    }
}