package com.greenaltambe.folium.ui.reader

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ReaderScreen(bookId: String, modifier: Modifier = Modifier) {
    Text(
        text = "Reader $bookId",
        modifier = modifier
    )
}