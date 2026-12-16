package com.greenaltambe.folium.data.dictionary

/** A dictionary on the web, opened at an address with the word put into it. */
data class WebDictionary(val name: String, val pattern: String)

const val WORD = "%s"

/** What there is until the reader changes it: Oxford offers no free way to show its meanings here. */
val startingWebDictionaries = listOf(
    WebDictionary(
        "Oxford Learner's", "https://www.oxfordlearnersdictionaries.com/search/english/?q=$WORD",
    )
)

/**
 * [typed] as an address to keep, or null where it is not one: it needs a place for the word,
 * written %s or {word}, and is taken to be secure when it does not say.
 */
fun webPattern(typed: String): String? {
    val given = typed.trim().replace("{word}", WORD)
    if (WORD !in given || given.any { it.isWhitespace() }) return null
    val full = if ("://" in given) given else "https://$given"
    if (!full.startsWith("https://") && !full.startsWith("http://")) return null
    // the word cannot say which site is visited
    val site = full.substringAfter("://").substringBefore('/').substringBefore('?')
    return full.takeIf { "." in site && WORD !in site }
}

/** One to a line, name then address. */
fun writeWebDictionaries(all: List<WebDictionary>): String =
    all.joinToString("\n") { "${it.name.replace(Regex("\\s+"), " ").trim()}\t${it.pattern}" }

fun readWebDictionaries(text: String): List<WebDictionary> = text.split("\n").mapNotNull { line ->
    val name = line.substringBefore('\t', "")
    val pattern = webPattern(line.substringAfter('\t', ""))
    if (name.isEmpty() || pattern == null) null else WebDictionary(name, pattern)
}
