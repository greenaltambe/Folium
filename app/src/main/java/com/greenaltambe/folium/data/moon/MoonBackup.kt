package com.greenaltambe.folium.data.moon

import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.ZipFile

/** A day's reading of one book: [day] counts from 1970, [percent] is how far it had got. */
data class MoonDay(val day: Int, val millis: Long, val percent: Double?)

/** A passage marked: [chapter] and [position] say roughly where, the [text] exactly what. */
data class MoonHighlight(
    val chapter: Int,
    val position: Int,
    val text: String,
    val color: Int, // as ARGB
    val note: String,
    val time: Long,
)

/** What a Moon+ Reader backup knows of one book, under the name of its file. */
data class MoonBook(
    val name: String,
    val days: List<MoonDay>,
    val percent: Double?,
    val highlights: List<MoonHighlight> = emptyList(),
)

private val DAY = Regex("""^(\d+)\|(\d+)@\d+(?:\s*#([\d.]+)%)?""")
private val POSITION = Regex("""<string name="([^"]*)">(?:\d+@\d+#)?\d+:([\d.]+)%</string>""")

fun parseDays(text: String): List<MoonDay> = text.lineSequence().mapNotNull { line ->
    val found = DAY.find(line.trim()) ?: return@mapNotNull null
    val (day, millis, percent) = found.destructured
    MoonDay(day.toInt(), millis.toLong(), percent.toDoubleOrNull())
}.toList()

/**
 * The days of one book from each folder it has been in. A stretch told the same under two of
 * them was carried over with the file, and counts once.
 */
fun mergeDays(told: List<List<MoonDay>>): List<MoonDay> =
    told.flatten().distinctBy { it.day to it.millis }.groupBy { it.day }.map { (day, all) ->
        MoonDay(day, all.sumOf { it.millis }, all.mapNotNull { it.percent }.maxOrNull())
    }

/** How far through each book, by its path as the backup writes it. */
fun parsePositions(xml: String): Map<String, Double> = POSITION.findAll(xml).associate {
    val (path, percent) = it.destructured
    path.replace("&apos;", "'").replace("&quot;", "\"").replace("&amp;", "&") to percent.toDouble()
}

/** The name a file is matched by, whatever folder it is in. */
fun fileKey(path: String): String = path.substringAfterLast('/').lowercase()

/**
 * Which of the highlight colours is nearest [argb]: yellow, green, blue, pink or purple, by hue.
 */
fun colorSlot(argb: Int): Int {
    val red = (argb shr 16 and 0xFF) / 255f
    val green = (argb shr 8 and 0xFF) / 255f
    val blue = (argb and 0xFF) / 255f
    val most = maxOf(red, green, blue)
    val range = most - minOf(red, green, blue)
    if (range < 0.08f) return 0 // grey: the usual one
    val hue = 60 * when (most) {
        red -> ((green - blue) / range + 6) % 6
        green -> (blue - red) / range + 2
        else -> (red - green) / range + 4
    }
    return listOf(45f, 122f, 207f, 340f, 291f).withIndex().minBy { (_, of) ->
        val apart = kotlin.math.abs(hue - of)
        minOf(apart, 360 - apart)
    }.index
}

/** Noon, here, on the day [day]. */
fun noonOf(day: Int): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.timeInMillis = day * 86_400_000L
    return Calendar.getInstance().run {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0)
        timeInMillis
    }
}

/**
 * The books of the backup in [file]. It is a zip whose members are numbered, with a list saying
 * which file each was. [scratch] is where its database is put to be read.
 */
fun readMoonBackup(file: File, scratch: File): List<MoonBook> = ZipFile(file).use { zip ->
    val list = zip.entries().asSequence().firstOrNull { it.name.endsWith("_names.list") }
        ?: error("Not a Moon+ Reader backup")
    val folder = list.name.substringBeforeLast('/', "")
    val names = zip.getInputStream(list).bufferedReader().readLines()
    fun member(wanted: String) = names.indexOfFirst { it.endsWith("/$wanted") }
        .takeIf { it >= 0 }
        ?.let { zip.getEntry((if (folder.isEmpty()) "" else "$folder/") + "${it + 1}.tag") }

    val database = member("mrbooks.db") ?: error("No library in the backup")
    zip.getInputStream(database).use { from -> scratch.outputStream().use(from::copyTo) }
    val percents = member("positions10.xml")
        ?.let { zip.getInputStream(it).bufferedReader().readText() }
        ?.let(::parsePositions).orEmpty()
        .entries.associate { fileKey(it.key) to it.value }

    // one book may be listed under several folders it has been in
    val days = mutableMapOf<String, MutableList<List<MoonDay>>>()
    val shown = mutableMapOf<String, String>()
    val marked = mutableMapOf<String, MutableList<MoonHighlight>>()
    SQLiteDatabase.openDatabase(scratch.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
        db.rawQuery("SELECT filename, dates FROM statistics", null).use { rows ->
            while (rows.moveToNext()) {
                val path = rows.getString(0) ?: continue
                shown[fileKey(path)] = path.substringAfterLast('/')
                days.getOrPut(fileKey(path)) { mutableListOf() }
                    .add(parseDays(rows.getString(1).orEmpty()))
            }
        }
        db.rawQuery(
            "SELECT filename, lastChapter, lastPosition, original, highlightColor, note, time " +
                    "FROM notes WHERE highlightLength > 0 AND original <> ''",
            null,
        ).use { rows ->
            while (rows.moveToNext()) {
                val path = rows.getString(0) ?: continue
                shown.getOrPut(fileKey(path)) { path.substringAfterLast('/') }
                marked.getOrPut(fileKey(path)) { mutableListOf() } += MoonHighlight(
                    rows.getInt(1), rows.getInt(2), rows.getString(3), rows.getInt(4),
                    rows.getString(5).orEmpty(), rows.getLong(6),
                )
            }
        }
    }
    (days.keys + percents.keys + marked.keys).map { key ->
        MoonBook(
            shown[key] ?: key, mergeDays(days[key].orEmpty()), percents[key], marked[key].orEmpty(),
        )
    }
}
