package com.greenaltambe.folium.data

/** A highlighted passage, with the name of the chapter it is in and what was noted of it. */
data class Passage(val chapter: String, val text: String, val note: String?)

/** A book and its passages, in reading order. */
data class Marked(val title: String, val author: String?, val passages: List<Passage>)

/** The passages as a Markdown file, to be read or kept anywhere. */
fun markdown(books: List<Marked>): String = buildString {
    books.forEach { book ->
        append("# ${book.title}\n")
        if (!book.author.isNullOrBlank()) append("*${book.author}*\n")
        var chapter: String? = null
        book.passages.forEach { passage ->
            if (passage.chapter != chapter) {
                chapter = passage.chapter
                append("\n## $chapter\n")
            }
            append("\n> ${passage.text.trim().replace("\n", "\n> ")}\n")
            val note = passage.note?.trim()
            if (!note.isNullOrEmpty()) append("\n$note\n")
        }
        append('\n')
    }
}
