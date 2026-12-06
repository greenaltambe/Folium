package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.greenaltambe.folium.data.db.Book

@Composable
fun LibraryListItem(book: Book, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
    ) {
        Text(
            text = book.title,
            modifier = modifier
        )
        if (book.author != null) {
            Text(
                text = book.author,
                modifier = modifier
            )
        }
        Text(
            text = book.directoryUri,
            modifier = modifier
        )
        if(book.coverPath != null) {
            Text(
                text = book.coverPath,
                modifier = modifier
            )
        }
        Button(
            onClick = { onClick(book.uri) }
        ) {
            Text(text = "Open")
        }
    }
}