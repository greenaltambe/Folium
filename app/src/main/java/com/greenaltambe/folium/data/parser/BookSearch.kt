package com.greenaltambe.folium.data.parser

import androidx.core.text.HtmlCompat

/*
 * Searching the book's text. The text is built the same way as in the page script that later
 * scrolls to a match (buildShowMatchScript), so "the 3rd match in this chapter" means the same
 * in both places.
 */

/** Which part of the book to look in, relative to where the reader is. */
enum class SearchScope { ALL, READ, UNREAD }

data class SearchOptions(
    val scope: SearchScope = SearchScope.ALL,
    val matchCase: Boolean = false,
    val wholeWord: Boolean = false,
    val regex: Boolean = false,
)

/**
 * A place where the query was found. [ordinal] counts the earlier places in the chapter holding
 * exactly the same text as [match], which is how the page finds it again.
 */
data class SearchResult(
    val chapterIndex: Int,
    val start: Int, // position in the chapter's text
    val ordinal: Int,
    val before: String,
    val match: String,
    val after: String,
    val bookFraction: Float = 0f, // how far into the book, 0 to 1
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

/**
 * Where the element with this id begins, as a position in [chapterText]. Null if there is none.
 */
fun anchorPosition(html: String, id: String): Int? {
    val tag = Regex("<[^>]*\\sid\\s*=\\s*([\"'])${Regex.escape(id)}\\1").find(html) ?: return null
    return chapterText(html.substring(0, tag.range.first)).length
}

/** The pattern for a query, or null if it is empty or an invalid regular expression. */
fun searchPattern(query: String, options: SearchOptions): Regex? {
    // a typed expression keeps its spacing; plain text is tidied like the book's text
    val typed = if (options.regex) {
        query.replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"')
    } else {
        normalizeForSearch(query).trim()
    }
    if (typed.isEmpty()) return null
    var pattern = if (options.regex) typed else Regex.escape(typed)
    // no letter or digit on either side
    if (options.wholeWord) pattern = "(?<![\\p{L}\\p{N}])(?:$pattern)(?![\\p{L}\\p{N}])"
    val flags = if (options.matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
    return runCatching { Regex(pattern, flags) }.getOrNull()
}

fun findMatches(text: String, pattern: Regex, chapterIndex: Int): Sequence<SearchResult> {
    // for each distinct matched text: how far it has been counted, and how many so far
    val counted = mutableMapOf<String, Pair<Int, Int>>()
    return pattern.findAll(text).filter { it.value.isNotEmpty() }.map { found ->
        val at = found.range.first
        val end = found.range.last + 1
        var (from, count) = counted[found.value] ?: (0 to 0)
        while (true) {
            val earlier = text.indexOf(found.value, from)
            if (earlier == -1 || earlier >= at) break
            count++
            from = earlier + found.value.length
        }
        counted[found.value] = from to count
        SearchResult(
            chapterIndex = chapterIndex,
            start = at,
            ordinal = count,
            before = text.substring((at - 40).coerceAtLeast(0), at),
            match = found.value,
            after = text.substring(end, (end + 60).coerceAtMost(text.length)),
        )
    }
}
