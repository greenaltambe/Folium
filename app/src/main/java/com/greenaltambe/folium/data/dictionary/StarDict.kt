package com.greenaltambe.folium.data.dictionary

import java.io.File
import java.io.RandomAccessFile

private const val MOST_MATCHES = 5

/**
 * Reads one StarDict dictionary: words.idx lists the words in order with where each meaning lies
 * in words.dict; words.syn, if there, lists other spellings.
 */
internal class StarDict(private val folder: File) {
    private val info = readInfo(File(folder, "info.ifo"))
    val name: String = info["bookname"] ?: folder.name
    private val types = info["sametypesequence"].orEmpty()
    private val offsetBytes = if (info["idxoffsetbits"] == "64") 8 else 4

    // the lists are read on the first look up and kept
    private val index by lazy { WordList(File(folder, "words.idx").readBytes(), offsetBytes + 4) }
    private val zipped by lazy {
        File(folder, "words.dict.dz").takeIf { it.exists() }?.let(DictZip::open)
    }
    private val synonyms by lazy {
        File(folder, "words.syn").takeIf { it.exists() }?.let { WordList(it.readBytes(), 4) }
    }

    /** The meanings of [word], as html; empty if it is not in this dictionary. */
    fun lookup(word: String): List<Pair<String, String>> {
        val wanted = word.toByteArray()
        val found = LinkedHashSet<Int>()
        index.find(wanted).forEach(found::add)
        synonyms?.let { list ->
            list.find(wanted).forEach { found.add(list.number(it, 0, 4).toInt()) }
        }
        if (found.isEmpty()) return emptyList()
        val ordinaryFirst = word.firstOrNull()?.isLowerCase() == true
        val entries = found.filter { it in 0 until index.size }
            .sortedBy { ordinaryFirst && index.word(it).firstOrNull()?.isUpperCase() == true }
        return entries.take(MOST_MATCHES).map { entry ->
            val offset = index.number(entry, 0, offsetBytes)
            val length = index.number(entry, offsetBytes, 4).toInt()
            index.word(entry) to html(read(offset, length.coerceIn(0, 1 shl 20)))
        }
    }

    // from the packed file when it is one that allows it, otherwise from the unpacked one
    private fun read(offset: Long, length: Int): ByteArray {
        val data = ByteArray(length)
        zipped?.let {
            it.read(offset, data)
            return data
        }
        RandomAccessFile(File(folder, "words.dict"), "r").use { dict ->
            dict.seek(offset)
            dict.readFully(data)
        }
        return data
    }

    // an entry is one or more fields, each of a type given by a letter
    private fun html(data: ByteArray): String {
        val out = StringBuilder()
        var at = 0
        var field = 0
        while (at < data.size) {
            val type: Char
            val last: Boolean
            if (types.isEmpty()) {
                type = data[at++].toInt().toChar()
                last = false
            } else {
                if (field >= types.length) break
                type = types[field]
                last = field == types.length - 1
                field++
            }
            if (type.isUpperCase()) {
                // a picture or sound, with its size first: skipped
                if (last || at + 4 > data.size) break
                var size = 0
                repeat(4) { size = (size shl 8) or (data[at++].toInt() and 0xFF) }
                at += size.coerceAtLeast(0)
                continue
            }
            var end = at
            while (end < data.size && data[end] != 0.toByte()) end++
            val text = String(data, at, end - at)
            at = end + 1
            if (out.isNotEmpty()) out.append("<br>")
            out.append(
                when (type) {
                    'h', 'g' -> text
                    'x' -> fromXdxf(text)
                    else -> text.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>")
                }
            )
        }
        return out.toString()
    }

    private fun fromXdxf(text: String) = text.trim()
        .replace("<k>", "<b>").replace("</k>", "</b>")
        .replace("<ex>", "<i>").replace("</ex>", "</i>")
        .replace("\n", "<br>")

    companion object {
        fun readInfo(file: File): Map<String, String> = file.readLines()
            .mapNotNull { line ->
                line.split('=', limit = 2).takeIf { it.size == 2 }
                    ?.let { it[0].trim() to it[1].trim() }
            }.toMap()
    }
}

// Entries of "word, zero byte, [tail] bytes", sorted the StarDict way: ignoring ASCII case
private class WordList(private val bytes: ByteArray, tail: Int) {
    private val starts: IntArray
    val size: Int

    init {
        var starts = IntArray(1024)
        var count = 0
        var at = 0
        while (at < bytes.size) {
            var end = at
            while (end < bytes.size && bytes[end] != 0.toByte()) end++
            if (end + 1 + tail > bytes.size) break
            if (count == starts.size) starts = starts.copyOf(count * 2)
            starts[count++] = at
            at = end + 1 + tail
        }
        this.starts = starts
        size = count
    }

    private fun end(entry: Int): Int {
        var end = starts[entry]
        while (bytes[end] != 0.toByte()) end++
        return end
    }

    fun word(entry: Int) = String(bytes, starts[entry], end(entry) - starts[entry])

    fun number(entry: Int, from: Int, length: Int): Long {
        var at = end(entry) + 1 + from
        var value = 0L
        repeat(length) { value = (value shl 8) or (bytes[at++].toLong() and 0xFF) }
        return value
    }

    private fun lower(byte: Byte): Int {
        val value = byte.toInt() and 0xFF
        return if (value in 'A'.code..'Z'.code) value + 32 else value
    }

    private fun compare(entry: Int, word: ByteArray): Int {
        var at = starts[entry]
        var i = 0
        while (bytes[at] != 0.toByte() && i < word.size) {
            val difference = lower(bytes[at]) - lower(word[i])
            if (difference != 0) return difference
            at++
            i++
        }
        return if (bytes[at] != 0.toByte()) 1 else if (i < word.size) -1 else 0
    }

    /** The entries that spell [word], in any case. */
    fun find(word: ByteArray): List<Int> {
        var low = 0
        var high = size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (compare(middle, word) < 0) low = middle + 1 else high = middle
        }
        val found = mutableListOf<Int>()
        while (low < size && found.size < MOST_MATCHES && compare(low, word) == 0) found += low++
        return found
    }
}
