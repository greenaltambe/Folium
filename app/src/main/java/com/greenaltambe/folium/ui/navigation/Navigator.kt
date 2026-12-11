package com.greenaltambe.folium.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.greenaltambe.folium.ui.library.LibraryScreen
import com.greenaltambe.folium.ui.library.LibrarySettingsScreen
import com.greenaltambe.folium.ui.reader.ReaderScreen

/**
* Navigator for the application navigation. This is the place where the navigation is defined.
* @param navController: [NavHostController]
*/
@Composable
fun Navigator(navController: NavHostController) {
    val animationSpec = tween<IntOffset>(durationMillis = 300)

    NavHost(
        navController = navController,
        startDestination = FoliumAppScreen.Library,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = animationSpec
            ) + fadeIn(animationSpec = tween(300))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = animationSpec
            ) + fadeOut(animationSpec = tween(300))
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = animationSpec
            ) + fadeIn(animationSpec = tween(300))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = animationSpec
            ) + fadeOut(animationSpec = tween(300))
        }
    ) {
        composable<FoliumAppScreen.Library> {
            LibraryScreen(
                onBookClick = {
                    bookId ->
                    navController.navigate(FoliumAppScreen.Reader(bookId = bookId))
                },
                onSettingsButtonClicked = {
                    navController.navigate(
                        FoliumAppScreen.LibrarySettings
                    )
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        composable<FoliumAppScreen.Reader> {
            backStackEntry ->
            val readerRoute = backStackEntry.toRoute<FoliumAppScreen.Reader>() // Obtain the current route
            ReaderScreen(readerRoute.bookId, modifier = Modifier.fillMaxSize(),)
        }

        composable<FoliumAppScreen.LibrarySettings> {
            LibrarySettingsScreen(onBackClicked = {
                navController.popBackStack()
            },modifier = Modifier.fillMaxSize())
        }
    }
}