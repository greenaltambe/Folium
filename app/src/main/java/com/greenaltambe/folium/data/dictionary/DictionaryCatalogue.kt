package com.greenaltambe.folium.data.dictionary

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** A free dictionary that can be fetched from inside the app. */
data class DownloadableDictionary(
    val name: String,
    val from: String, // two or three letter codes, for searching
    val to: String,
    val address: String,
    val bytes: Long,
    val source: String,
    // what its files are called, so the folder it is installed into: tells whether it is here already
    val id: String = "$from-$to",
)

/** English explained in English: WordNet and Wiktionary, built by the koreader-dicts project. */
val englishDictionary = DownloadableDictionary(
    name = "English (WordNet + Wiktionary)",
    from = "eng",
    to = "eng",
    address = "https://github.com/DanielGregorini/koreader-dicts/releases/latest/download/en-en.zip",
    bytes = 91_941_511,
    source = "koreader-dicts · CC BY-SA 4.0",
    id = "en-en",
)

private fun languageName(code: String): String {
    val two = Locale.getISOLanguages().firstOrNull { Locale(it).isO3Language == code }
    return two?.let { Locale(it).getDisplayLanguage(Locale.ENGLISH) } ?: code
}

/** FreeDict's list of its two-language dictionaries, fetched when asked for. */
internal suspend fun freeDictCatalogue(): List<DownloadableDictionary> = withContext(Dispatchers.IO) {
    val connection =
        URL("https://freedict.org/freedict-database.json").openConnection() as HttpURLConnection
    val text = try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "Folium/1.0 (Android e-book reader)")
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
    val list = JSONArray(text)
    (0 until list.length()).mapNotNull { index ->
        val entry = list.optJSONObject(index) ?: return@mapNotNull null
        val codes = entry.optString("name").split('-')
        val releases = entry.optJSONArray("releases")
        if (codes.size != 2 || releases == null) return@mapNotNull null
        val release = (0 until releases.length()).map { releases.getJSONObject(it) }
            .firstOrNull { it.optString("platform") == "stardict" } ?: return@mapNotNull null
        val address = release.optString("URL")
        // only ever from FreeDict's own download server
        if (!address.startsWith("https://download.freedict.org/")) return@mapNotNull null
        DownloadableDictionary(
            name = "${languageName(codes[0])} → ${languageName(codes[1])}",
            from = codes[0],
            to = codes[1],
            address = address,
            bytes = release.optString("size").toLongOrNull() ?: 0,
            source = "FreeDict",
        )
    }.sortedBy { it.name }
}
