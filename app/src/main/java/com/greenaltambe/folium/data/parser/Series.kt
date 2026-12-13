package com.greenaltambe.folium.data.parser

/** A `<meta>` of the package file, in either of the two ways EPUB writes them. */
data class OpfMeta(
    val name: String? = null, // EPUB 2 style: name and content
    val content: String? = null,
    val property: String? = null, // EPUB 3 style: property and text
    val id: String? = null,
    val refines: String? = null,
    val text: String? = null,
)

/** The series a book says it is part of, and its number there. */
data class Series(val name: String, val index: Double?)

// "The Guardian's 100 Best Novels" is a list a book has been put on, not a series it is part of
private val LIST = Regex("""(?i)\b(best|greatest|top)\b.*\b\d{2,}\b|\b\d{2,}\b.*\b(best|greatest)\b""")

/** EPUB 3's collection is preferred, then the meta that Calibre writes. */
fun seriesFrom(metas: List<OpfMeta>): Series? {
    fun refined(id: String?, property: String) = id?.let {
        metas.find { meta -> meta.refines == "#$id" && meta.property == property }?.text
    }

    val collection = metas
        .filter { it.property == "belongs-to-collection" && it.refines == null }
        // a "set" is a box of books rather than a story told in order
        .firstOrNull {
            !it.text.isNullOrBlank() && refined(it.id, "collection-type") != "set" &&
                    !LIST.containsMatchIn(it.text)
        }
    if (collection != null) {
        return Series(
            collection.text!!.trim(),
            refined(collection.id, "group-position")?.toDoubleOrNull(),
        )
    }

    fun calibre(name: String) = metas.find { it.name == name }?.content?.trim()
    val name = calibre("calibre:series")
    if (name.isNullOrBlank() || LIST.containsMatchIn(name)) return null
    return Series(name, calibre("calibre:series_index")?.toDoubleOrNull())
}
