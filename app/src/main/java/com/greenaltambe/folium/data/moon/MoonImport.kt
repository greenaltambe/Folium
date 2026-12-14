package com.greenaltambe.folium.data.moon

import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import com.greenaltambe.folium.data.parser.normalizeForSearch
import com.greenaltambe.folium.data.db.HighlightDao
import com.greenaltambe.folium.data.db.Highlight
import android.content.Context
import android.net.Uri
import android.util.Log
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.db.ReadingProgress
import com.greenaltambe.folium.data.db.ReadingProgressDao
import com.greenaltambe.folium.data.db.ReadingSession
import com.greenaltambe.folium.data.db.ReadingSessionDao
import com.greenaltambe.folium.data.parser.EpubParser
import com.greenaltambe.folium.data.parser.chapterText
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Stretches of an unmatched book are kept under its name, marked as such. */
const val MOON = "moon:"

private const val SHORTEST = 30_000L // as for reading here, less is only a look

/** What is to be written for each book, by the hash or name it is kept under. */
fun stretches(books: List<Pair<MoonBook, MoonPlan.Found?>>): List<ReadingSession> =
    books.groupBy { (book, found) -> found?.hash ?: named(book) }.flatMap { (hash, same) ->
        // the same title in two formats is kept together, a day's times added up
        same.flatMap { it.first.days }.groupBy { it.day }.mapNotNull { (day, all) ->
            val millis = all.sumOf { it.millis }
            if (millis < SHORTEST) null else ReadingSession(
                hash, noonOf(day), millis,
                toFraction = all.mapNotNull { it.percent }.maxOrNull()?.let { it / 100 },
            )
        }
    }

private fun named(book: MoonBook) = MOON + book.name.substringBeforeLast('.')

/** How an import went. */
class MoonResult(
    val placed: Int,
    val kept: Int, // places left as they were here
    val missed: List<Pair<String, Int>>, // by book, the highlights not found
)

/** What an import would bring, before any of it is kept. [here] books were found in the library. */
class MoonPlan(
    val books: List<Pair<MoonBook, Found?>>,
) {
    class Found(val hash: String, val uri: String)

    private val read = books.filter { (book, _) -> book.days.any { it.millis >= SHORTEST } }
    val withTime = read.size
    val here = read.count { it.second != null }
    val days = read.flatMap { it.first.days }.map { it.day }.distinct().size
    val millis = read.sumOf { (book, _) -> book.days.filter { it.millis >= SHORTEST }.sumOf { it.millis } }
    val places = books.count { (book, found) -> found != null && (book.percent ?: 0.0) > 0 }
    val highlights = books.sumOf { (book, found) -> if (found != null) book.highlights.size else 0 }
    val elsewhere = books.sumOf { (book, found) -> if (found == null) book.highlights.size else 0 }
}

