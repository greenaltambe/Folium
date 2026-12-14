package com.greenaltambe.folium.data.moon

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
    suspend fun read(backup: Uri): MoonPlan = withContext(Dispatchers.IO) {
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

    /**
     * Keeps what [plan] found. A place already kept here is left alone, and doing it twice adds
     * nothing. [done] is told how many books have been gone through. Gives back how many
     * highlights could not be found in their book.
     */
    suspend fun keep(plan: MoonPlan, done: (Int) -> Unit): Int = withContext(Dispatchers.IO) {
        var missed = 0
        plan.books.forEachIndexed { at, (book, found) ->
            val named = MOON + book.name.substringBeforeLast('.')
            val hash = found?.hash ?: named
            // one brought over before the book was added here is now the book's own
            if (found != null) sessions.delete(named)
            book.days.filter { it.millis >= SHORTEST }.forEach {
                sessions.add(
                    ReadingSession(
                        hash, noonOf(it.day), it.millis,
                        toFraction = it.percent?.let { percent -> percent / 100 },
                    )
                )
            }
            if (found != null) missed += intoText(book, found)
            withContext(Dispatchers.Main) { done(at + 1) }
        }
        missed
    }

    // the place and the highlights both need the book's text; gives the highlights not found
    private suspend fun intoText(book: MoonBook, found: MoonPlan.Found): Int {
        val wanted = (book.percent ?: 0.0) / 100
        val place = wanted > 0 && progress.get(found.hash) == null
        if (!place && book.highlights.isEmpty()) return 0
        try {
            val session = parser.openSession(found.uri)
            val texts = try {
                session.book.spine.map { file ->
                    session.read(file.href)?.decodeToString()?.let(::chapterText).orEmpty()
                }
            } finally {
                session.close()
            }
            if (place) place(book, found.hash, wanted, texts.map { it.length })
            return mark(book, found.hash, texts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MoonImport", "Could not read ${book.name}", e) // its history is still kept
            return book.highlights.size
        }
    }

    // the backup says only how far through, so the chapter is found by the lengths of the text
    private suspend fun place(book: MoonBook, hash: String, fraction: Double, lengths: List<Int>) {
        val total = lengths.sum()
        if (total == 0) return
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
    return null
}
