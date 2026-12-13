package com.greenaltambe.folium.data.parser

import android.util.Xml
import org.xmlpull.v1.XmlPullParser

/** What the book says about itself, beyond its title and author. Anything may be missing. */
data class BookDetails(
    val series: String? = null,
    val publisher: String? = null,
    val published: String? = null,
    val language: String? = null,
    val subjects: List<String> = emptyList(),
    val description: String? = null, // may hold HTML
)

private val packagePath = Regex("full-path\\s*=\\s*[\"']([^\"']+)[\"']")

/** Reads the book's package file. Gives an empty [BookDetails] if it cannot be read. */
fun BookSession.details(): BookDetails = runCatching {
    val container = read("META-INF/container.xml")!!.decodeToString()
    val opf = read(packagePath.find(container)!!.groupValues[1])!!

    var publisher: String? = null
    var published: String? = null
    var language: String? = null
    var description: String? = null
    var series: String? = null // as Calibre writes it
    var number: String? = null
    var collection: String? = null // as EPUB 3 writes it
    var position: String? = null
    val subjects = mutableListOf<String>()

    val parser = Xml.newPullParser()
    parser.setInput(opf.inputStream(), null)
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType != XmlPullParser.START_TAG) continue
        fun text() = parser.nextText().trim().ifEmpty { null }
        when (parser.name.substringAfter(':')) {
            "publisher" -> publisher = publisher ?: text()
            "date" -> published = published ?: text()?.substringBefore('T')
            "language" -> language = language ?: text()
            "description" -> description = description ?: text()
            "subject" -> text()?.let { subjects += it }
            "meta" -> {
                val name = parser.getAttributeValue(null, "name")
                val content = parser.getAttributeValue(null, "content")
                when {
                    name == "calibre:series" -> series = content
                    name == "calibre:series_index" -> number = content?.removeSuffix(".0")
                    else -> when (parser.getAttributeValue(null, "property")) {
                        "belongs-to-collection" -> collection = collection ?: text()
                        "group-position" -> position = position ?: text()
                    }
                }
            }
        }
    }
    val name = series ?: collection
    val at = if (series != null) number else position
    BookDetails(
        series = name?.let { if (at == null) it else "$it, book $at" },
        publisher = publisher,
        published = published,
        language = language,
        subjects = subjects,
        description = description,
    )
}.getOrDefault(BookDetails())
