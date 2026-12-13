package com.greenaltambe.folium.ui.library

import java.text.Normalizer

// text as it is compared: no accents, no case. [from] says which letter of the original each is
private class Folded(val text: String, val from: IntArray)

private val MARKS = Regex("\\p{Mn}+")
private val BETWEEN = Regex("""[^\p{L}\p{N}]+""")

private fun fold(original: String): Folded {
    val text = StringBuilder()
    val from = ArrayList<Int>(original.length)
    original.forEachIndexed { at, letter ->
        val plain = if (letter.code < 128) letter.lowercaseChar().toString()
        else Normalizer.normalize(letter.toString(), Normalizer.Form.NFD)
            .replace(MARKS, "").lowercase()
        plain.forEach { text.append(it); from.add(at) }
    }
    return Folded(text.toString(), from.toIntArray())
}

private fun wordsOf(query: String) =
    fold(query).text.split(Regex("""\s+""")).filter { it.isNotEmpty() }

// short words must be right: a slip in them matches far too much
private fun slips(word: String) = when {
    word.length < 4 -> 0
    word.length < 8 -> 1
    else -> 2
}

// whether [word] is the start of [token] but for a few letters wrong, missing, extra or swapped
private fun near(word: String, token: String, allowed: Int): Boolean {
    if (allowed == 0 || token.length < word.length - allowed) return false
    val width = minOf(token.length, word.length + allowed)
    var before = IntArray(width + 1)
    var above = IntArray(width + 1) { it }
    for (i in 1..word.length) {
        val row = IntArray(width + 1)
        row[0] = i
        for (j in 1..width) {
            val same = if (word[i - 1] == token[j - 1]) 0 else 1
            row[j] = minOf(above[j] + 1, row[j - 1] + 1, above[j - 1] + same)
            if (i > 1 && j > 1 && word[i - 1] == token[j - 2] && word[i - 2] == token[j - 1]) {
                row[j] = minOf(row[j], before[j - 2] + 1)
            }
        }
        before = above
        above = row
    }
    return above.min() <= allowed
}

/**
 * How well [text] answers [query], the lower the better; null when it does not. Every word has to
 * be somewhere in it, in any order.
 */
fun matchRank(text: String, query: String): Int? {
    val words = wordsOf(query)
    if (words.isEmpty()) return 0
    val folded = fold(text).text
    val tokens by lazy { folded.split(BETWEEN).filter { it.isNotEmpty() } }
    var slipped = false
    for (word in words) {
        if (word in folded) continue
        if (tokens.none { near(word, it, slips(word)) }) return null
        slipped = true
    }
    return when {
        slipped -> 2
        folded.startsWith(words.first()) -> 0
        else -> 1
    }
}

/** The stretches of [text] that [query] matched, to be marked. */
fun matchedIn(text: String, query: String): List<IntRange> {
    val folded = fold(text)
    val found = mutableListOf<IntRange>()
    fun mark(start: Int, length: Int) {
        found += folded.from[start]..folded.from[start + length - 1]
    }
    wordsOf(query).forEach { word ->
        var at = folded.text.indexOf(word)
        if (at >= 0) {
            while (at >= 0) {
                mark(at, word.length)
                at = folded.text.indexOf(word, at + word.length)
            }
        } else {
            // a word with a slip in it marks the word it was taken for
            var start = 0
            folded.text.split(BETWEEN).forEach { token ->
                val here = folded.text.indexOf(token, start)
                start = here + token.length
                if (token.isNotEmpty() && near(word, token, slips(word))) {
                    mark(here, minOf(token.length, word.length))
                }
            }
        }
    }
    return found
}
