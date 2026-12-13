package com.greenaltambe.folium.data.parser

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.zip.ZipFile
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream


/**
 * This is the book metadata parser for epub files.
 * @param contentResolver The content resolver to use for querying the file system.
 */
class EpubMetadataParser(private val contentResolver: ContentResolver, private val coverPath: File) : BookMetadataParser {
    override fun supports(mimeType: String?, fileName: String): Boolean {
        return mimeType.equals(
            "application/epub+zip", ignoreCase = true
        ) || fileName.endsWith(".epub", ignoreCase = true)
    }

    override suspend fun parse(uri: String): BookMetadataParserResult = withContext(Dispatchers.IO) {
        withEpubZip(uri) { zipFile ->
            // with epub zip open obtain the container.xml as entry
            val containerEntry = zipFile.findEntry("META-INF/container.xml") ?: throw IOException("Could not find container.xml")

            // opf path is a normal file path with respect to the file path of container.xml
            val opfPath = zipFile.getInputStream(containerEntry).use(::parseContainer) ?: throw IOException("Could not find container.xml")

            // with epub zip open, obtain the opf file as entry
            val opfEntry = zipFile.findEntry(opfPath) ?: throw IOException("Could not find $opfPath")

            // with the opf entry, get the opf info
            val opfInfo = zipFile.getInputStream(opfEntry).use(::parseOpf)

            // obtain the directory, it is the directory where opf path is present
            val baseDir = opfPath.substringBeforeLast('/', "")

            // we need to format the cover path in terms of the base directory and the path of cover
            val coverEntryPath = opfInfo.cover?.let { href ->
                resolveEntryPath(baseDir, href)
            }

            val fileMeta = queryFileMeta(uri)

            val cover = extractAndSaveCover(zipFile, coverEntryPath ?: "", uri)

            BookMetadataParserResult(
                uri = uri,
                title = opfInfo.title ?: "Untitled",
                authors = opfInfo.authors,
                cover = cover,
                lastModified = fileMeta.lastModified,
                sizeBytes = fileMeta.sizeBytes,
                details = opfInfo.details,
            )
        } ?: throw IOException("Could not open zip file")
    }

    /** Only what the library is arranged by, for books scanned before it was read. */
    override suspend fun parseDetails(uri: String): FileDetails = withContext(Dispatchers.IO) {
        withEpubZip(uri) { zipFile ->
            val container = zipFile.findEntry("META-INF/container.xml") ?: return@withEpubZip null
            val opfPath = zipFile.getInputStream(container).use(::parseContainer)
                ?: return@withEpubZip null
            val opf = zipFile.findEntry(opfPath) ?: return@withEpubZip null
            zipFile.getInputStream(opf).use(::parseOpf).details
        } ?: FileDetails()
    }

    override suspend fun coverBytes(uri: String): ByteArray? = withContext(Dispatchers.IO) {
        withEpubZip(uri) { zipFile ->
            val container = zipFile.findEntry("META-INF/container.xml") ?: return@withEpubZip null
            val opfPath = zipFile.getInputStream(container).use(::parseContainer)
                ?: return@withEpubZip null
            val opf = zipFile.findEntry(opfPath) ?: return@withEpubZip null
            val href = zipFile.getInputStream(opf).use(::parseOpf).cover
                ?: return@withEpubZip null
            val entry = zipFile.findEntry(resolveEntryPath(opfPath.substringBeforeLast('/', ""), href))
                ?: return@withEpubZip null
            zipFile.getInputStream(entry).use { it.readBytes() }
        }
    }

