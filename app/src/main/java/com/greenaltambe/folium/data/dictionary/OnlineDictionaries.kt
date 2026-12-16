package com.greenaltambe.folium.data.dictionary

import org.json.JSONArray
import java.util.Locale
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL

// names the app, and nothing about the user
private const val AGENT = "Folium/1.0 (Android e-book reader)"

/** Only the word, and the book's language for Wikipedia, are sent. Throws without a connection. */
internal suspend fun lookupOnline(
    source: OnlineSource,
    word: String,
    language: String,
    merriamKey: String,
    translateTo: String,
): List<Pair<String, String>> = withContext(Dispatchers.IO) {
    val code = twoLetters(language)
    if (source == OnlineSource.TRANSLATION) return@withContext translate(word, code, translateTo)
    // titles are case sensitive in places: a word starting a sentence is usually listed lower case
    listOf(word, word.lowercase()).distinct().firstNotNullOfOrNull { form ->
        val encoded = Uri.encode(form)
        try {
            when (source) {
                OnlineSource.WIKTIONARY -> wiktionary(Uri.encode(form.replace(' ', '_')), code)
                OnlineSource.WIKIPEDIA -> wikipedia(form, code)
                OnlineSource.URBAN -> urban(encoded)
                OnlineSource.MERRIAM_WEBSTER -> merriam(encoded, merriamKey)
                OnlineSource.TRANSLATION -> emptyList() // handled above
            }.takeIf { it.isNotEmpty() }
        } catch (_: FileNotFoundException) {
            null // no such page
        }
    }.orEmpty()
}

// MyMemory: a free translation service, with a daily limit
private fun translate(text: String, from: String, to: String): List<Pair<String, String>> {
    val target = twoLetters(to)
    check(target != from) { "Pick the language to translate into under Manage dictionaries." }
    val json = fetch(
        "https://api.mymemory.translated.net/get?q=${Uri.encode(text)}&langpair=$from%7C$target"
    )
    val translated = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
    check(json.optInt("responseStatus") == 200) {
        "The translation service turned this down. It may be its daily limit."
    }
    if (translated.isBlank()) return emptyList()
    val name = Locale(target).getDisplayLanguage(Locale.ENGLISH)
    return listOf("$name · by MyMemory" to escaped(translated))
}

// books say "en", "en-US" or "eng"; the web wants "en". Anything unknown is taken as English
private fun twoLetters(language: String): String {
    val code = language.substringBefore('-').substringBefore('_').lowercase()
    val known = Locale.getISOLanguages()
    if (code.length == 2 && code in known) return code
    return known.firstOrNull { Locale(it).isO3Language == code } ?: "en"
}

private fun escaped(text: String) =
    text.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>")

private fun fetch(address: String) = JSONObject(read(address))

private fun read(address: String): String {
    val connection = URL(address).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("User-Agent", AGENT)
        if (connection.responseCode == 404) throw FileNotFoundException()
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

private fun wiktionary(title: String, code: String): List<Pair<String, String>> {
    val json = fetch("https://en.wiktionary.org/api/rest_v1/page/definition/$title")
    // the book's language alone, where it has the word: others only when it does not
    val languages = if (json.has(code)) listOf(code) else json.keys().asSequence().toList().take(3)
    return languages.flatMap { language ->
        val groups = json.optJSONArray(language) ?: return@flatMap emptyList()
        // symbols and codes, which belong to no language, come after its own words
        (0 until groups.length()).map(groups::getJSONObject)
            .sortedBy { it.optString("language") == "Translingual" }
            .mapNotNull { group ->
            val meanings = group.optJSONArray("definitions") ?: return@mapNotNull null
            val text = (0 until meanings.length())
                .map { meanings.getJSONObject(it).optString("definition") }
                .filter { it.isNotBlank() }
                .take(8)
                .mapIndexed { number, meaning -> "${number + 1}: $meaning" }
                .joinToString("<br>")
            if (text.isEmpty()) return@mapNotNull null
            val part = group.optString("partOfSpeech").lowercase()
            // the language is only worth saying when it is not the book's
            val title = if (language == code) part
            else "$part · ${group.optString("language")}"
            title to text
            }
    }
}

// searches, so a name or a word without a page of its own still finds something
private fun wikipedia(word: String, code: String): List<Pair<String, String>> {
    val json = fetch(
        "https://$code.wikipedia.org/w/api.php?action=query&format=json&generator=search" +
                "&gsrsearch=${Uri.encode(word)}&gsrlimit=4&prop=extracts&exintro=1&explaintext=1" +
                "&exsentences=4&exlimit=4&redirects=1"
    )
    val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
    return pages.keys().asSequence().map { pages.getJSONObject(it) }
        .sortedBy { it.optInt("index") }
        .map { it.optString("title") to it.optString("extract").trim() }
        // the search also turns up pages that have nothing to do with it
        .filter { (title, text) -> title.contains(word, true) || text.contains(word, true) }
        // a list of meanings with the list cut off says nothing
        .filterNot { it.second.isEmpty() || it.second.endsWith("may refer to:") }
        .take(3)
        .map { it.first to escaped(it.second) }
        .toList()
}

// an unofficial but open address, needing no key
private fun urban(term: String): List<Pair<String, String>> {
    val list = fetch("https://api.urbandictionary.com/v0/define?term=$term").optJSONArray("list")
        ?: return emptyList()
    return (0 until minOf(list.length(), 3)).map { index ->
        val entry = list.getJSONObject(index)
        // [brackets] mark their links
        fun text(key: String) =
            escaped(entry.optString(key).replace("[", "").replace("]", "").replace("\r", "").trim())
        val example = text("example")
        entry.optString("word") to
                text("definition") + if (example.isEmpty()) "" else "<br><i>$example</i>"
    }
}

private fun merriam(word: String, key: String): List<Pair<String, String>> {
    val text = read(
        "https://dictionaryapi.com/api/v3/references/collegiate/json/$word?key=${Uri.encode(key)}"
    )
    // a refused key is answered in plain words
    check(text.startsWith("[")) { "Merriam-Webster didn't accept the key." }
    val list = JSONArray(text)
    // with no such word there are only spellings, which are not objects
    return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.take(4).mapNotNull { entry ->
        val meanings = entry.optJSONArray("shortdef") ?: return@mapNotNull null
        if (meanings.length() == 0) return@mapNotNull null
        val heading = entry.optJSONObject("hwi")
        val said = heading?.optJSONArray("prs")?.optJSONObject(0)?.optString("mw").orEmpty()
        val title = listOf(
            heading?.optString("hw").orEmpty().replace("*", ""),
            entry.optString("fl"),
            if (said.isEmpty()) "" else "\\$said\\",
        ).filter { it.isNotEmpty() }.joinToString(" · ")
        title to (0 until meanings.length())
            .joinToString("<br>") { "${it + 1}: ${escaped(meanings.getString(it))}" }
    }
}
