package com.greenaltambe.folium.data.parser

/** Someone the package file names as a creator, with their part in the book if it says. */
data class Creator(val name: String, val role: String?)

private val SUFFIXES = setOf("jr", "jr.", "sr", "sr.", "ii", "iii", "iv", "phd", "md")

// "Herbert, Frank" is how catalogues file him. Only with one word before the comma, so that two
// people written into one field are left alone
private fun asSaid(name: String): String {
    val parts = name.split(',').map { it.trim() }
    if (parts.size != 2) return name.trim()
    val (last, first) = parts
    if (last.contains(' ') || first.isEmpty() || first.lowercase() in SUFFIXES) return name.trim()
    return "$first $last"
}

/**
 * Who wrote the book: those marked as author, or given no part at all. Illustrators, translators
 * and editors are left out, unless nobody else is named.
 */
fun authorsFrom(creators: List<Creator>): List<String> =
    creators.filter { it.role == null || it.role.equals("aut", ignoreCase = true) }
        .ifEmpty { creators }
        .map { asSaid(it.name) }
        .distinct()
