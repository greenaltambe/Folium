package com.greenaltambe.folium.data.download

import java.net.URLEncoder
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

/** How a catalogue is searched: an address to fill in, or a [description] that says it. */
data class SearchLink(val url: String, val description: Boolean)

data class Feed(
    val entries: List<Entry>,
    val next: String?,
    val title: String = "",
    val search: SearchLink? = null,
)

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
private val TAGS = Regex("<[^>]*>")

// Gutenberg puts a book's record in paragraphs, one of them its summary
private fun summaryOf(entry: Element, book: Boolean): String {
    val content = entry.children("summary").firstOrNull()
        ?: entry.children("content").firstOrNull()
            // on a line of a list, plain words are the author
            ?.takeIf { book || it.getAttribute("type") != "text" }
        ?: return ""
    val paragraphs = content.getElementsByTagName("*").let { all ->
        (0 until all.length).map { all.item(it) as Element }
    }.filter { (it.localName ?: it.tagName) == "p" }
        .map { it.textContent.replace(SPACES, " ").trim() }
    val named = paragraphs.firstOrNull { it.startsWith("Summary:") }
    val whole = content.textContent.let {
        if (content.getAttribute("type") == "html") it.replace(TAGS, " ") else it
    }
    return (named?.removePrefix("Summary:") ?: whole.replace(SPACES, " ")).trim()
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
            summary = summaryOf(element, book = downloads.isNotEmpty()),
            cover = picture(PICTURE) ?: picture("$PICTURE/thumbnail"),
            more = links.firstOrNull {
                "atom+xml" in it.getAttribute("type") &&
                        it.getAttribute("rel") !in listOf("related", "self")
            }?.let { whole(it.getAttribute("href")) },
            downloads = downloads,
            language = element.text("language"),
        )
    }

    val links = root.children("link")
    val searches = links.filter { it.getAttribute("rel") == "search" }
    // an address that can be filled in straight away before one that has to be asked about
    val search = searches.firstOrNull { "{searchTerms}" in it.getAttribute("href") }
        ?: searches.firstOrNull { "opensearchdescription" in it.getAttribute("type") }
    return Feed(
        entries = root.children("entry").map(::entry),
        next = links.firstOrNull { it.getAttribute("rel") == "next" }
            ?.let { whole(it.getAttribute("href")) },
        title = root.text("title").replace(SPACES, " "),
        search = search?.let {
            val href = it.getAttribute("href")
            val filled = "{searchTerms}" in href
            // braces are not allowed in an address while it is being made whole
            val url = whole(href.replace("{", "%7B").replace("}", "%7D"))
                ?.replace("%7B", "{")?.replace("%7D", "}")
            url?.let { made -> SearchLink(made, description = !filled) }
        },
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

/** The address an OpenSearch description gives for searching, made whole against [base]. */
fun parseSearchTemplate(stream: InputStream, base: String): String? {
    val factory = DocumentBuilderFactory.newInstance()
    factory.isNamespaceAware = true
    val root = factory.newDocumentBuilder().parse(stream).documentElement
    val urls = root.children("Url")
    val template = (urls.firstOrNull { "atom" in it.getAttribute("type") } ?: return null)
        .getAttribute("template")
    if ("{searchTerms}" !in template) return null
    return runCatching {
        URI(base).resolve(template.replace("{", "%7B").replace("}", "%7D")).toString()
            .replace("%7B", "{").replace("%7D", "}")
    }.getOrNull()
}

private val OPTIONAL = Regex("""\{[^}]*\?\}""")

/** [template] asking for [words]; what else it could be told is left out. */
fun searchAddress(template: String, words: String): String =
    template.replace("{searchTerms}", URLEncoder.encode(words, "UTF-8")).replace(OPTIONAL, "")

/**
 * A catalogue's address as typed, made whole. Null if it is not one that can be asked: only
 * encrypted addresses are.
 */
fun catalogueAddress(typed: String): String? {
    val text = typed.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return null
    val whole = if ("://" in text) text else "https://$text"
    return whole.takeIf { it.startsWith("https://", ignoreCase = true) && '.' in it }
}

/** Whether what a website hands over is a book that can be kept: an EPUB, by its kind or name. */
fun isEpub(name: String, type: String?): Boolean =
    name.endsWith(".epub", ignoreCase = true) || type.orEmpty().startsWith("application/epub")
