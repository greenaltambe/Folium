package com.greenaltambe.folium.data.parser

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.ByteArrayOutputStream

/**
 * The extension function to find a entry inside a zip file with a path (Normal path not uri)
 */
fun ZipFile.findEntry(path: String): ZipArchiveEntry? {
    val cleanPath = path.removePrefix("/")
    return getEntry(cleanPath) ?: entries.asSequence().firstOrNull {
        it.name.equals(cleanPath, ignoreCase = true)
    }
}

// Read a entry inside a zip file, entry is a file inside the zip file
// The file size limit is 20MB by default
fun ZipFile.readCapped(path: String, maxBytes: Int = 20 * 1024 * 1024) : ByteArray? {
    val entry = findEntry(path) ?: return null

    if (entry.size > maxBytes) return null

    val buffer = ByteArray(8 * 1024)
    val output = ByteArrayOutputStream()
    var totalRead = 0

    getInputStream(entry).use { inputStream ->
        while (true) {
            val count = inputStream.read(buffer)
            if (count == -1) break
            totalRead += count
            if (totalRead > maxBytes) return null
            output.write(buffer, 0, count)
        }
    }

    return output.toByteArray()
}
