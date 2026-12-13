package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.folium.data.parser.BookImage
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.data.parser.chapterImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The pictures found so far; kept while the book is open, so it is only looked through once. */
internal class ImageScan(private val book: BookSession) {
    val found = mutableStateListOf<BookImage>()
    var searched by mutableIntStateOf(0) // chapters looked through
        private set
    val chapters = book.book.spine.size
    private val seen = mutableSetOf<String>() // an ornament used everywhere is listed once

    suspend fun run() {
        while (searched < chapters) {
            val index = searched
            val href = book.book.spine[index].href
            val images = withContext(Dispatchers.IO) {
                val html = book.read(href.removePrefix("/"))?.decodeToString().orEmpty()
                chapterImages(html, href, index) { Uri.decode(it) }
            }
            found.addAll(images.filter { seen.add(it.path) })
            searched++
        }
    }
}

/** Every picture in the book, two to a line under their chapters. */
@Composable
internal fun ReaderImageList(
    scan: ImageScan,
    book: BookSession,
    chapterTitle: (Int) -> String,
    state: LazyGridState,
    onSelected: (BookImage) -> Unit,
) {
    LaunchedEffect(scan) { scan.run() }
    val done = scan.searched >= scan.chapters
    if (!done) {
        LinearProgressIndicator(
            progress = { scan.searched.toFloat() / scan.chapters },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
    if (scan.found.isEmpty()) {
        SavedEmpty(
            Icons.Default.Image,
            if (done) "No pictures in this book" else "Looking for pictures…",
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        scan.found.groupBy { it.chapterIndex }.forEach { (chapter, images) ->
            item(key = "chapter-$chapter", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = chapterTitle(chapter),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            // one left over at the end takes the whole line, to sit in its middle
            fun alone(index: Int) = images.size % 2 == 1 && index == images.lastIndex
            itemsIndexed(
                images,
                key = { _, image -> image.path },
                span = { index, _ -> GridItemSpan(if (alone(index)) maxLineSpan else 1) },
            ) { index, image ->
                val bytes by produceState<ByteArray?>(null, image.path) {
                    value = withContext(Dispatchers.IO) { book.read(image.path) }
                }
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = bytes,
                        contentDescription = "Picture ${image.ordinal + 1}, ${chapterTitle(chapter)}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            // as wide as the ones that come in pairs
                            .fillMaxWidth(if (alone(index)) 0.49f else 1f)
                            // taller than wide, as most drawings in books are
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onSelected(image) },
                    )
                }
            }
        }
    }
}