    // This function will extract the cover from the zip file and save it to the coverPath (in the directory accessible to app)
    private fun extractAndSaveCover(zipFile: ZipFile, entryPath: String, bookUri: String, targetWidthPx: Int = 400) : String? {
        val entry = zipFile.findEntry(entryPath) ?: return null
        val bytes = zipFile.getInputStream(entry).use { it.readBytes() }

        // the bitmap size can be ~50MB
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true } // in just decode bounds ensures that the full bitmap is not loaded in memory
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) // this will decode the image but return null, only out bounds are obtained
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null // we ensure that image is not empty

        // find the optimal sample size
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= targetWidthPx) {
            sampleSize *= 2
        }

        // decode the bitmap with the sample size
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        coverPath.mkdirs()
        val fileName = "cover_${bookUri.hashCode()}.jpg"
        val outFile = File(coverPath, fileName)

        return try {
            outFile.outputStream().buffered().use { outputStream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)) return null
            }
            outFile.toUri().toString()
        } finally {
            bitmap.recycle()
        }
    }

    data class FileMeta(
        val lastModified: Long,
        val sizeBytes: Long
    )

    private fun queryFileMeta(uri: String) : FileMeta {
        // projection is an array of columns to be returned
        val projection = arrayOf(
            OpenableColumns.SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        // query the file metadata, cursor points to the column values, column are the fields that give us meta of file
        contentResolver.query(uri.toUri(), projection, null, null, null)?.use {
            cursor ->
            cursor.moveToFirst()
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE) // get the index where required field is present
            val lastModifiedIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
            val lastModified = if (lastModifiedIdx >= 0 && !cursor.isNull(lastModifiedIdx)) cursor.getLong(lastModifiedIdx) else 0L

            return FileMeta(lastModified, size)
        }
        return FileMeta(0L, 0L)
    }

    private fun resolveEntryPath(baseDir: String, href: String) : String {
        val decoded = Uri.decode(href.substringBefore('#').substringBefore('?'))
        if (decoded.startsWith("/")) return decoded.removePrefix("/")
        val cleanBaseDir = baseDir.trim('/')
        return if (cleanBaseDir.isEmpty()) decoded else "/$cleanBaseDir/$decoded"
    }

    // this is the function that will open any epub zip
    // the block will be a lambda passed into it
    // last argument that is func can be passed as lambda {}
    // this function hands over the zip file it created
    private fun <T> withEpubZip(uri: String, block: (ZipFile) -> T) : T? {
        val pfd = contentResolver.openFileDescriptor(uri.toUri(), "r") ?: return null

        return pfd.use { fileDescriptor ->
            FileInputStream(fileDescriptor.fileDescriptor).use {
                fileInputStream ->
                ZipFile.builder().setSeekableByteChannel(fileInputStream.channel).get().use(block)
            }
        }
    }

    // this function will parse the container.xml file to attempt to get the path of
    // .opf file
    private fun parseContainer(inputStream: InputStream) : String? {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(inputStream, null)
        }

        var event = parser.eventType // type of the current event is returned by this
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "rootfile") { // parser.name => tag name
                val rootFile = parser.getAttributeValue(null, "full-path") // full-path = property
                return rootFile
            }
            event = parser.next()
        }

        return null
    }

    private data class OpfInfo(
        val title: String?,
        val authors: List<String>,
        val cover: String?,
        val details: FileDetails,
    )

    private fun parseOpf(inputStream: InputStream): OpfInfo {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(inputStream, null)
        }

        var event = parser.eventType
        var title: String? = null
        val creators = mutableListOf<Pair<Creator, String?>>() // with its id
        var coverIdEpub2: String? = null
        var coverHrefEpub3: String? = null
        val manifest = mutableMapOf<String, String>() // id -> href
        val metas = mutableListOf<OpfMeta>()
        val genres = mutableListOf<String>()
        var language: String? = null
        var publisher: String? = null
        var year: Int? = null
        var description: String? = null

        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "title" -> if (title == null) {
                        title = parser.nextText().trim().ifEmpty { null }
                    }
                    "creator" -> {
                        // EPUB 2 gives the part here, EPUB 3 in a meta that points back
                        var id: String? = null
                        var role: String? = null
                        for (at in 0 until parser.attributeCount) {
                            when (parser.getAttributeName(at)) {
                                "id" -> id = parser.getAttributeValue(at)
                                "role" -> role = parser.getAttributeValue(at)
                            }
                        }
                        val name = parser.nextText().trim()
                        if (name.isNotEmpty()) creators.add(Creator(name, role) to id)
                    }
                    "subject" -> parser.nextText().trim()
                        .takeIf { it.isNotEmpty() }?.let { genres.add(it) }
                    "language" -> if (language == null) {
                        language = parser.nextText().trim().ifEmpty { null }
                    }
                    "publisher" -> if (publisher == null) {
                        publisher = parser.nextText().trim().ifEmpty { null }
                    }
                    "description" -> if (description == null) {
                        description = runCatching { parser.nextText().trim() }.getOrNull()
                    }
                    // EPUB 2 may date several things, and marks which is the publication
                    "date" -> {
                        val event = (0 until parser.attributeCount)
                            .find { parser.getAttributeName(it) == "event" }
                            ?.let { parser.getAttributeValue(it) }
                        val read = yearFrom(parser.nextText())
                        if (read != null && (event == "publication" || year == null &&
                                    event != "modification")) year = read
                    }
                    "meta" -> {
                        fun attribute(name: String) = parser.getAttributeValue(null, name)
                        var meta = OpfMeta(
                            name = attribute("name"),
                            content = attribute("content"),
                            property = attribute("property"),
                            id = attribute("id"),
                            refines = attribute("refines"),
                        )
                        // only the EPUB 3 kind has words inside it
                        if (meta.property != null) meta = meta.copy(text = parser.nextText().trim())
                        if (meta.name == "cover") coverIdEpub2 = meta.content
                        metas.add(meta)
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        if (id != null && href != null) {
                            manifest[id] = href
                            // check for epub3, properties = "cover-image" of item is indicator of cover item
                            val props = parser.getAttributeValue(null, "properties").orEmpty() // if it is not present then it is epub2
                            if ("cover-image" in props.split(Regex("\\s+"))) {
                                coverHrefEpub3 = href
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }

        // Prefer EPUB 3 cover, fall back to looking up the EPUB 2 ID in the manifest
        val coverHref = coverHrefEpub3 ?: coverIdEpub2?.let { manifest[it] }
        val authors = authorsFrom(
            creators.map { (creator, id) ->
                val said = metas.find {
                    id != null && it.refines == "#$id" && it.property == "role"
                }?.text
                creator.copy(role = said ?: creator.role)
            }
        )
        return OpfInfo(
            title, authors, coverHref,
            FileDetails(seriesFrom(metas), genres, language, publisher, year, authors, description),
        )
    }
}
