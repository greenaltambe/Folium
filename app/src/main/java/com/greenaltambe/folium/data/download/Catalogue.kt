package com.greenaltambe.folium.data.download

import java.util.concurrent.ConcurrentHashMap
import java.io.FileNotFoundException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

// catalogues ask who is calling, with a way to reach them
private const val AGENT = "Folium/1.0 (+https://github.com/greenaltambe/Folium)"

/** Reads catalogues and fetches what they offer. */
object Catalogue {
    private suspend fun <T> read(
        url: String,
        // asked afresh at each address moved to, so that a site's cookies stay with that site
        headers: (String) -> Map<String, String> = { emptyMap() },
        use: suspend (InputStream, HttpURLConnection) -> T,
    ): T =
        withContext(Dispatchers.IO) {
            var address = URL(url)
            // followed by hand, as a move from http to https is not followed otherwise
            repeat(5) {
                val connection = address.openConnection() as HttpURLConnection
                connection.setRequestProperty("User-Agent", AGENT)
                headers(address.toString()).forEach(connection::setRequestProperty)
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                try {
                    val code = connection.responseCode
                    if (code in 300..399) {
                        address = URL(address, connection.getHeaderField("Location"))
                    } else {
                        if (code == 404) throw FileNotFoundException(address.toString())
                        if (code != 200) throw IOException("Server said $code")
                        return@withContext connection.inputStream.use { use(it, connection) }
                    }
                } finally {
                    connection.disconnect()
                }
            }
            throw IOException("Too many redirects")
        }

    suspend fun feed(url: String): Feed = read(url) { stream, _ -> parseFeed(stream, url) }

    suspend fun searchTemplate(url: String): String? =
        read(url) { stream, _ -> parseSearchTemplate(stream, url) }

    suspend fun bytes(url: String): ByteArray = read(url) { stream, _ -> stream.readBytes() }

    // a few pictures at a time, as a browser would
    private val pictures = Semaphore(3)
    // those the server says it has not got, so as not to ask again each time one scrolls past
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The picture at [url], fetched once and then kept in [folder]. Null if it cannot be had. */
    suspend fun picture(url: String, folder: File): File? {
        val kept = File(folder, url.hashCode().toUInt().toString(16) + ".img")
        if (kept.length() > 0) return kept
        if (url in missing) return null
        return pictures.withPermit {
            try {
                val bytes = bytes(url)
                withContext(Dispatchers.IO) {
                    folder.mkdirs()
                    val part = File.createTempFile("part", null, folder)
                    part.writeBytes(bytes)
                    kept.takeIf { part.renameTo(kept) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: FileNotFoundException) {
                missing += url
                null
            } catch (_: Exception) {
                null // no connection, perhaps: worth asking again
            }
        }
    }

    /** Fetches [url] into [file], reporting how far along it is, 0 to 1, where that is known. */
    suspend fun download(
        url: String,
        file: File,
        headers: (String) -> Map<String, String> = { emptyMap() },
        progress: (Float) -> Unit,
    ) =
        read(url, headers) { stream, connection ->
            val whole = connection.contentLength.toLong()
            var done = 0L
            withContext(Dispatchers.IO) {
                file.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val count = stream.read(buffer)
                        if (count < 0) break
                        out.write(buffer, 0, count)
                        done += count
                        if (whole > 0) progress((done.toFloat() / whole).coerceAtMost(1f))
                    }
                }
            }
        }
}
