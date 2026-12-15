package com.greenaltambe.folium.data.sync

import com.greenaltambe.folium.data.backup.Backup
import com.greenaltambe.folium.data.backup.newHighlights
import com.greenaltambe.folium.data.db.Highlight
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** A WebDAV server that keeps its files in memory, as Koofr would. */
private class FakeDav : Dispatcher() {
    val files = mutableMapOf<String, ByteArray>()
    val folders = mutableSetOf<String>()
    var password = "secret"
    val seen = mutableListOf<String>()

    override fun dispatch(request: RecordedRequest): MockResponse {
        seen += "${request.method} ${request.url.encodedPath}"
        val auth = request.headers["Authorization"].orEmpty()
        if (auth != okhttp3.Credentials.basic("me@example.com", password, Charsets.UTF_8)) {
            return MockResponse.Builder().code(401).build()
        }
        val path = request.url.encodedPath.trim('/').removePrefix("dav/")
        return when (request.method) {
            "PROPFIND" -> {
                val inside = files.keys.filter { it.startsWith("$path/") }
                val body = buildString {
                    append("<?xml version=\"1.0\"?><D:multistatus xmlns:D=\"DAV:\">")
                    append("<D:response><D:href>/dav/$path/</D:href></D:response>")
                    inside.forEach { append("<D:response><D:href>/dav/${it.replace(" ", "%20")}</D:href></D:response>") }
                    append("</D:multistatus>")
                }
                MockResponse.Builder().code(207).body(body).build()
            }
            "MKCOL" ->
                if (folders.add(path)) MockResponse.Builder().code(201).build()
                else MockResponse.Builder().code(405).build()
            "PUT" -> { files[path] = request.body!!.toByteArray(); MockResponse.Builder().code(201).build() }
            "GET" -> files[path]?.let { MockResponse.Builder().code(200).body(okio.Buffer().write(it)).build() }
                ?: MockResponse.Builder().code(404).build()
            else -> MockResponse.Builder().code(405).build()
        }
    }
}

/** A library that is only its highlights, merged the way the real one merges them. */
private class FakeLibrary(var highlights: List<Highlight>) : SyncedLibrary {
    override suspend fun snapshot(withSettings: Boolean) = Backup(folium = 2, highlights = highlights)
    override suspend fun absorb(backup: Backup, withSettings: Boolean): Int {
        highlights = highlights + newHighlights(highlights, backup.highlights)
        return backup.highlights.map { it.bookHash }.distinct().size
    }
}

private fun mark(book: String, at: Int) =
    Highlight(bookHash = book, chapterIndex = 0, start = at, end = at + 5, text = "t$at", createdAt = 1)

class SyncTest {
    private val dav = FakeDav()
    private val server = MockWebServer()

    @Before fun start() { server.dispatcher = dav; server.start() }
    @After fun stop() { server.close() }

    private fun client(user: String = "me@example.com", password: String = "secret") =
        WebDav(server.url("/dav").toString().trimEnd('/'), user, password, secureOnly = false)

    @Test
    fun twoDevicesEndWithEachOthersHighlights() = runBlocking {
        val phone = FakeLibrary(listOf(mark("a", 1)))
        val tablet = FakeLibrary(listOf(mark("a", 9), mark("b", 3)))

        Sync(client(), phone, "phone").run()
        Sync(client(), tablet, "tablet").run() // reads the phone's file, writes its own
        Sync(client(), phone, "phone").run() // and now the phone reads the tablet's

        val starts = { l: FakeLibrary -> l.highlights.map { it.bookHash to it.start }.toSet() }
        assertEquals(setOf("a" to 1, "a" to 9, "b" to 3), starts(phone))
        assertEquals(starts(phone), starts(tablet))
    }

    @Test
    fun aDeviceWritesOnlyItsOwnFile() = runBlocking {
        Sync(client(), FakeLibrary(listOf(mark("a", 1))), "phone").run()
        Sync(client(), FakeLibrary(emptyList()), "tablet").run()
        assertEquals(setOf("Folium/folium-phone.json", "Folium/folium-tablet.json"), dav.files.keys)
    }

    @Test
    fun syncingAgainChangesNothing() = runBlocking {
        val phone = FakeLibrary(listOf(mark("a", 1)))
        Sync(client(), phone, "phone").run()
        val first = dav.files.toMap()
        Sync(client(), phone, "phone").run()
        assertEquals(first.keys, dav.files.keys)
        assertEquals(1, phone.highlights.size)
    }

    @Test
    fun aFileThatCannotBeReadIsLeftAlone() = runBlocking {
        dav.files["Folium/folium-other.json"] = "not json".toByteArray()
        val phone = FakeLibrary(listOf(mark("a", 1)))
        Sync(client(), phone, "phone").run()
        assertEquals(1, phone.highlights.size)
        assertTrue("Folium/folium-phone.json" in dav.files)
    }

    @Test
    fun aWrongPasswordIsSaidPlainly() = runBlocking {
        try {
            client(password = "wrong").check()
            fail()
        } catch (e: SyncFailure) {
            assertEquals("Wrong email or app password", e.message)
        }
    }

    @Test
    fun onlySecureAddressesAreUsed() = runBlocking {
        try {
            WebDav("http://app.koofr.net/dav/Koofr", "me", "pw").check()
            fail()
        } catch (e: SyncFailure) {
            assertEquals("The address must start with https://", e.message)
        }
        Unit
    }

    @Test
    fun aMissingFileIsNull() = runBlocking {
        assertNull(client().get("Folium/none.json"))
    }

    @Test
    fun namesAreTheFilesAndNotTheFolder() {
        val answer = """<d:multistatus xmlns:d="DAV:">
            <d:response><d:href>/dav/Koofr/Folium/</d:href></d:response>
            <d:response><d:href>/dav/Koofr/Folium/folium-a%20b.json</d:href></d:response>
            <d:response><d:href>/dav/Koofr/Folium/old/</d:href></d:response>
            <D:response><D:href>/dav/Koofr/Folium/folium-c.json</D:href></D:response></d:multistatus>"""
        assertEquals(listOf("folium-a b.json", "folium-c.json"), names(answer, "Folium"))
    }
}
