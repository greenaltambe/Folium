package com.greenaltambe.folium.ui.library

import java.util.Locale
import java.net.URLDecoder
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.ReadingProgress

private const val FINISHED_AT = 1.0 // only the last screen of the book

enum class ReadStatus(val label: String) {
    READING("Reading"), UNREAD("Unread"), FINISHED("Finished"), SET_ASIDE("Set aside")
}

/** [forward] and [backward] say what the order is, one way round and the other. */
enum class LibrarySort(val label: String, val forward: String, val backward: String) {
    RECENT("Recently read", "Newest first", "Oldest first"),
    TITLE("Title", "A to Z", "Z to A"),
    AUTHOR("Author", "A to Z", "Z to A"),
    SERIES("Series", "A to Z", "Z to A"),
    PROGRESS("Progress", "Most read first", "Least read first"),
    ADDED("Recently added", "Newest first", "Oldest first"),
}

enum class LibraryGroup(val label: String) {
    NONE("None"), SERIES("Series"), AUTHOR("Author"), STATUS("Status"), GENRE("Genre"), LANGUAGE("Language"),
    PUBLISHER("Publisher"), YEAR("Year"), FOLDER("Folder")
}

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

// names as a person would order them: "Vol 2" before "Vol 10", and no heed to a leading article
private val NATURAL = Comparator<String> { a, b ->
    val first = sortable(a)
    val second = sortable(b)
    var at = 0
    while (at < minOf(first.size, second.size)) {
        val x = first[at]
        val y = second[at]
        val order = if (x[0].isDigit() && y[0].isDigit()) {
            val m = x.trimStart('0')
            val n = y.trimStart('0')
            if (m.length != n.length) m.length - n.length else m.compareTo(n)
        } else x.compareTo(y, ignoreCase = true)
        if (order != 0) return@Comparator order
        at++
    }
    first.size - second.size
}

private val ARTICLE = Regex("""(?i)^(the|an|a)\s+""")
private val RUNS = Regex("""\d+|\D+""")

private fun sortable(name: String) =
    RUNS.findAll(name.trim().replaceFirst(ARTICLE, "")).map { it.value }.toList()

// "en-GB" and "en" are both English; "und" is a book saying it does not know
private fun languageName(tag: String?): String? {
    val code = tag?.trim()?.substringBefore('-')?.substringBefore('_')?.lowercase()
    if (code.isNullOrEmpty() || code == "und") return null
    return Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH).ifEmpty { code }
}

// the folder part of a file's address, such as "primary:Books/Fantasy". Some providers number
// their files instead, which says nothing of where they are
private fun folderOf(uri: String): String? {
    val id = URLDecoder.decode(uri.substringAfterLast("/document/", ""), "UTF-8")
    return when {
        '/' in id -> id.substringBeforeLast('/')
        // straight in the root of a drive, the drive is the folder
        ':' in id && id.endsWith(".epub", ignoreCase = true) -> id.substringBefore(':') + ":"
        else -> null
    }
}

private fun folderName(path: String) = path.trimEnd(':').substringAfterLast('/').substringAfterLast(':')
    .let { if (it == "primary") "Phone storage" else it }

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
    .thenBy(NATURAL) { it.book.title }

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
    // a shelf for each name, in the order of the names, those with none last
    fun shelves(name: (ShelvedBook) -> String?) = books
        .groupBy { name(it)?.trim()?.ifEmpty { null }?.lowercase() }
        .entries.sortedWith(compareBy(nullsLast(NATURAL)) { it.key })
        .map { (key, theirs) ->
            Section(if (key == null) "Unknown" else name(theirs.first())!!.trim(), ones(theirs))
        }

    return when (group) {
        LibraryGroup.NONE -> section(ones(books))
        LibraryGroup.STATUS -> books.groupBy { it.status }.toSortedMap()
            .map { (status, theirs) -> Section(status.label, ones(theirs)) }
        // a book stands in one place, so under the first genre it names
        LibraryGroup.GENRE -> shelves { it.book.genres?.lineSequence()?.firstOrNull() }
        LibraryGroup.LANGUAGE -> shelves { languageName(it.book.language) }
        LibraryGroup.PUBLISHER -> shelves { it.book.publisher }
        // the newest first
        LibraryGroup.YEAR -> books.groupBy { it.book.year }
            .entries.sortedWith(compareBy(nullsLast(reverseOrder())) { it.key })
            .map { (year, theirs) -> Section(year?.toString() ?: "Unknown", ones(theirs)) }
        // by the whole path, so that two folders of one name stay apart
        LibraryGroup.FOLDER -> books.groupBy { folderOf(it.book.uri) }
            .entries.sortedWith(
                compareBy(nullsLast(NATURAL)) { it.key?.let(::folderName) }
            )
            .map { (path, theirs) -> Section(path?.let(::folderName) ?: "Unknown", ones(theirs)) }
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

// books with nothing to go by stay at the end, whichever way round the rest are
private fun order(sort: LibrarySort, reversed: Boolean): Comparator<ShelvedBook> {
    val byTitle = compareBy<ShelvedBook, String>(NATURAL) { it.book.title }
    fun turned(by: Comparator<ShelvedBook>) = if (reversed) by.reversed() else by
    fun <T : Comparable<T>> of(value: (ShelvedBook) -> T) =
        Comparator<ShelvedBook> { a, b -> value(a).compareTo(value(b)) }

    return when (sort) {
        LibrarySort.RECENT -> compareBy<ShelvedBook> { it.lastRead == 0L }
            .then(turned(of { it.lastRead }.reversed().thenByDescending { it.addedAt }))
        LibrarySort.TITLE -> turned(byTitle)
        LibrarySort.AUTHOR -> compareBy<ShelvedBook> { it.book.author.isNullOrBlank() }
            .then(turned(compareBy(NATURAL) { it.book.author.orEmpty() }))
        LibrarySort.SERIES -> compareBy<ShelvedBook> { it.series == null }
            .then(turned(compareBy(NATURAL) { it.series.orEmpty() }))
            .then(byVolume)
        LibrarySort.PROGRESS -> compareBy<ShelvedBook> { it.status == ReadStatus.FINISHED }
            .then(turned(of {
                if (it.status == ReadStatus.UNREAD) 0f else it.fraction ?: 0f
            }.reversed()))
        LibrarySort.ADDED -> turned(of { it.addedAt }.reversed())
    }.then(byTitle)
}

/** The books whose title, author and series answer [query], in [sort] order. */
fun arrange(
    books: List<ShelvedBook>,
    query: String,
    sort: LibrarySort,
    reversed: Boolean = false,
): List<ShelvedBook> {
    return books.filter {
        val about = listOfNotNull(it.book.title, it.book.author, it.series).joinToString(" ")
        matchRank(about, query) != null
    }.sortedWith(order(sort, reversed))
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
