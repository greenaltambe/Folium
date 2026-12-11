package com.greenaltambe.folium.data.parser

import android.content.ContentResolver
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.zip.ZipFile
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import com.greenaltambe.folium.data.util.sha256
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URLDecoder

class EpubParser(private val contentResolver: ContentResolver) {
    data class ParsedEpub(
        val book: EpubBook,
        val mimeByEntry: Map<String, String>,
        val languageTag: String?,
    )

    fun parseZip(zipFile: ZipFile) : ParsedEpub {
        val containerEntry = zipFile.findEntry("META-INF/container.xml")
            ?: throw IOException("Could not find container.xml")
        val opfPath = zipFile.getInputStream(containerEntry).use(::parseContainer)
            ?: throw IOException("Could not parse container.xml")

        // from the opf path, obtain the opf data having manifest, spine
        val opfEntry =
            zipFile.findEntry(opfPath) ?: throw IOException("Could not find $opfPath")
        val opfData = zipFile.getInputStream(opfEntry).use(::parseOpf)
            ?: throw IOException("Could not parse $opfPath")

        // from the opfPath and opf data obtain table of content
        val toc = parseTOC(zipFile, opfPath, opfData)

        // and from the opf data we already have spine order, now we need to construct
        // epub book object, having table of content and spine file (having which order to display everything)
        val spine = opfData.spine.mapNotNull { spineItem ->
            val manifestItem = opfData.manifest[spineItem.idref] ?: return@mapNotNull null
            SpineFile(
                id = spineItem.idref,
                href = resolvePath(opfPath, manifestItem.href),
                linear = spineItem.linear
            )
        }

        val book = EpubBook(spine, toc)

        val mimeBook = opfData.manifest.values.associate { item ->
            resolvePath(opfPath, item.href).removePrefix("/").lowercase() to item.mediaType
        }

        return ParsedEpub(book, mimeBook, opfData.languageTag)
    }

    /**
     * Parses an epub file and returns its contents.
     */
    suspend fun parse(uri: String): EpubBook = withContext(Dispatchers.IO) {
        withEpubZip(uri) { zipFile ->
            val epubBook = parseZip(zipFile)
            return@withEpubZip epubBook.book
        } ?: throw IOException("Could not parse $uri")
    }

    // this function will open a ebook session
    suspend fun openSession(uri: String): BookSession = withContext(Dispatchers.IO) {
        val pfd = contentResolver.openFileDescriptor(uri.toUri(), "r")
            ?: throw IOException("Could not open file: $uri")
        var stream: FileInputStream? = null
        var zipFile: ZipFile? = null

        try {
            // hash through a separate stream so the zip stream's position is untouched
            val contentHash = contentResolver.openInputStream(uri.toUri())?.use { sha256(it) }
                ?: throw IOException("Could not read file for hashing: $uri")

            stream = FileInputStream(pfd.fileDescriptor)
            zipFile = ZipFile.builder().setSeekableByteChannel(stream.channel).get()
            val parsed = parseZip(zipFile)

            BookSession(
                pfd = pfd,
                stream = stream,
                zipFile = zipFile,
                book = parsed.book,
                mimeByEntry = parsed.mimeByEntry,
                languageTag = parsed.languageTag,
                contentHash = contentHash,
            )
        } catch (e: Throwable) {
            runCatching { zipFile?.close() }
            runCatching { stream?.close() }
            runCatching { pfd.close() }
            throw e
        }
    }

    // next, function to actually read chapters
    // this function will actually read the text content
    suspend fun readChapterXHtml(uri: String, href: String): String? = withContext(Dispatchers.IO) {
        withEpubZip(uri) { zipFile ->
            val entry = zipFile.findEntry(href) ?: return@withEpubZip null
            // buffered reader is used here to read the xhtml file and return it as a string
            zipFile.getInputStream(entry).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
        }
    }

