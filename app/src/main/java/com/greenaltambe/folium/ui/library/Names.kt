package com.greenaltambe.folium.ui.library

import java.text.Normalizer

// the same name is written many ways: these differences are not differences of name
private val MARKS = Regex("\\p{Mn}+")
private val ARTICLES = Regex("""\b(the|an|a)\b""")
private val NOT_LETTERS = Regex("""[^\p{L}\p{N}]+""")

/** [name] as it is compared: no case, accents, punctuation, spaces or articles. */
fun looseName(name: String): String {
    val plain = Normalizer.normalize(name, Normalizer.Form.NFD).replace(MARKS, "").lowercase()
    val bare = plain.replace(ARTICLES, "").replace(NOT_LETTERS, "")
    // a name that is nothing but those, such as "A", stays itself
    return bare.ifEmpty { plain.trim() }
}

private val BRACKETED = Regex("""\s*[(（\[【][^)）\]】]*[)）\]】]""")
private val ANOTHER = Regex("""(?i)\s*(,|;|&|\band\b)\s*""")

/** The one a book is shelved under: the first author, without what stands in brackets. */
fun firstAuthor(authors: String?): String? {
    val bare = authors?.replace(BRACKETED, "")?.trim().orEmpty()
    return bare.split(ANOTHER).firstOrNull { it.isNotBlank() }?.trim()
}

/** Of the ways a name has been written, the one written most. */
fun usualSpelling(names: List<String>): String =
    names.groupingBy { it.trim() }.eachCount().maxBy { it.value }.key
