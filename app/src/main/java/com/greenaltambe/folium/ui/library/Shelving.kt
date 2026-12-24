package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.data.db.CollectionBook
import com.greenaltambe.folium.data.db.BookCollection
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
    NONE("None"), SERIES("Series"), COLLECTION("Collection"), AUTHOR("Author"), STATUS("Status"), GENRE("Genre"), LANGUAGE("Language"),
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
    val collections: List<BookCollection> = emptyList(), // Favourites first, then by name
    val seriesByHand: Boolean = false, // the reader changed it, so there is a file's to go back to
) {
    // Keep saved progress intact when a book is manually marked as reading again.
    val progressMark: Float?
        get() = when (status) {
            ReadStatus.READING -> (fraction ?: 0f).coerceIn(0f, 0.99f)
            ReadStatus.FINISHED -> 1f
            else -> null
        }
}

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

        val nextToRead: ShelvedBook?
            get() = books.find { it.status == ReadStatus.READING }
                ?: books.find { it.status == ReadStatus.UNREAD }

        // Even a completed series still needs a cover.
        val lead get() = nextToRead ?: books.first()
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
internal fun folderOf(uri: String): String? {
    val id = URLDecoder.decode(uri.substringAfterLast("/document/", ""), "UTF-8")
    return when {
        '/' in id -> id.substringBeforeLast('/')
        // straight in the root of a drive, the drive is the folder
        ':' in id && id.endsWith(".epub", ignoreCase = true) -> id.substringBefore(':') + ":"
        else -> null
    }
}

internal fun folderName(path: String) = path.trimEnd(':').substringAfterLast('/').substringAfterLast(':')
    .let { if (it == "primary") "Phone storage" else it }

// "Whaling -- Fiction" is a catalogue's way of saying whaling
private fun genresOf(book: Book) =
    book.genres?.lineSequence()?.map { it.substringBefore("--") }?.toList().orEmpty()

private const val GENRE_KEY = "genre:"

/** Entries under one heading, or under none. */
data class Section(
    val heading: String?,
    val entries: List<ShelfEntry>,
    val key: String = heading.orEmpty(), // two sections may be called the same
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
    collections: List<BookCollection> = emptyList(),
    members: List<CollectionBook> = emptyList(),
): List<ShelvedBook> {
    val stateOf = states.associateBy { it.bookHash }
    val progressOf = progress.associateBy { it.bookHash }
    val hidden = states.filter { it.hidden }.map { it.bookHash }.toSet()
    val every = listOf(favourites) + collections.sortedWith(compareBy(NATURAL) { it.name })
    val collected = members.groupBy({ it.bookHash }, { it.collectionId })
    val shelved = books.filterNot { it.contentHash in hidden }.map { original ->
        val state = stateOf[original.contentHash]
        // what was typed by hand wins
        val book = original.copy(
            title = state?.title ?: original.title,
            author = state?.author ?: original.author,
        )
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
            seriesByHand = state?.series != null,
            collections = collected[book.contentHash].orEmpty().toSet()
                .let { mine -> every.filter { it.id in mine } },
        )
    }
    val removed = states.filter { it.series == "" }.map { it.bookHash }.toSet()
    return withGuessedSeries(shelved) { it.book.contentHash !in removed }
}

// "Name, Vol. 3", "Name - Volume 3 - Its Own Title", "Name Book 3", "Name #3"
private val MARKED_TITLE = Regex(
    """(?i)^(.+?)[\s,:;\-–—_]*(?:\bvol(?:ume)?\b\.?|\bbook\b|#)\s*(\d{1,3}(?:\.\d+)?)(?:\s*[:\-–—,_].*)?$"""
)

// "Name 3"
private val NUMBERED_TITLE = Regex("""^(.*\D)\s+(\d{1,3}(?:\.\d+)?)$""")

/** The series and number a title seems to give, such as "Mushoku Tensei" and 10. */
fun seriesInTitle(title: String): Pair<String, Double>? {
    // "(Light Novel)", "[Premium]" and the like come after the number
    val bare = title.replace(Regex("""\s*[(\[【（][^)\]】）]*[)\]】）]"""), "").trim()
    val found = MARKED_TITLE.find(bare) ?: NUMBERED_TITLE.find(bare) ?: return null
    val name = found.groupValues[1].trim().trimEnd(',', ':', ';', '-', '–', '—', '_').trim()
    return if (name.isEmpty()) null else name to found.groupValues[2].toDouble()
}

