package com.greenaltambe.folium.data.dictionary

import java.io.DataInputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.Inflater

/**
 * Reads pieces of a "dictzip" file: a gzip file compressed in separate chunks, with a table of
 * their sizes in its header, so any part can be read without unpacking the rest.
 */
internal class DictZip private constructor(
    private val file: File,
    private val chunkLength: Int, // unpacked
    private val starts: LongArray, // where each packed chunk begins; one more for the end
) {
    fun read(offset: Long, into: ByteArray) {
        RandomAccessFile(file, "r").use { raw ->
            var done = 0
            while (done < into.size) {
                val at = offset + done
                val chunk = (at / chunkLength).toInt()
                check(chunk < starts.size - 1) { "past the end" }
                val packed = ByteArray((starts[chunk + 1] - starts[chunk]).toInt())
                raw.seek(starts[chunk])
                raw.readFully(packed)

                val unpacked = ByteArray(chunkLength)
                val inflater = Inflater(true)
                var length = 0
                try {
                    inflater.setInput(packed)
                    while (length < chunkLength) {
                        val read = inflater.inflate(unpacked, length, chunkLength - length)
                        if (read == 0) break
                        length += read
                    }
                } finally {
                    inflater.end()
                }
                val from = (at % chunkLength).toInt()
                val count = minOf(length - from, into.size - done)
                check(count > 0) { "past the end" }
                unpacked.copyInto(into, done, from, from + count)
                done += count
            }
        }
    }

    companion object {
        /** Null if [file] is not a dictzip file, such as one packed with plain gzip. */
        fun open(file: File): DictZip? = runCatching {
            DataInputStream(file.inputStream().buffered()).use { input ->
                // gzip stores numbers lowest byte first
                fun short() = input.readUnsignedByte() or (input.readUnsignedByte() shl 8)
                fun skipText() {
                    while (input.readUnsignedByte() != 0) Unit
                }
                if (input.readUnsignedByte() != 0x1F || input.readUnsignedByte() != 0x8B) return null
                input.readUnsignedByte() // the compression method
                val flags = input.readUnsignedByte()
                if (flags and 4 == 0) return null // no extra field, so no table
                repeat(6) { input.readUnsignedByte() }
                var position = 10L

                val extra = short()
                position += 2 + extra
                var left = extra
                var chunkLength = 0
                var sizes: IntArray? = null
                while (left >= 4) {
                    val first = input.readUnsignedByte()
                    val second = input.readUnsignedByte()
                    val size = short()
                    left -= 4 + size
                    if (first == 'R'.code && second == 'A'.code) {
                        short() // version
                        chunkLength = short()
                        sizes = IntArray(short()) { short() }
                    } else {
                        repeat(size) { input.readUnsignedByte() }
                    }
                }
                repeat(left.coerceAtLeast(0)) { input.readUnsignedByte() }
                // the name and the comment, if there, each end with a zero
                for (flag in listOf(8, 16)) {
                    if (flags and flag != 0) {
                        do {
                            position++
                        } while (input.readUnsignedByte() != 0)
                    }
                }
                if (flags and 2 != 0) position += 2

                val table = sizes ?: return null
                if (chunkLength <= 0) return null
                val starts = LongArray(table.size + 1)
                starts[0] = position
                table.forEachIndexed { index, size -> starts[index + 1] = starts[index] + size }
                DictZip(file, chunkLength, starts)
            }
        }.getOrNull()
    }
}
