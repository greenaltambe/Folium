package com.greenaltambe.folium.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.greenaltambe.folium.ui.navigation.Navigator

/**
 * Top level composable that represents screens for the application.
 * @param navController: [NavHostController]
 */
@Composable
fun FoliumApp(navController: NavHostController = rememberNavController()) {
    Navigator(navController)
}