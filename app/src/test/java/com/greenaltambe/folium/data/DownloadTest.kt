package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.download.BookFolder
import com.greenaltambe.folium.data.download.bookOf
import com.greenaltambe.folium.data.download.searchAddress
import com.greenaltambe.folium.data.download.catalogueAddress
import com.greenaltambe.folium.data.download.coverOf
import com.greenaltambe.folium.data.download.isBook
import com.greenaltambe.folium.data.download.isEpub
import com.greenaltambe.folium.data.download.epubOf
import com.greenaltambe.folium.data.download.existingName
import com.greenaltambe.folium.data.download.fileName
import com.greenaltambe.folium.data.download.parseFeed
import com.greenaltambe.folium.data.download.suggestFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadTest {
    private fun feed(entries: String) = parseFeed(
        ("""<?xml version="1.0"?><feed xmlns="http://www.w3.org/2005/Atom">""" +
                """<link rel="next" href="/x?start=26"/>$entries</feed>""").byteInputStream(),
        "https://example.org/a/list",
    )

    @Test
    fun aListLineLeadsOn() {
        val read = feed(
            """<entry><title>Emma</title><content type="text">Jane Austen</content>
            <link type="application/atom+xml;profile=opds-catalog" rel="subsection" href="/ebooks/158.opds"/>
            <link rel="http://opds-spec.org/image/thumbnail" href="data:image/png;base64,AA"/></entry>"""
        )
        val line = read.entries.single()
        assertEquals("Jane Austen", line.detail)
        assertEquals("https://example.org/ebooks/158.opds", line.more)
        assertNull(line.cover)
        assertEquals("https://example.org/x?start=26", read.next)
        assertNull(bookOf(read))
    }

    @Test
    fun aBookPageGivesItsFullestEpub() {
        fun entry(href: String, length: Int) = """<entry><title>Emma</title>
            <content type="xhtml"><div xmlns="http://www.w3.org/1999/xhtml"><p>Title: Emma</p>
            <p>Summary: "A match-maker."</p></div></content><author><name>Austen, Jane</name></author>
            <link type="application/epub+zip" rel="http://opds-spec.org/acquisition" length="$length" href="$href"/></entry>"""
        val book = bookOf(feed(entry("small.epub", 10) + entry("full.epub", 99)))!!
        assertEquals("A match-maker.", book.summary)
        assertEquals("https://example.org/a/full.epub", epubOf(book)!!.url)
    }

    @Test
    fun theFolderForASeriesOrAnAuthorIsTheOneAlreadyThere() {
        val folders = listOf(
            BookFolder("Apothecary", series = setOf("The Apothecary Diaries")),
            BookFolder("Orwell", authors = setOf("George Orwell")),
        )
        assertEquals("Apothecary", suggestFolder(folders, "Natsu Hyuga", "The Apothecary Diaries"))
        assertEquals("Orwell", suggestFolder(folders, "george orwell", null))
        assertEquals("Jane Austen", suggestFolder(folders, "Jane Austen", null))
        assertEquals("Dune", suggestFolder(folders, "George Orwell", "Dune"))
    }

    @Test
    fun namesLoseWhatAFileCannotHave() {
        assertEquals("A B - What If.epub", fileName("What? If:", "A/B").replace("  ", " "))
        assertEquals("Emma.epub", fileName("Emma", null))
    }

    @Test
    fun linesToAuthorsAreNotBooks() {
        val (authors, emma) = feed(
            """<entry><title>Authors</title><link type="application/atom+xml;profile=opds-catalog"
            href="https://www.gutenberg.org/ebooks/authors/search.opds/?query=emma"/></entry>
            <entry><title>Emma</title><link type="application/atom+xml;profile=opds-catalog"
            href="https://www.gutenberg.org/ebooks/158.opds"/></entry>"""
        ).entries
        assertFalse(isBook(authors))
        assertNull(coverOf(authors))
        assertTrue(isBook(emma))
        assertEquals("https://www.gutenberg.org/cache/epub/158/pg158.cover.medium.jpg", coverOf(emma))
    }

    @Test
    fun anAudioBookHasNoEpub() {
        val book = bookOf(
            feed(
                """<entry><title>Read aloud</title><link type="audio/mpeg"
                rel="http://opds-spec.org/acquisition" href="a.mp3"/></entry>"""
            )
        )!!
        assertNull(epubOf(book))
    }

    @Test
    fun aFolderDifferingOnlyInCapitalsIsTheSameOne() {
        assertEquals("Orwell", existingName(listOf("Austen", "Orwell"), "orwell"))
        assertEquals("orwell", existingName(listOf("Orwell", "orwell"), "orwell"))
        assertNull(existingName(listOf("Austen"), "Orwell"))
    }

    @Test
    fun aCatalogueSaysItsNameAndHowToSearchIt() {
        val read = parseFeed(
            """<?xml version="1.0"?><feed xmlns="http://www.w3.org/2005/Atom"><title>Shelf</title>
            <link rel="search" type="application/atom+xml" href="/find?q={searchTerms}&amp;p={startPage?}"/>
            </feed>""".byteInputStream(),
            "https://example.org/opds",
        )
        assertEquals("Shelf", read.title)
        assertFalse(read.search!!.description)
        assertEquals(
            "https://example.org/find?q=war+and+peace&p=",
            searchAddress(read.search!!.url, "war and peace"),
        )
    }

    @Test
    fun onlySecureAddressesAreAsked() {
        assertEquals("https://example.org/opds", catalogueAddress(" example.org/opds "))
        assertNull(catalogueAddress("http://example.org"))
        assertNull(catalogueAddress("two words"))
    }

    @Test
    fun aWebsiteCanHandOverOnlyAnEpub() {
        assertTrue(isEpub("Emma.EPUB", "application/octet-stream"))
        assertTrue(isEpub("download", "application/epub+zip"))
        assertFalse(isEpub("Emma.pdf", "application/pdf"))
    }
}
