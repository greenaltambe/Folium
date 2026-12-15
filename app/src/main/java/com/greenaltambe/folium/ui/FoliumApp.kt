package com.greenaltambe.folium.ui

import com.greenaltambe.folium.ui.incoming.IncomingSheet
import com.greenaltambe.folium.FoliumApplication
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.Modifier
import com.greenaltambe.folium.ui.library.components.BookOpening
import com.greenaltambe.folium.ui.library.components.BookOpeningState
import com.greenaltambe.folium.ui.library.components.LocalBookOpening
import com.greenaltambe.folium.ui.navigation.FoliumAppScreen
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.greenaltambe.folium.ui.navigation.Navigator
import kotlinx.coroutines.delay

/**
 * Top level composable that represents screens for the application.
 * @param navController: [NavHostController]
 */
@Composable
fun FoliumApp(
    navController: NavHostController = rememberNavController(),
    wordsAsked: Boolean = false, // by the review reminder
    onWordsShown: () -> Unit = {},
) {
    val opening = remember { BookOpeningState() }
    CompositionLocalProvider(LocalBookOpening provides opening) {
        // however the reader is left, its book goes back on the shelf
        val container = (LocalContext.current.applicationContext as FoliumApplication).container
        val entry by navController.currentBackStackEntryAsState()
        val reading = entry?.destination?.hasRoute<FoliumAppScreen.Reader>() == true
        var wasReading by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(entry) {
            if (entry == null) return@LaunchedEffect
            if (wasReading && !reading) {
                opening.close()
                // once the place has been written down
                delay(2_000)
                container.syncer.auto()
            }
            wasReading = reading
        }
        val incoming = (LocalContext.current.applicationContext as FoliumApplication)
            .container.incomingBooks
        LaunchedEffect(incoming.toOpen, entry == null) {
            val book = incoming.toOpen
            if (book == null || entry == null) return@LaunchedEffect
            incoming.opened()
            navController.navigate(FoliumAppScreen.Reader(bookId = book)) {
                popUpTo(FoliumAppScreen.Library)
            }
        }
        Box(Modifier.fillMaxSize()) {
            Navigator(navController, wordsAsked, onWordsShown)
            BookOpening(opening) { navController.navigate(FoliumAppScreen.Reader(bookId = it)) }
            IncomingSheet(incoming)
        }
    }
}