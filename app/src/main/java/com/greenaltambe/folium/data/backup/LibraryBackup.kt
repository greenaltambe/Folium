package com.greenaltambe.folium.data.backup

import com.greenaltambe.folium.data.db.BookCollection
import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.BookStateDao
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.BookmarkDao
import com.greenaltambe.folium.data.db.CollectionBook
import com.greenaltambe.folium.data.db.CollectionDao
import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.HighlightDao
import com.greenaltambe.folium.data.db.ReadingProgress
import com.greenaltambe.folium.data.db.ReadingProgressDao
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val VERSION = 1

/**
 * What the reader has done with the library, apart from the books themselves. Everything is kept
 * by the file's hash, so it finds its book again on another phone or in another folder.
 */
@Serializable
data class Backup(
    val folium: Int, // the version of this form; with no default, other files are turned down
    val books: List<BookState> = emptyList(),
    val progress: List<ReadingProgress> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val favourites: List<String> = emptyList(),
    val collections: List<SavedCollection> = emptyList(),
)

/** A collection by name, as its number means nothing elsewhere. */
@Serializable
data class SavedCollection(val name: String, val books: List<String> = emptyList())

private val json = Json { ignoreUnknownKeys = true }

fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

/** Throws when [text] is not a backup this version can read. */
fun decode(text: String): Backup = json.decodeFromString(Backup.serializer(), text)
    .also { require(it.folium in 1..VERSION) { "Made by a newer Folium" } }

/** What the backup says wins; where it says nothing, what is here stays. */
fun merged(mine: BookState?, theirs: BookState): BookState = if (mine == null) theirs else BookState(
    bookHash = theirs.bookHash,
    addedAt = minOf(mine.addedAt, theirs.addedAt),
    status = theirs.status ?: mine.status,
    series = theirs.series ?: mine.series,
    seriesIndex = if (theirs.series != null) theirs.seriesIndex else mine.seriesIndex,
    title = theirs.title ?: mine.title,
    author = theirs.author ?: mine.author,
    hidden = mine.hidden || theirs.hidden,
)

/** The places read more recently in the backup than here. */
fun later(mine: List<ReadingProgress>, theirs: List<ReadingProgress>): List<ReadingProgress> {
    val read = mine.associate { it.bookHash to it.updatedAt }
    return theirs.filter { it.updatedAt > (read[it.bookHash] ?: Long.MIN_VALUE) }
}

/** The ones not here already, ready to be given numbers of their own. */
fun newBookmarks(mine: List<Bookmark>, theirs: List<Bookmark>): List<Bookmark> {
    fun place(it: Bookmark) = Triple(it.bookHash, it.chapterIndex, it.chapterProgress)
    val held = mine.map(::place).toSet()
    return theirs.filterNot { place(it) in held }.map { it.copy(id = 0) }
}

fun newHighlights(mine: List<Highlight>, theirs: List<Highlight>): List<Highlight> {
    fun passage(it: Highlight) = listOf(it.bookHash, it.chapterIndex, it.start, it.end)
    val held = mine.map(::passage).toSet()
    return theirs.filterNot { passage(it) in held }.map { it.copy(id = 0) }
}

class LibraryBackup(
    private val states: BookStateDao,
    private val progress: ReadingProgressDao,
    private val bookmarks: BookmarkDao,
    private val highlights: HighlightDao,
    private val collections: CollectionDao,
) {
    suspend fun export(): String {
        val members = collections.observeMembers().first().groupBy({ it.collectionId }, { it.bookHash })
        return encode(
            Backup(
                folium = VERSION,
                books = states.observeAll().first(),
                progress = progress.observeAll().first(),
                bookmarks = bookmarks.getAll(),
                highlights = highlights.getAll(),
                favourites = members[FAVOURITES].orEmpty(),
                collections = collections.observeAll().first().map {
                    SavedCollection(it.name, members[it.id].orEmpty())
                },
            )
        )
    }

    /**
     * Adds [text]'s backup to what is here; nothing is taken away. The whole of it is read
     * before anything is written. Returns how many books it spoke of.
     */
    suspend fun import(text: String): Int {
        val backup = decode(text)
        val mine = states.observeAll().first().associateBy { it.bookHash }
        states.upsert(backup.books.map { merged(mine[it.bookHash], it) })
        later(progress.observeAll().first(), backup.progress).forEach { progress.upsert(it) }
        newBookmarks(bookmarks.getAll(), backup.bookmarks).forEach { bookmarks.insert(it) }
        newHighlights(highlights.getAll(), backup.highlights).forEach { highlights.insert(it) }

        collections.add(backup.favourites.map { CollectionBook(FAVOURITES, it) })
        val held = collections.observeAll().first().associate { it.name.lowercase() to it.id }
        backup.collections.forEach { saved ->
            val id = held[saved.name.lowercase()]
                ?: collections.insert(BookCollection(name = saved.name))
            collections.add(saved.books.map { CollectionBook(id, it) })
        }
        return (backup.books.map { it.bookHash } + backup.progress.map { it.bookHash })
            .distinct().size
    }
}
