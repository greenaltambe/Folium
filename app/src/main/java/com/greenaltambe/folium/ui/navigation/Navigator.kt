package com.greenaltambe.folium.ui.navigation

import com.greenaltambe.folium.ui.theme.Glide
import com.greenaltambe.folium.ui.theme.ARRIVE
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.library.LibraryScreen
import com.greenaltambe.folium.ui.library.LibrarySettingsScreen
import com.greenaltambe.folium.ui.reader.ReaderScreen

/**
* Navigator for the application navigation. This is the place where the navigation is defined.
* @param navController: [NavHostController]
*/
@Composable
fun Navigator(navController: NavHostController) {
    val opening = LocalBookOpening.current
    val glide = tween<IntOffset>(ARRIVE, easing = Glide)
    val glideFade = tween<Float>(ARRIVE, easing = Glide)

    NavHost(
        navController = navController,
        startDestination = FoliumAppScreen.Library,
        modifier = Modifier.fillMaxSize(),
        // a page comes right across, and the one beneath drifts a little way and dims
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = glide
            ) + fadeIn(tween(240))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = glide,
                targetOffset = { it / 4 }
            ) + fadeOut(glideFade, targetAlpha = 0.5f)
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = glide,
                initialOffset = { it / 4 }
            ) + fadeIn(glideFade, initialAlpha = 0.5f)
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = glide
            ) + fadeOut(tween(ARRIVE))
        },
    ) {
        composable<FoliumAppScreen.Library>(
            // a book opening has already filled the screen: the shelf stays put as the reader
            // fades in over it
            exitTransition = {
                if (targetState.destination.hasRoute<FoliumAppScreen.Reader>()) {
                    ExitTransition.KeepUntilTransitionsFinished
                } else null
            },
            // the book going back to the shelf is all the movement there is
            popEnterTransition = {
                if (opening.from != null) EnterTransition.None else null
            },
        ) {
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

        composable<FoliumAppScreen.Reader>(
            enterTransition = { fadeIn(tween(240)) },
            popExitTransition = {
                // not faded at all, only held: the page comes over it, and it must not be gone
                // before then or the shelf shows through for a moment
                if (opening.from != null) fadeOut(tween(260), targetAlpha = 0.99f) else null
            },
        ) {
            backStackEntry ->
            val readerRoute = backStackEntry.toRoute<FoliumAppScreen.Reader>() // Obtain the current route
            DisposableEffect(Unit) { onDispose { opening.readerLeft() } }
            ReaderScreen(readerRoute.bookId, modifier = Modifier.fillMaxSize(),)
        }

        composable<FoliumAppScreen.LibrarySettings> {
            LibrarySettingsScreen(onBackClicked = {
                navController.popBackStack()
            },modifier = Modifier.fillMaxSize())
        }
    }
}