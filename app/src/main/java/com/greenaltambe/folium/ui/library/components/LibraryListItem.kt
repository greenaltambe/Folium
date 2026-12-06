package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.folium.data.db.Book

@Composable
fun LibraryListItem(book: Book, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
    ) {
        AsyncImage(
            model = book.coverPath,
            contentDescription = book.title + " cover.",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 80.dp, height = 120.dp)
        )
        Column {
            Text(
                text = book.title,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = book.author ?: "No author",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "Size: ",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = book.sizeBytes.toString(),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = { onClick(book.uri) }
            ) {
                Text(text = "Open")
            }
        }
    }
}