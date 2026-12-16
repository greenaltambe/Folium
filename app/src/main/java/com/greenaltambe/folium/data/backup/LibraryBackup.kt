package com.greenaltambe.folium.data.backup

import kotlin.math.abs
import com.greenaltambe.folium.data.db.BookCollection
import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.collectionOf
import com.greenaltambe.folium.data.db.ChangeDao
import com.greenaltambe.folium.data.db.Change
import com.greenaltambe.folium.data.db.BookStateDao
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.BookmarkDao
import com.greenaltambe.folium.data.db.CollectionBook
import com.greenaltambe.folium.data.db.CollectionDao
import com.greenaltambe.folium.data.db.CustomReaderTheme
import com.greenaltambe.folium.data.db.CustomReaderThemeDao
import com.greenaltambe.folium.data.dictionary.DictionaryRepository
import com.greenaltambe.folium.data.preferences.FontRepository
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.data.preferences.SavedSetting
import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.HighlightDao
import com.greenaltambe.folium.data.db.ReadingProgress
import com.greenaltambe.folium.data.db.ReadingProgressDao
import com.greenaltambe.folium.data.db.ReadingSession
import com.greenaltambe.folium.data.db.ReadingSessionDao
import com.greenaltambe.folium.data.db.ReviewLog
import com.greenaltambe.folium.data.db.ReviewLogDao
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.db.WordDao
import com.greenaltambe.folium.data.sync.SyncedLibrary
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val VERSION = 2
private const val LIBRARY = "library.json"
private const val FONTS = "fonts/"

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
    val settings: List<SavedSetting> = emptyList(),
    val dictionarySettings: List<SavedSetting> = emptyList(),
    val themes: List<CustomReaderTheme> = emptyList(),
    val words: List<SavedWord> = emptyList(),
    val sessions: List<ReadingSession> = emptyList(),
    val reviews: List<ReviewLog> = emptyList(),
    val changes: List<Change> = emptyList(), // when things were removed or changed
)

/** A collection by name, as its number means nothing elsewhere. */
@Serializable
data class SavedCollection(val name: String, val books: List<String> = emptyList())

private val json = Json { ignoreUnknownKeys = true }

fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

/** Throws when [text] is not a backup this version can read. */
fun decode(text: String): Backup = json.decodeFromString(Backup.serializer(), text)
    .also { require(it.folium in 1..VERSION) { "Made by a newer Folium" } }

/** Writes [backup] and the [fonts] as one zip file. */
fun pack(backup: Backup, fonts: List<File>, out: OutputStream) {
    ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry(LIBRARY))
        zip.write(encode(backup).toByteArray())
        fonts.forEach { font ->
            zip.putNextEntry(ZipEntry(FONTS + font.name))
            font.inputStream().use { it.copyTo(zip) }
        }
    }
}

/**
 * Reads what [pack] wrote, or the bare text of an older backup. Each font goes to [font], but
 * only once the rest has been read and found good.
 */
suspend fun unpack(input: InputStream, font: suspend (String, InputStream) -> Unit): Backup {
    val buffered = input.buffered()
    buffered.mark(2)
    val zipped = buffered.read() == 'P'.code && buffered.read() == 'K'.code
    buffered.reset()
    if (!zipped) return decode(buffered.readBytes().decodeToString())

    val zip = ZipInputStream(buffered)
    // the library is written first
    require(zip.nextEntry?.name == LIBRARY) { "Not a Folium backup" }
    val backup = decode(zip.readBytes().decodeToString())
    while (true) {
        val entry = zip.nextEntry ?: break
        if (entry.name.startsWith(FONTS)) font(entry.name.substringAfterLast('/'), zip)
    }
    return backup
}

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

