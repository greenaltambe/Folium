package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.greenaltambe.folium.data.db.Book
import kotlin.collections.forEach

@Composable
fun LibraryList(items: List<Book>, onBookClick: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
    ) {
        items.forEach {
            item {
                LibraryListItem(book = it, onClick = onBookClick)
            }
        }
    }
}
