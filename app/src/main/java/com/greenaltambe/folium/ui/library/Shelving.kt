package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.ReadingProgress

private const val FINISHED_AT = 0.98 // the last pages are rarely part of the story

enum class ReadStatus(val label: String) {
    READING("Reading"), UNREAD("Unread"), FINISHED("Finished"), SET_ASIDE("Set aside")
}

enum class LibrarySort(val label: String) {
    RECENT("Recently read"), TITLE("Title"), AUTHOR("Author"), ADDED("Recently added")
}

/** A book and what is known of the reading of it. */
data class ShelvedBook(
    val book: Book,
    val status: ReadStatus,
    val fraction: Float?, // how far through, when known
    val lastRead: Long, // 0 if never
    val addedAt: Long,
)

/** What was [chosen] by hand wins; otherwise the reading says. */
fun statusOf(chosen: String?, progress: ReadingProgress?): ReadStatus =
    ReadStatus.entries.find { it.name == chosen }
        ?: when {
            progress == null -> ReadStatus.UNREAD
            (progress.fraction ?: 0.0) >= FINISHED_AT -> ReadStatus.FINISHED
            else -> ReadStatus.READING
        }

fun shelve(
    books: List<Book>,
    states: List<BookState>,
    progress: List<ReadingProgress>,
): List<ShelvedBook> {
    val stateOf = states.associateBy { it.bookHash }
    val progressOf = progress.associateBy { it.bookHash }
    return books.map { book ->
        val state = stateOf[book.contentHash]
        val read = progressOf[book.contentHash]
        val status = statusOf(state?.status, read)
        ShelvedBook(
            book = book,
            status = status,
            fraction = read?.fraction?.toFloat(),
            lastRead = if (status == ReadStatus.UNREAD) 0 else read?.updatedAt ?: 0,
            addedAt = state?.addedAt ?: 0,
        )
    }
}

/** The books whose title or author holds [query], in [sort] order. */
fun arrange(books: List<ShelvedBook>, query: String, sort: LibrarySort): List<ShelvedBook> {
    val wanted = query.trim()
    val byTitle = compareBy<ShelvedBook, String>(String.CASE_INSENSITIVE_ORDER) { it.book.title }
    val order = when (sort) {
        LibrarySort.RECENT -> compareByDescending<ShelvedBook> { it.lastRead }
            .thenByDescending { it.addedAt }.then(byTitle)
        LibrarySort.TITLE -> byTitle
        LibrarySort.AUTHOR -> compareBy<ShelvedBook, String>(String.CASE_INSENSITIVE_ORDER) {
            it.book.author.orEmpty()
        }.then(byTitle)
        LibrarySort.ADDED -> compareByDescending<ShelvedBook> { it.addedAt }.then(byTitle)
    }
    return books.filter {
        it.book.title.contains(wanted, ignoreCase = true) ||
                it.book.author.orEmpty().contains(wanted, ignoreCase = true)
    }.sortedWith(order)
}