    suspend fun readResourceBytes(
        uri: String, chapterHref: String, relativeSrc: String
    ): ByteArray? = withContext(Dispatchers.IO) {
        withEpubZip(uri) { zipFile ->
            val assetPath = resolvePath(chapterHref, relativeSrc.substringBefore("#"))
            val entry = zipFile.findEntry(assetPath) ?: return@withEpubZip null
            zipFile.getInputStream(entry).use { it.readBytes() }
        }
    }

    // A generic function what allows to easily apply actions on epub zip file
    private fun <T> withEpubZip(uri: String, block: (ZipFile) -> T): T? {
        val pfd = contentResolver.openFileDescriptor(uri.toUri(), "r") ?: return null

        return pfd.use { fileDescriptor ->
            FileInputStream(fileDescriptor.fileDescriptor).use { fileInputStream ->
                ZipFile.builder().setSeekableByteChannel(fileInputStream.channel).get()
                    .use(block) // the block is whatever lambda action we want to pass
            }
        }
    }

    // this gives the url of .opf file
    private fun parseContainer(inputStream: InputStream): String? {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(inputStream, null)
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                val rootFile = parser.getAttributeValue(null, "full-path")
                return rootFile
            }
            event = parser.next()
        }

        return null
    }

    private data class OpfData(
        val manifest: Map<String, ManifestItem>, // mainfest item id, manifestitem
        val spine: List<SpineItem>, // spine item id, spine item
        val tocId: String?, // in epub 2, the table of content is in a separate file, toc.ncx pointed by this id
        val languageTag: String?,
    )

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String // in EPUB 3, for nav or cover image this is used
    )

    private data class SpineItem(
        val idref: String,
        val linear: Boolean = true, // for footnotes this is false
    )

    // Parse the opf file to obtain opf data
    private fun parseOpf(inputStream: InputStream): OpfData {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(inputStream, null)
        }

        var event = parser.eventType
        val manifest = mutableMapOf<String, ManifestItem>()
        val spine = mutableListOf<SpineItem>()
        var tocId: String? =
            null // in epub 2, the table of content is in a separate file, toc.ncx pointed by this id
        var language : String? = null

        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        val mediaType = parser.getAttributeValue(null, "media-type")

                        if (id != null && href != null && mediaType != null) {
                            manifest[id] = ManifestItem(id, href, mediaType, "")
                            val properties = parser.getAttributeValue(null, "properties").orEmpty()
                            manifest[id] = ManifestItem(id, href, mediaType, properties)
                        }
                    }

                    "itemref" -> {
                        val idref = parser.getAttributeValue(null, "idref")
                        val linear = parser.getAttributeValue(null, "linear")
                        if (idref != null) {
                            spine.add(SpineItem(idref, linear != "no"))
                        }
                    }

                    "spine" -> {
                        val cfa = parser.getAttributeValue(null, "toc")
                        if (cfa != null) {
                            tocId = cfa
                        }
                    }
                    "language" -> {
                        if (language == null) {
                            language = parser.nextText().trim().ifEmpty { null }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return OpfData(manifest, spine, tocId, language)
    }

    data class TocItem(
        val title: String, // title of chapter in toc file
        val href: String, // resolved path without fragment in the file for each chapter
        val fragment: String?, // for when single toc entry has multiple spine items
        val depth: Int = 0 // depth is for tracking subchapters
    )

    // this points to the actual xhtml files in the epub
    data class SpineFile(
        val id: String,
        val href: String, // resolved path
        val linear: Boolean,
    )

    // The book that we will finally obtain
    data class EpubBook(
        val spine: List<SpineFile>,
        val toc: List<TocItem> // navigation menu entries, (can have multiple per file)
    )

    private fun parseTOC(zipFile: ZipFile, opfPath: String, opfData: OpfData): List<TocItem> {
        // EPUB 3
        val navItem = opfData.manifest.values.firstOrNull() {
            it.properties.split(" ").contains("nav")
        }

        if (navItem != null) {
            val navPath = resolvePath(opfPath, navItem.href)
            val entry = zipFile.findEntry(navPath)
            if (entry != null) {
                return zipFile.getInputStream(entry).use {
                    parseNavToc(it, navPath)
                }
            }
        }

        // fallback
        val ncxItem = opfData.tocId?.let {
            opfData.manifest[it]
        }

        if (ncxItem != null) {
            val ncxPath = resolvePath(opfPath, ncxItem.href)
            val entry = zipFile.findEntry(ncxPath)
            if (entry != null) {
                return zipFile.getInputStream(entry).use {
                    parseNcxToc(it, ncxPath)
                }
            }
        }
        return emptyList()
    }

    private fun parseNavToc(inputStream: InputStream, navPath: String): List<TocItem> {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(inputStream, null)
        }

        // parse the nav toc file
        val toc = mutableListOf<TocItem>()
        var event = parser.eventType
        var inTocNav = false
        var depth = -1

        var currentHref: String? = null
        val currentTitle = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                // The start tag is only about <start tag> TEXT <end tag>
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        // in EPUB 3, the nav tag consists the table of content
                        "nav" -> {
                            val epubType =
                                parser.getAttributeValue("http://www.idpf.org/2007/ops", "type")
                            if (epubType?.split(" ")?.contains("toc") == true) {
                                inTocNav = true
                            }
                        }

                        // whenever <ol> is obtained, we are expecting that the inside whatever is present will have extra indentation.
                        "ol" -> {
                            if (inTocNav) {
                                depth++
                            }
                        }

                        "a" -> {
                            if (inTocNav) {
                                currentHref = parser.getAttributeValue(
                                    null, "href"
                                ) // obtain the chapter href
                                currentTitle.clear() // clear the current title (it is string builder)
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inTocNav && currentHref != null) {
                        currentTitle.append(parser.text)
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "a" -> {
                            if (inTocNav && currentHref != null) {
                                val rawHref = currentHref.substringBefore("#")
                                val fragment = currentHref.substringAfter("#", "").ifEmpty { null }
                                val title =
                                    currentTitle.toString().replace(Regex("\\s+"), " ").trim()

                                if (title.isNotEmpty()) {
                                    toc.add(
                                        TocItem(
                                            title = title,
                                            href = resolvePath(navPath, rawHref),
                                            fragment = fragment,
                                            depth = depth.coerceAtLeast(0)
                                        )
                                    )
                                }
                            }
                            currentHref = null
                        }

                        "ol" -> {
                            if (inTocNav) {
                                depth--
                            }
                        }

                        "nav" -> {
                            if (inTocNav) {
                                inTocNav = false
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return toc
    }

    // This function works similarly to parse Nav toc
    private fun parseNcxToc(inputStream: InputStream, ncxPath: String): List<TocItem> {
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setInput(inputStream, null)
        }

        val toc = mutableListOf<TocItem>()
        var event = parser.eventType
        var depth = -1
        var inNavLabel = false
        var currentTitle: String? = null

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "navPoint" -> depth++
                    "navLabel" -> inNavLabel = true
                    "text" -> if (inNavLabel) {
                        currentTitle = parser.nextText().trim()
                    }

                    "content" -> {
                        val src = parser.getAttributeValue(null, "src")
                        if (currentTitle != null && src != null) {
                            val rawHref = src.substringBefore("#")
                            val fragment = src.substringAfter("#", "").ifEmpty { null }

                            toc.add(
                                TocItem(
                                    title = currentTitle,
                                    href = resolvePath(ncxPath, rawHref),
                                    fragment = fragment,
                                    depth = depth.coerceAtLeast(0)
                                )
                            )
                            currentTitle = null
                        }
                    }
                }

                XmlPullParser.END_TAG -> when (parser.name) {
                    "navLabel" -> inNavLabel = false
                    "navPoint" -> depth--
                }
            }
            event = parser.next()
        }
        return toc
    }

    private fun resolvePath(baseFilePath: String, href: String): String {
        val baseDir = baseFilePath.substringBeforeLast("/", "")
        val decodedHref = URLDecoder.decode(href, "UTF-8")
        val combined = if (baseDir.isEmpty()) decodedHref else "$baseDir/$decodedHref"

        val stack = ArrayDeque<String>()
        for (segment in combined.split("/")) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(segment)
            }
        }
        return stack.joinToString("/")
    }
}