/** Brings reading history and places over from a Moon+ Reader backup. */
class MoonImport(
    private val context: Context,
    private val books: BookRepository,
    private val sessions: ReadingSessionDao,
    private val progress: ReadingProgressDao,
    private val parser: EpubParser,
    private val highlights: HighlightDao,
) {
    // held here, so that leaving the page neither loses sight of an import nor allows a second
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var busy by mutableStateOf(false)
        private set
    var plan by mutableStateOf<MoonPlan?>(null)
        private set
    var said by mutableStateOf<String?>(null)
        private set

    fun look(backup: Uri) = work(
        "Looking through the backup…",
        "Could not read that file. Is it a Moon+ Reader backup (.mrpro)?",
    ) {
        plan = read(backup)
        said = null
    }

    fun bring() {
        val found = plan ?: return
        work("Importing…", "The import stopped part way. Trying again is safe.") {
            val result = keep(found) { said = "Importing $it of ${found.books.size}…" }
            said = told(result)
        }
    }

    private fun work(saying: String, failed: String, task: suspend () -> Unit) {
        if (busy) return
        busy = true
        said = saying
        scope.launch {
            try {
                task()
                if (saying.startsWith("Importing")) plan = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MoonImport", failed, e)
                plan = null
                said = failed
            } finally {
                busy = false
            }
        }
    }

    private fun told(result: MoonResult) = buildString {
        append("Imported. See Statistics and Journal.")
        if (result.placed > 0) append("\nPlaces set: ${result.placed}.")
        if (result.kept > 0) append("\nPlaces left as Folium had them: ${result.kept}.")
        if (result.missed.isNotEmpty()) {
            append("\nHighlights not found:")
            result.missed.sortedByDescending { it.second }.forEach { (name, many) ->
                append("\n• $name: $many")
            }
        }
    }

    private suspend fun read(backup: Uri): MoonPlan = withContext(Dispatchers.IO) {
        val copy = File.createTempFile("moon", ".zip", context.cacheDir)
        val scratch = File.createTempFile("moon", ".db", context.cacheDir)
        try {
            checkNotNull(context.contentResolver.openInputStream(backup)).use { from ->
                copy.outputStream().use(from::copyTo)
            }
            val here = books.observeBooks().first().mapNotNull { book ->
                val hash = book.contentHash ?: return@mapNotNull null
                val name = Uri.decode(book.uri).substringAfterLast('/').substringAfterLast(':')
                name.lowercase() to MoonPlan.Found(hash, book.uri)
            }.toMap()
            MoonPlan(readMoonBackup(copy, scratch).map { it to here[fileKey(it.name)] })
        } finally {
            copy.delete()
            scratch.delete()
            File(scratch.path + "-journal").delete()
        }
    }

    // Keeps what was found. A place already kept here is left alone, and doing it twice adds
    // nothing. [done] is told how many books have been gone through
    private suspend fun keep(plan: MoonPlan, done: (Int) -> Unit): MoonResult =
        withContext(Dispatchers.IO) {
            // what was brought over before a book was added here is now the book's own
            plan.books.forEach { (book, found) -> if (found != null) sessions.delete(named(book)) }
            stretches(plan.books).forEach { sessions.set(it) }

            var placed = 0
            var kept = 0
            val missed = mutableListOf<Pair<String, Int>>()
            plan.books.forEachIndexed { at, (book, found) ->
                if (found != null) {
                    val wanted = (book.percent ?: 0.0) / 100
                    val place = wanted > 0 && progress.get(found.hash) == null
                    if (wanted > 0 && !place) kept++
                    if (place || book.highlights.isNotEmpty()) try {
                        val texts = textOf(found.uri)
                        if (place && place(book, found.hash, wanted, texts.map { it.length })) placed++
                        val lost = mark(book, found.hash, texts)
                        if (lost > 0) missed += book.name.substringBeforeLast('.') to lost
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // its history is still kept
                        Log.w("MoonImport", "Could not read ${book.name}", e)
                        if (book.highlights.isNotEmpty()) {
                            missed += book.name.substringBeforeLast('.') to book.highlights.size
                        }
                    }
                }
                withContext(Dispatchers.Main) { done(at + 1) }
            }
            MoonResult(placed, kept, missed)
        }

    private suspend fun textOf(uri: String): List<String> {
        val session = parser.openSession(uri)
        return try {
            session.book.spine.map { file ->
                session.read(file.href)?.decodeToString()?.let(::chapterText).orEmpty()
            }
        } finally {
            session.close()
        }
    }

    // the backup says only how far through, so the chapter is found by the lengths of the text
    private suspend fun place(
        book: MoonBook, hash: String, fraction: Double, lengths: List<Int>,
    ): Boolean {
        val total = lengths.sum()
        if (total == 0) return false
        var left = fraction.coerceAtMost(1.0) * total
        var chapter = 0
        while (chapter < lengths.lastIndex && left > lengths[chapter]) left -= lengths[chapter++]
        val within = if (lengths[chapter] == 0) 0.0 else (left / lengths[chapter]).coerceIn(0.0, 1.0)
        progress.upsert(
            ReadingProgress(
                hash, chapter, within,
                book.days.maxOfOrNull { noonOf(it.day) } ?: 0,
                if (fraction >= 1) 1.0 else fraction.coerceAtMost(0.9999),
            )
        )
        return true
    }

    private suspend fun mark(book: MoonBook, hash: String, texts: List<String>): Int {
        if (book.highlights.isEmpty()) return 0
        val there = highlights.observeAll().first().filter { it.bookHash == hash }
            .map { Triple(it.chapterIndex, it.start, it.end) }.toMutableSet()
        var missed = 0
        for (one in book.highlights) {
            val at = findPassage(texts, one.text, one.chapter, one.position)
            if (at == null) {
                missed++
                continue
            }
            val (chapter, range) = at
            if (!there.add(Triple(chapter, range.first, range.last + 1))) continue
            highlights.insert(
                Highlight(
                    bookHash = hash, chapterIndex = chapter,
                    start = range.first, end = range.last + 1,
                    text = texts[chapter].substring(range),
                    color = colorSlot(one.color), note = one.note.ifBlank { null },
                    createdAt = one.time,
                )
            )
        }
        return missed
    }
}

/**
 * Where [passage] stands in [texts], a book's chapters: in [chapter] if it is there, else in the
 * nearest that has it, and where it comes more than once, the time closest to [position].
 */
fun findPassage(
    texts: List<String>, passage: String, chapter: Int, position: Int,
): Pair<Int, IntRange>? {
    val wanted = normalizeForSearch(passage).trim()
    if (wanted.isEmpty()) return null
    for (at in texts.indices.sortedBy { kotlin.math.abs(it - chapter) }) {
        val starts = generateSequence(texts[at].indexOf(wanted)) {
            texts[at].indexOf(wanted, it + 1)
        }.takeWhile { it >= 0 }
        val start = starts.minByOrNull { kotlin.math.abs(it - position) } ?: continue
        return at to (start until start + wanted.length)
    }
    // the two may not break words and lines alike, so once more with the spaces left out
    val bare = wanted.filterNot { it.isWhitespace() }
    for (at in texts.indices.sortedBy { kotlin.math.abs(it - chapter) }) {
        val places = texts[at].indices.filterNot { texts[at][it].isWhitespace() }
        val packed = String(CharArray(places.size) { texts[at][places[it]] })
        val found = packed.indexOf(bare)
        if (found >= 0) return at to (places[found] until places[found + bare.length - 1] + 1)
    }
    return null
}
