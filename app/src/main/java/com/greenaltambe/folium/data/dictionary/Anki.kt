package com.greenaltambe.folium.data.dictionary

import com.greenaltambe.folium.data.db.SavedWord

/**
 * The words as a file Anki imports: a card to a line, the word in front, then what it means, the
 * sentence and the book. [book] is a word's book by name, "" if it is gone.
 */
fun ankiCsv(words: List<SavedWord>, book: (SavedWord) -> String): String = buildString {
    // read by Anki: how the columns are split, and that the fields are HTML
    append("#separator:Comma\n#html:true\n#columns:Word,Meaning,Sentence,Book\n")
    words.forEach { word ->
        append(
            listOf(word.word, word.meaning, word.sentence, book(word))
                .joinToString(",") { field(it) }
        )
        append('\n')
    }
}

private fun field(text: String): String = "\"" + text
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\r", "").replace("\n", "<br>")
    .replace("\"", "\"\"") + "\""
