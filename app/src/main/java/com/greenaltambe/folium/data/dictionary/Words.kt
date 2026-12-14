package com.greenaltambe.folium.data.dictionary

private const val LONGEST = 400 // a sentence or two, for translating

/**
 * Selected or typed text made ready to look up: without the hidden hyphenation marks books carry,
 * with plain apostrophes, and without the punctuation around it.
 */
fun cleanWord(text: String): String = text
    .replace(Regex("[\u00AD\u200B-\u200D\u2060\uFEFF]"), "")
    .replace('’', '\'').replace('‘', '\'').replace('ʼ', '\'')
    .replace(Regex("[‐‑]"), "-")
    .replace(Regex("\\s+"), " ")
    .trim { !it.isLetterOrDigit() }
    .take(LONGEST)

/** The word as written, then the plainer words it may be a form of. English endings only. */
internal fun formsOf(word: String): List<String> {
    val lower = word.lowercase()
    val forms = mutableListOf(word, lower)

    // somebody'll, we're, didn't
    val whole = mapOf("can't" to "can", "won't" to "will", "shan't" to "shall")[lower]
    val bare = whole ?: listOf("n't", "'ll", "'re", "'ve", "'d", "'m", "'s", "'")
        .firstOrNull { lower.endsWith(it) && lower.length > it.length }
        ?.let { lower.dropLast(it.length) } ?: lower
    forms += bare

    // well-known may be listed as one word or two
    if ('-' in bare) {
        forms += bare.replace("-", "")
        forms += bare.replace('-', ' ')
    }

    fun without(ending: String, add: String = "") {
        if (bare.length > ending.length + 1 && bare.endsWith(ending)) {
            forms += bare.dropLast(ending.length) + add
        }
    }
    without("ies", "y")
    without("ied", "y")
    without("s")
    without("es")
    without("ed")
    without("d")
    without("ing")
    without("ing", "e")
    without("ly")
    without("est")
    without("er")
    // running, stopped: the doubled letter goes
    listOf("ing", "ed").forEach { ending ->
        val stem = bare.removeSuffix(ending)
        if (stem != bare && stem.length > 2 && stem.last() == stem[stem.length - 2]) {
            forms += stem.dropLast(1)
        }
    }
    return forms.distinct()
}

private val SPACES = Regex("\\s+")

/**
 * How a looked-up [text] is kept: a word or a short phrase in small letters, so that it is one
 * entry wherever it was met; anything longer as it was written.
 */
fun keptAs(text: String): String = if (isPassage(text)) text else text.lowercase()

/** Longer than a word or a short phrase. */
fun isPassage(text: String): Boolean = text.split(SPACES).size > 3

/** The [sentence] something was met in, or "" when [text] is all there is to it. */
fun contextOf(text: String, sentence: String): String =
    if (cleanWord(sentence).equals(text, ignoreCase = true)) "" else sentence

/** A meaning cut to at most [most] letters, at the end of a line where there is one. */
fun shortened(meaning: String, most: Int = 600): String {
    if (meaning.length <= most) return meaning
    val cut = meaning.take(most)
    return if ('\n' in cut) cut.substringBeforeLast('\n') else cut.substringBeforeLast(' ') + "…"
}