// A title is only a hint, so it is believed when another volume bears it out: two numbers under
// one name by one author, or a book already in a series of that name
private fun withGuessedSeries(
    books: List<ShelvedBook>,
    mayGuess: (ShelvedBook) -> Boolean,
): List<ShelvedBook> {
    fun key(shelved: ShelvedBook, series: String) =
        looseName(series) to firstAuthor(shelved.book.author)?.let(::looseName)

    val known = books.mapNotNull { shelved -> shelved.series?.let { key(shelved, it) to it } }
        .toMap()
    val guesses = books
        .filter { it.series == null && mayGuess(it) }
        .mapNotNull { shelved -> seriesInTitle(shelved.book.title)?.let { shelved to it } }
    val found = guesses.groupBy { (shelved, guess) -> key(shelved, guess.first) }
        .filter { (key, volumes) ->
            key in known || volumes.map { it.second.second }.distinct().size > 1
        }
    val given = found.flatMap { (key, volumes) ->
        val name = known[key] ?: usualSpelling(volumes.map { it.second.first })
        volumes.map { (shelved, guess) -> shelved.book.uri to (name to guess.second) }
    }.toMap()

    return books.map { shelved ->
        val (name, number) = given[shelved.book.uri] ?: return@map shelved
        shelved.copy(series = name, seriesIndex = number)
    }
}

// volumes in order, the unnumbered after them
private val byVolume = compareBy<ShelvedBook, Double?>(nullsLast()) { it.seriesIndex }
    .thenBy(NATURAL) { it.book.title }

private val ShelvedBook.seriesKey get() = series?.let(::looseName)

/**
 * Sets [books], already in the order wanted, out on shelves. With a series [opened] only its
 * volumes are shown, in their own order.
 */
fun layOut(books: List<ShelvedBook>, group: LibraryGroup, opened: String?): List<Section> {
    fun ones(list: List<ShelvedBook>) = list.map { ShelfEntry.One(it) }
    fun section(entries: List<ShelfEntry>) =
        if (entries.isEmpty()) emptyList() else listOf(Section(null, entries))

    if (opened != null) {
        val volumes = books.filter { it.seriesKey == looseName(opened) }
        return section(ones(volumes.sortedWith(byVolume)))
    }
    // a shelf for each name, in the order of the names, those with none last
    // a book with several names stands on the shelf of each
    fun shelvesOfEach(prefix: String, names: (ShelvedBook) -> List<String>) = books
        .flatMap { book ->
            val own = names(book).map { it.trim() }.filter { it.isNotEmpty() }
                .distinctBy(::looseName)
            if (own.isEmpty()) listOf(null to book) else own.map { it to book }
        }
        .groupBy { (name, _) -> name?.let(::looseName) }
        .map { (key, theirs) ->
            val heading = if (key == null) null else usualSpelling(theirs.map { it.first!! })
            Triple(key.orEmpty(), heading, theirs.map { it.second })
        }
        .sortedWith(compareBy(nullsLast(NATURAL)) { it.second })
        .map { (key, heading, theirs) ->
            Section(heading ?: "Unknown", ones(theirs), prefix + key)
        }
    fun shelves(name: (ShelvedBook) -> String?) = shelvesOfEach("") { listOfNotNull(name(it)) }

    return when (group) {
        LibraryGroup.NONE -> section(ones(books))
        // a book stands in every collection it is in
        LibraryGroup.COLLECTION -> {
            val held = books.flatMap { book -> book.collections.map { it to book } }
                .groupBy({ it.first }, { it.second })
            val named = held.keys.sortedWith(
                compareBy<BookCollection> { it.id != FAVOURITES }.thenBy(NATURAL) { it.name }
            ).map { Section(it.name, ones(held.getValue(it)), "collection:${it.id}") }
            val loose = books.filter { it.collections.isEmpty() }
            if (loose.isEmpty()) named
            else named + Section(
                if (named.isEmpty()) null else "Not in a collection", ones(loose), "",
            )
        }
        LibraryGroup.STATUS -> books.groupBy { it.status }.toSortedMap()
            .map { (status, theirs) -> Section(status.label, ones(theirs)) }
        LibraryGroup.GENRE -> shelvesOfEach(GENRE_KEY) { genresOf(it.book) }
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
            .map { (path, theirs) ->
                Section(path?.let(::folderName) ?: "Unknown", ones(theirs), path.orEmpty())
            }
        LibraryGroup.AUTHOR -> books
            .groupBy { firstAuthor(it.book.author)?.let(::looseName).orEmpty() }
            .map { (key, theirs) ->
                val heading = if (key.isEmpty()) "Unknown"
                else usualSpelling(theirs.map { firstAuthor(it.book.author)!! })
                Section(heading, ones(theirs), key)
            }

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
                        .let { ShelfEntry.Stack(usualSpelling(it.map { book -> book.series!! }), it) }
                }
            })
        }
    }
}

