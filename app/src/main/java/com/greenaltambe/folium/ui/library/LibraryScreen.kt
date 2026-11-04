package com.greenaltambe.folium.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.greenaltambe.folium.ui.components.LibraryTopBar

@Composable
fun LibraryScreen(onBookClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            LibraryTopBar(
                onClickHamburgerMenu = {
                    TODO("Settings sidebar not implemented yet")
                }
            )
        }
    ) {
        paddingValues ->
        Column (
            modifier = modifier.padding(paddingValues)
        ) {
            Text(text = "Library")
            Button(
                onClick = { onBookClick("1") }
            ) {
                Text(text = "Book 1")
            }
        }
    }
}