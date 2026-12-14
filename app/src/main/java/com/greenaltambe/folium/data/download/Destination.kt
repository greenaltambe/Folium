package com.greenaltambe.folium.data.download

import com.greenaltambe.folium.data.parser.normalizeForSearch

/** A folder of books, by name, and whose books and which series are in it. */
data class BookFolder(
    val name: String,
    val authors: Set<String> = emptySet(),
    val series: Set<String> = emptySet(),
)

private val UNSAFE = Regex("""[\\/:*?"<>|\u0000-\u001F]""")

/** [text] made fit to name a file or folder. */
fun safeName(text: String): String = text.replace(UNSAFE, " ").replace(Regex("\\s+"), " ")
    .trim().trim('.').take(100).trim()

fun fileName(title: String, author: String?): String {
    val name = listOfNotNull(author?.ifBlank { null }, title).joinToString(" - ")
    return safeName(name).ifEmpty { "Book" } + ".epub"
}

private fun same(a: String, b: String) =
    normalizeForSearch(a).trim().equals(normalizeForSearch(b).trim(), ignoreCase = true)

/** The one of [names] that [wanted] means, capitals aside: storage often cannot tell them apart. */
fun existingName(names: List<String>, wanted: String): String? =
    names.firstOrNull { it == wanted } ?: names.firstOrNull { it.equals(wanted, ignoreCase = true) }

/**
 * The folder, directly under the books folder, to offer for a book: one already holding its
 * series, then one for its author, and failing those a new one named after the series or the
 * author. "" for the books folder itself, when nothing is known to name one by.
 */
fun suggestFolder(folders: List<BookFolder>, author: String?, series: String?): String {
    fun holding(wanted: String?, of: (BookFolder) -> Set<String>): String? {
        if (wanted.isNullOrBlank()) return null
        return (folders.firstOrNull { same(it.name, wanted) }
            ?: folders.firstOrNull { folder -> of(folder).any { same(it, wanted) } })?.name
    }
    return holding(series) { it.series }
        // a series not yet here gets its own folder, not its author's
        ?: series?.ifBlank { null }?.let(::safeName)
        ?: holding(author) { it.authors }
        ?: safeName(author.orEmpty())
}