/** The key of the section that gathers the groups of one. */
const val OTHERS = "\u0000others"

// Status and collection names stay visible even when only one book matches.
internal fun groupsToGather(group: LibraryGroup, sections: List<Section>): Set<String> =
    when (group) {
        LibraryGroup.STATUS, LibraryGroup.COLLECTION -> emptySet()
        else -> smallGroups(sections)
    }

// An open category keeps its membership even when search would regroup singletons into Others.
internal fun withinCategory(matches: List<ShelvedBook>, section: Section?): List<ShelvedBook> {
    if (section == null) return emptyList()
    val members = section.entries.flatMap { it.books }.mapTo(hashSetOf()) { it.book.uri }
    return matches.filter { it.book.uri in members }
}

/** The groups holding one place only, when there are enough of them to be worth gathering. */
fun smallGroups(sections: List<Section>): Set<String> =
    sections.filter { it.heading != null && it.entries.size == 1 }.map { it.key }.toSet()
        .takeIf { it.size >= 3 }.orEmpty()

/** [sections] with those in [small] put together at the end, as "Others". */
fun gather(sections: List<Section>, small: Set<String>): List<Section> {
    val (few, rest) = sections.partition { it.key in small }
    if (few.isEmpty()) return sections
    return rest + Section("Others", few.flatMap { it.entries }.distinctBy { it.key }, OTHERS)
}

val favourites = BookCollection(FAVOURITES, "Favourites")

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
 * Numbers for books put in order by hand, counting up from [start]. Each is given as the number it
 * has and whether it is an extra: an extra takes no whole number of its own, but stands between the
 * one before and the next, as 2.5 does. It keeps its own fraction where that still falls in order.
 */
fun numberedByHand(books: List<Pair<Double?, Boolean>>, start: Double): List<Double> {
    val numbers = mutableListOf<Double>()
    var next = start
    var at = 0
    while (at < books.size) {
        if (!books[at].second) {
            numbers += next++
            at++
            continue
        }
        val run = books.drop(at).takeWhile { it.second }
        val before = next - 1
        val own = run.map { (number, _) -> number?.let { it % 1.0 }?.takeIf { it != 0.0 } }
        val kept = own.filterNotNull().let { it.size == run.size && it == it.sorted().distinct() }
        run.indices.forEach { i ->
            val part = if (kept) own[i]!! else (i + 1.0) / (run.size + 1)
            // to the tenth, or the hundredth where there are very many
            val round = if (run.size < 9) 10.0 else 100.0
            numbers += before + Math.round(part * round) / round
        }
        at += run.size
    }
    return numbers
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
        LibrarySort.PROGRESS -> turned(of {
            it.progressMark ?: if (it.status == ReadStatus.SET_ASIDE) it.fraction ?: 0f else 0f
        }.reversed())
        LibrarySort.ADDED -> turned(of { it.addedAt }.reversed())
    }.then(byTitle)
}

/** The books whose title, author, series, genres or publisher answer [query], in [sort] order. */
fun arrange(
    books: List<ShelvedBook>,
    query: String,
    sort: LibrarySort,
    reversed: Boolean = false,
): List<ShelvedBook> {
    return books.filter {
        val about = listOfNotNull(
            it.book.title, it.book.author, it.series, it.book.genres, it.book.publisher,
        ).joinToString(" ")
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
        .groupBy { looseName(of(it)!!) }
        .values.map { theirs -> usualSpelling(theirs.map { of(it)!! }) to theirs.size }
        .matching { it.first }
        .take(2)

    val series = named { it.series }.map { Suggestion.OfSeries(it.first, it.second) }
    val authors = named { firstAuthor(it.book.author) }.map { Suggestion.OfAuthor(it.first, it.second) }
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
