package com.greenaltambe.folium.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.greenaltambe.folium.ui.library.LibraryScreen
import com.greenaltambe.folium.ui.reader.ReaderScreen

/**
* Navigator for the application navigation. This is the place where the navigation is defined.
* @param navController: [NavHostController]
*/
@Composable
fun Navigator(navController: NavHostController) {
    NavHost(startDestination = FoliumAppScreen.Library, navController = navController, modifier = Modifier.fillMaxSize()) {
        composable<FoliumAppScreen.Library> {
            LibraryScreen(
                onBookClick = {
                    bookId ->
                    navController.navigate(FoliumAppScreen.Reader(bookId = bookId))
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        composable<FoliumAppScreen.Reader> {
            backStackEntry ->
            val readerRoute = backStackEntry.toRoute<FoliumAppScreen.Reader>() // Obtain the previous route
            ReaderScreen(readerRoute.bookId, modifier = Modifier.fillMaxSize())
        }
    }
}