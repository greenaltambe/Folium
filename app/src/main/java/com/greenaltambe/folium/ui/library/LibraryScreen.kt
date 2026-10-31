package com.greenaltambe.folium.ui.library

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun LibraryScreen(onBookClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = "Library"
    )

    Button(
        onClick = { onBookClick("book1") },
        modifier = modifier
    ) {
        Text(text = "Open Book")
    }
}