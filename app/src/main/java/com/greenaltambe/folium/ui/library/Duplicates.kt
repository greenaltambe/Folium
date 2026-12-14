package com.greenaltambe.folium.ui.library

/**
 * The books that seem to be there more than once: one title by one author, at one place in a
 * series. Copies of one file are among them.
 */
fun duplicates(books: List<ShelvedBook>): List<List<ShelvedBook>> = books
    .groupBy {
        Triple(
            looseName(it.book.title),
            firstAuthor(it.book.author)?.let(::looseName),
            it.seriesIndex,
        )
    }
    .values
    .filter { it.size > 1 }
    .sortedBy { it.first().book.title.lowercase() }
