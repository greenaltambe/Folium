package com.greenaltambe.folium.data.parser

/** What a file says of itself that the library is arranged by. Any of it may be missing. */
data class FileDetails(
    val series: Series? = null,
    val genres: List<String> = emptyList(),
    val language: String? = null,
    val publisher: String? = null,
    val year: Int? = null,
    val authors: List<String> = emptyList(),
    val description: String? = null, // may hold HTML; read when asked for, not kept
)

/** The year in a date as books write it, if it is a likely one: some say 0101 for "not known". */
fun yearFrom(date: String?): Int? =
    date?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1400..2100 }
