package com.greenaltambe.folium.data.download

import org.w3c.dom.Element
import java.io.InputStream
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory

/** One file a catalogue offers of a book. */
data class Download(val url: String, val type: String, val bytes: Long)

/**
 * A line of a catalogue: a book, when it has [downloads], and otherwise a way to another list
 * ([more]), which may turn out to be the page of one book.
 */
data class Entry(
    val title: String,
    val authors: List<String>,
    val detail: String,
    val summary: String,
    val cover: String?,
    val more: String?,
    val downloads: List<Download>,
    val language: String = "",
)

private val GUTENBERG_BOOK = Regex("""^https?://(?:www\.)?gutenberg\.org/ebooks/(\d+)\.opds""")

/** Whether a line of a list is a book, and not a way to authors, subjects and the like. */
fun isBook(entry: Entry): Boolean =
    entry.downloads.isNotEmpty() || entry.more?.let { GUTENBERG_BOOK.containsMatchIn(it) } == true

/** Where a book's picture is. Gutenberg's lists carry none, but it follows from the number. */
fun coverOf(entry: Entry): String? = entry.cover ?: entry.more
    ?.let { GUTENBERG_BOOK.find(it)?.groupValues?.get(1) }
    ?.let { "https://www.gutenberg.org/cache/epub/$it/pg$it.cover.medium.jpg" }

data class Feed(val entries: List<Entry>, val next: String?)

private const val EPUB = "application/epub+zip"
private const val GET = "http://opds-spec.org/acquisition"
private const val PICTURE = "http://opds-spec.org/image"

private fun Element.children(name: String): List<Element> {
    val found = mutableListOf<Element>()
    var node = firstChild
    while (node != null) {
        if (node is Element && (node.localName ?: node.tagName) == name) found += node
        node = node.nextSibling
    }
    return found
}

private fun Element.text(name: String): String =
    children(name).firstOrNull()?.textContent?.trim().orEmpty()

private val SPACES = Regex("\\s+")

// Gutenberg puts a book's record in paragraphs, one of them its summary
private fun summaryOf(entry: Element): String {
    val content = entry.children("summary").firstOrNull()
        ?: entry.children("content").firstOrNull()?.takeIf { it.getAttribute("type") != "text" }
        ?: return ""
    val paragraphs = content.getElementsByTagName("*").let { all ->
        (0 until all.length).map { all.item(it) as Element }
    }.filter { (it.localName ?: it.tagName) == "p" }
        .map { it.textContent.replace(SPACES, " ").trim() }
    val named = paragraphs.firstOrNull { it.startsWith("Summary:") }
    return (named?.removePrefix("Summary:") ?: content.textContent.replace(SPACES, " ")).trim()
        .removeSurrounding("\"").take(2000)
}

/** An OPDS catalogue page read from [stream]; links are made whole against [base]. */
fun parseFeed(stream: InputStream, base: String): Feed {
    val factory = DocumentBuilderFactory.newInstance()
    factory.isNamespaceAware = true
    val root = factory.newDocumentBuilder().parse(stream).documentElement
    fun whole(href: String) = runCatching { URI(base).resolve(href.trim()).toString() }.getOrNull()

    fun entry(element: Element): Entry {
        val links = element.children("link")
        val downloads = links.filter { it.getAttribute("rel").startsWith(GET) }.mapNotNull {
            val url = whole(it.getAttribute("href")) ?: return@mapNotNull null
            Download(url, it.getAttribute("type"), it.getAttribute("length").toLongOrNull() ?: 0)
        }
        // a picture on the web; the little ones written into the page are only icons
        fun picture(rel: String) = links.firstOrNull {
            it.getAttribute("rel") == rel && !it.getAttribute("href").startsWith("data:")
        }?.let { whole(it.getAttribute("href")) }
        val authors = element.children("author").map { it.text("name") }.filter { it.isNotEmpty() }
        return Entry(
            title = element.text("title").replace(SPACES, " "),
            authors = authors,
            detail = element.children("content")
                .firstOrNull { it.getAttribute("type") == "text" }?.textContent?.trim().orEmpty(),
            summary = summaryOf(element),
            cover = picture(PICTURE) ?: picture("$PICTURE/thumbnail"),
            more = links.firstOrNull {
                "opds-catalog" in it.getAttribute("type") && it.getAttribute("rel") != "related"
            }?.let { whole(it.getAttribute("href")) },
            downloads = downloads,
            language = element.text("language"),
        )
    }

    return Feed(
        entries = root.children("entry").map(::entry),
        next = root.children("link").firstOrNull { it.getAttribute("rel") == "next" }
            ?.let { whole(it.getAttribute("href")) },
    )
}

/**
 * The book a page is about, or null if it is a list. A page may give the same book more than
 * once, with and without pictures, so the downloads of all are taken together.
 */
fun bookOf(feed: Feed): Entry? {
    val books = feed.entries.filter { it.downloads.isNotEmpty() }
    val first = books.firstOrNull() ?: return null
    if (books.any { it.title != first.title }) return null
    return first.copy(
        summary = books.map { it.summary }.firstOrNull { it.isNotEmpty() }.orEmpty(),
        cover = books.firstNotNullOfOrNull { it.cover },
        downloads = books.flatMap { it.downloads },
    )
}

/** The EPUB to fetch: an EPUB 3 where one is offered, else the fullest. */
fun epubOf(entry: Entry): Download? {
    val epubs = entry.downloads.filter { it.type.startsWith(EPUB) }
    return epubs.firstOrNull { "epub3" in it.url } ?: epubs.maxByOrNull { it.bytes }
}