/** The later lookup wins, keeping the first date, and a meaning where only one has it. */
fun merged(mine: SavedWord?, theirs: SavedWord): SavedWord {
    if (mine == null) return theirs
    val (newer, older) = if (theirs.lookedAt > mine.lookedAt) theirs to mine else mine to theirs
    // review goes by whichever was answered later, on either phone
    // (a word started over carries its date below nought)
    val reviewed = if (abs(theirs.reviewedAt) > abs(mine.reviewedAt)) theirs else mine
    val aside = if (abs(theirs.asideAt) > abs(mine.asideAt)) theirs else mine
    return newer.copy(
        asideAt = aside.asideAt,
        box = reviewed.box,
        dueAt = reviewed.dueAt,
        reviewedAt = reviewed.reviewedAt,
        meaning = newer.meaning.ifEmpty { older.meaning },
        createdAt = minOf(mine.createdAt, theirs.createdAt),
    )
}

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
    private val themes: CustomReaderThemeDao,
    private val preferences: ReaderPreferencesRepository,
    private val dictionaries: DictionaryRepository,
    private val fonts: FontRepository,
    private val words: WordDao,
    private val sessions: ReadingSessionDao,
    private val reviews: ReviewLogDao,
    private val changes: ChangeDao,
) : SyncedLibrary {
    suspend fun export(out: OutputStream) {
        pack(snapshot(withSettings = true), fonts.files(), out)
    }

    /** Everything kept here but the books; [withSettings] adds how the app is set up. */
    override suspend fun snapshot(withSettings: Boolean): Backup {
        val members = collections.observeMembers().first().groupBy({ it.collectionId }, { it.bookHash })
        return Backup(
            folium = VERSION,
            books = states.observeAll().first(),
            progress = progress.observeAll().first(),
            bookmarks = bookmarks.getAll(),
            highlights = highlights.getAll(),
            favourites = members[FAVOURITES].orEmpty(),
            collections = collections.observeAll().first().map {
                SavedCollection(it.name, members[it.id].orEmpty())
            },
            settings = if (withSettings) preferences.savedSettings() else emptyList(),
            dictionarySettings = if (withSettings) dictionaries.savedSettings() else emptyList(),
            themes = if (withSettings) themes.observeAll().first() else emptyList(),
            words = words.getAll(),
            sessions = sessions.getAll(),
            reviews = reviews.getAll(),
            changes = changes.getAll(),
        )
    }

    /**
     * Adds [input]'s backup to what is here; nothing is taken away, though its settings take
     * the place of these. Returns how many books it spoke of.
     */
    suspend fun import(input: InputStream): Int {
        return absorb(unpack(input, fonts::restore), withSettings = true)
    }

    /** Adds [backup] to what is here, as [import] does; [withSettings] takes its settings too. */
    override suspend fun absorb(backup: Backup, withSettings: Boolean): Int {
        if (withSettings) {
            backup.themes.forEach { themes.upsert(it) }
            preferences.restoreSettings(backup.settings)
            dictionaries.restoreSettings(backup.dictionarySettings)
        }
        later(progress.observeAll().first(), backup.progress).forEach { progress.upsert(it) }
        // only what is missing, and in one go: the history is long, and every write has the
        // screens showing it work everything out again
        val timed = sessions.getAll().map { it.bookHash to it.startedAt }.toSet()
        backup.sessions.filterNot { (it.bookHash to it.startedAt) in timed }
            .takeIf { it.isNotEmpty() }?.let { sessions.addAll(it) }
        val answered = reviews.getAll().map { it.word to it.at }.toSet()
        backup.reviews.filterNot { (it.word to it.at) in answered }
            .takeIf { it.isNotEmpty() }?.let { reviews.addAll(it) }
        // another device's removals and changes are followed; a backup only ever adds
        if (withSettings) addAll(backup) else follow(backup)
        return (backup.books.map { it.bookHash } + backup.progress.map { it.bookHash })
            .distinct().size
    }

    private suspend fun addAll(backup: Backup) {
        val mine = states.observeAll().first().associateBy { it.bookHash }
        states.upsert(backup.books.map { merged(mine[it.bookHash], it) })
        newBookmarks(bookmarks.getAll(), backup.bookmarks).forEach { bookmarks.insert(it) }
        newHighlights(highlights.getAll(), backup.highlights).forEach { highlights.insert(it) }
        backup.words.forEach { words.upsert(merged(words.get(it.word), it)) }

        collections.add(backup.favourites.map { CollectionBook(FAVOURITES, it) })
        val held = collections.observeAll().first().associate { it.name.lowercase() to it.id }
        backup.collections.forEach { saved ->
            val id = held[saved.name.lowercase()]
                ?: collections.insert(BookCollection(name = saved.name))
            collections.add(saved.books.map { CollectionBook(id, it) })
        }
    }

    // through the unnoted ways in, so that their times are kept and not replaced by now
    private suspend fun follow(theirs: Backup) {
        val plan = plan(snapshot(withSettings = false), theirs)
        changes.upsert(plan.changes)
        states.upsert(plan.books)

        plan.dropHighlights.forEach { highlights.remove(it.id) }
        plan.editHighlights.forEach {
            highlights.paint(it.id, it.color)
            highlights.write(it.id, it.note)
        }
        plan.addHighlights.forEach { highlights.put(it) }
        plan.dropBookmarks.forEach { bookmarks.remove(it.id) }
        plan.addBookmarks.forEach { bookmarks.put(it) }
        plan.words.forEach { words.put(it) }
        plan.dropWords.forEach { words.remove(it) }

        plan.addCollections.forEach { collections.put(BookCollection(name = it)) }
        val ids = collections.observeAll().first()
            .associate { collectionOf(it.name) to it.id } + ("" to FAVOURITES)
        plan.dropMembers.forEach { member ->
            ids[collectionOf(member.collection)]?.let { collections.take(it, listOf(member.bookHash)) }
        }
        collections.putMembers(plan.addMembers.mapNotNull { member ->
            ids[collectionOf(member.collection)]?.let { CollectionBook(it, member.bookHash) }
        })
        plan.dropCollections.forEach { name ->
            ids[collectionOf(name)]?.let {
                collections.empty(it)
                collections.drop(it)
            }
        }
    }
}
