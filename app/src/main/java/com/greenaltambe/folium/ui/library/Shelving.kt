package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.ReadingProgress

private const val FINISHED_AT = 1.0 // only the last screen of the book

enum class ReadStatus(val label: String) {
    READING("Reading"), UNREAD("Unread"), FINISHED("Finished"), SET_ASIDE("Set aside")
}

enum class LibrarySort(val label: String) {
    RECENT("Recently read"), TITLE("Title"), AUTHOR("Author"), ADDED("Recently added")
}

enum class LibraryGroup(val label: String) { NONE("None"), SERIES("Series"), AUTHOR("Author") }

/** A book and what is known of the reading of it. */
data class ShelvedBook(
    val book: Book,
    val status: ReadStatus,
    val fraction: Float?, // how far through, when known
    val lastRead: Long, // 0 if never
    val addedAt: Long,
    val series: String? = null,
    val seriesIndex: Double? = null,
)

/** One place on a shelf: a book, or a series standing together. */
sealed interface ShelfEntry {
    val key: String
    val books: List<ShelvedBook>

    data class One(val shelved: ShelvedBook) : ShelfEntry {
        override val key get() = shelved.book.uri
        override val books get() = listOf(shelved)
    }

    data class Stack(val name: String, override val books: List<ShelvedBook>) : ShelfEntry {
        override val key get() = "series:$name"

        /** The one on top: being read, else the next to read. */
        val lead
            get() = books.find { it.status == ReadStatus.READING }
                ?: books.find { it.status != ReadStatus.FINISHED }
                ?: books.first()
    }
}

/** Entries under one heading, or under none. */
data class Section(val heading: String?, val entries: List<ShelfEntry>)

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
            // what was said by hand wins, including that it is in no series
            series = (state?.series ?: book.series)?.ifBlank { null },
            seriesIndex = if (state?.series != null) state.seriesIndex else book.seriesIndex,
        )
    }
}

// volumes in order, the unnumbered after them
private val byVolume = compareBy<ShelvedBook, Double?>(nullsLast()) { it.seriesIndex }
    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.book.title }

private val ShelvedBook.seriesKey get() = series?.trim()?.lowercase()

/**
 * Sets [books], already in the order wanted, out on shelves. With a series [opened] only its
 * volumes are shown, in their own order.
 */
fun layOut(books: List<ShelvedBook>, group: LibraryGroup, opened: String?): List<Section> {
    fun ones(list: List<ShelvedBook>) = list.map { ShelfEntry.One(it) }
    fun section(entries: List<ShelfEntry>) =
        if (entries.isEmpty()) emptyList() else listOf(Section(null, entries))

    if (opened != null) {
        val volumes = books.filter { it.seriesKey == opened.trim().lowercase() }
        return section(ones(volumes.sortedWith(byVolume)))
    }
    return when (group) {
        LibraryGroup.NONE -> section(ones(books))
        LibraryGroup.AUTHOR -> books.groupBy { it.book.author.orEmpty() }
            .map { (author, theirs) -> Section(author.ifBlank { "Unknown" }, ones(theirs)) }

        LibraryGroup.SERIES -> {
            val volumes = books.filter { it.series != null }.groupBy { it.seriesKey }
            val stood = mutableSetOf<String>()
            // a series stands where its first book in the order would
            section(books.mapNotNull { shelved ->
                val key = shelved.seriesKey
                val together = key?.let { volumes[it] }.orEmpty()
                when {
                    together.size < 2 -> ShelfEntry.One(shelved)
                    !stood.add(key!!) -> null
                    else -> together.sortedWith(byVolume)
                        .let { ShelfEntry.Stack(it.first().series!!, it) }
                }
            })
        }
    }
}

// "Vol. 21", "Book 3", "#4", or a short number that ends the title
private val MARKED = Regex("""(?i)(?:\bvol(?:ume)?\.?|\bbook|#)\s*(\d{1,3}(?:\.\d+)?)\b""")
private val TRAILING = Regex("""(?<![\d.])(\d{1,3}(?:\.\d+)?)\s*$""")

/** The volume number a title gives, if it gives one. */
fun volumeIn(title: String): Double? =
    (MARKED.findAll(title).lastOrNull() ?: TRAILING.find(title))?.groupValues?.get(1)?.toDouble()

/** The first whole number no volume in [taken] has: the first gap, else the one after the last. */
fun firstFree(taken: List<Double>): Double {
    var number = 1.0
    while (number in taken) number++
    return number
}

/**
 * The series and number to give each of [books], in the order picked. A [start] numbers them
 * from there; without one they are in the series unnumbered.
 */
fun seriesFor(
    books: List<ShelvedBook>,
    name: String,
    start: Double?,
    fromTitles: Boolean = false, // number each by what its title says instead
): List<Triple<ShelvedBook, String, Double?>> = books.mapIndexed { at, shelved ->
    val named = name.trim()
    val number = if (fromTitles) volumeIn(shelved.book.title) else start?.plus(at)
    Triple(shelved, named, number.takeIf { named.isNotEmpty() })
}

/** The books whose title, author and series answer [query], in [sort] order. */
fun arrange(books: List<ShelvedBook>, query: String, sort: LibrarySort): List<ShelvedBook> {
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
        val about = listOfNotNull(it.book.title, it.book.author, it.series).joinToString(" ")
        matchRank(about, query) != null
    }.sortedWith(order)
}

/** Something offered while a search is typed. */
sealed interface Suggestion {
    data class OfBook(val shelved: ShelvedBook) : Suggestion
    data class OfSeries(val name: String, val count: Int) : Suggestion
    data class OfAuthor(val name: String, val count: Int) : Suggestion
}

/** Up to [most] things [query] could mean: series and authors first, then books by their title. */
fun suggest(books: List<ShelvedBook>, query: String, most: Int = 6): List<Suggestion> {
    val wanted = query.trim()
    if (wanted.isEmpty()) return emptyList()
    // the better matches first, then by name
    fun <T> List<T>.matching(name: (T) -> String) =
        mapNotNull { item -> matchRank(name(item), wanted)?.let { item to it } }
            .sortedWith(
                compareBy<Pair<T, Int>> { it.second }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { name(it.first) }
            )
            .map { it.first }

    fun named(of: (ShelvedBook) -> String?) = books
        .filter { !of(it).isNullOrBlank() }
        .groupBy { of(it)!!.trim().lowercase() }
        .values.map { of(it.first())!!.trim() to it.size }
        .matching { it.first }
        .take(2)

    val series = named { it.series }.map { Suggestion.OfSeries(it.first, it.second) }
    val authors = named { it.book.author }.map { Suggestion.OfAuthor(it.first, it.second) }
    // a book may be found by its title and author together, the title counting for more
    val titles = books
        .mapNotNull { shelved ->
            val book = shelved.book
            val rank = matchRank(book.title, wanted)
                ?: matchRank("${book.title} ${book.author.orEmpty()}", wanted)?.plus(3)
                    // the author alone is the author's suggestion to make
                    ?.takeIf {
                        wanted.split(' ').any { word ->
                            word.isNotEmpty() && matchRank(book.title, word).let { it != null && it < 2 }
                        }
                    }
            rank?.let { shelved to it }
        }
        .sortedWith(
            compareBy<Pair<ShelvedBook, Int>> { it.second }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.first.book.title }
        )
        .take(most - series.size - authors.size)
        .map { Suggestion.OfBook(it.first) }
    return series + authors + titles
}
