package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.ShelvedBook

@Composable
fun LibraryList(
    items: List<ShelvedBook>,
    onBookClick: (String) -> Unit,
    onBookHeld: (String) -> Unit,
    modifier: Modifier = Modifier,
    booksShown: () -> Float = { 1f },
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(items, key = { it.book.uri }) {
            LibraryListItem(
                shelved = it, onClick = onBookClick, onHeld = onBookHeld,
                modifier = Modifier.arriving(booksShown),
            )
        }
    }
}
