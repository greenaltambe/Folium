package com.greenaltambe.folium.data.parser

import androidx.core.text.HtmlCompat

/*
 * Searching the book's text. The text is built the same way as in the page script that later
 * scrolls to a match (buildShowMatchScript), so "the 3rd match in this chapter" means the same
 * in both places.
 */

/** A place where the query was found. [ordinal] counts the matches within that chapter. */
data class SearchResult(
    val chapterIndex: Int,
    val ordinal: Int,
    val before: String,
    val match: String,
    val after: String,
)

private const val OPTIONS = "(?is)"
private val notText = Regex("$OPTIONS<!--.*?-->|<head\\b.*?</head>|<style\\b.*?</style>|<script\\b.*?</script>|<[?!][^>]*>")
// these separate words; other tags (italics, links) can sit in the middle of one
private val blockTags = Regex("$OPTIONS</?(p|div|br|li|ul|ol|h[1-6]|blockquote|tr|td|th|table|section|aside|article|header|footer|nav|figure|figcaption|dd|dt|dl|hr|pre|body)\\b[^>]*>")
private val anyTag = Regex("<[^>]*>")
private val entity = Regex("&#?\\w+;")
private val spaces = Regex("[\\s\\u00A0]+")

/** Straight quotes and no soft hyphens, so what is typed matches what is printed. */
fun normalizeForSearch(text: String): String = text
    .replace('’', '\'').replace('‘', '\'')
    .replace('“', '"').replace('”', '"')
    .replace("­", "")
    .replace(spaces, " ")

fun chapterText(html: String): String {
    val stripped = html.replace(notText, "").replace(blockTags, " ").replace(anyTag, "")
    val decoded = stripped.replace(entity) {
        HtmlCompat.fromHtml(it.value, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
    }
    return normalizeForSearch(decoded).trim()
}

fun findMatches(text: String, query: String, chapterIndex: Int, limit: Int): List<SearchResult> {
    val results = mutableListOf<SearchResult>()
    var from = 0
    while (results.size < limit) {
        val at = text.indexOf(query, from, ignoreCase = true)
        if (at == -1) break
        val end = at + query.length
        results += SearchResult(
            chapterIndex = chapterIndex,
            ordinal = results.size,
            before = text.substring((at - 40).coerceAtLeast(0), at),
            match = text.substring(at, end),
            after = text.substring(end, (end + 60).coerceAtMost(text.length)),
        )
        from = end
    }
    return results
}
