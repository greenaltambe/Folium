package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.dictionary.WebDictionary
import com.greenaltambe.folium.data.dictionary.readWebDictionaries
import com.greenaltambe.folium.data.dictionary.webPattern
import com.greenaltambe.folium.data.dictionary.writeWebDictionaries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebDictionariesTest {
    @Test
    fun anAddressNeedsAPlaceForTheWord() {
        assertEquals("https://a.com/?q=%s", webPattern(" a.com/?q={word} "))
        assertEquals("http://a.com/%s", webPattern("http://a.com/%s"))
        assertNull(webPattern("a.com/search"))
        assertNull(webPattern("https://%s.com/"))
        assertNull(webPattern("javascript://a.b/%s"))
        assertNull(webPattern("a.com/a b %s"))
    }

    @Test
    fun whatIsKeptIsReadBack() {
        val all = listOf(WebDictionary("One", "https://a.com/%s"), WebDictionary("Two", "https://b.org/?w=%s"))
        assertEquals(all, readWebDictionaries(writeWebDictionaries(all)))
        assertEquals(emptyList<WebDictionary>(), readWebDictionaries(""))
    }
}
