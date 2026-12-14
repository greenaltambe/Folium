package com.greenaltambe.folium.data.dictionary

import com.greenaltambe.folium.data.db.SavedWord
import kotlin.random.Random

private const val OTHERS = 3 // wrong meanings offered beside the right one
private const val GAP = "_____"

/** How a word is asked for, harder as it is better known. */
sealed interface Exercise {
    /** Think of the meaning, turn the card over, and say how it went. */
    data object Recall : Exercise

    /** Pick the meaning from a few. */
    data class Choose(val options: List<String>, val right: String) : Exercise

    /** Type the word missing from the sentence it was met in. */
    data class Fill(val sentence: String, val hint: String) : Exercise
}

private fun wholeWord(word: String) =
    Regex("""(?<![\p{L}\p{N}])${Regex.escape(word)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

// such as /ˈpʌblɪʃt/, one or several, perhaps marked UK or US
private val SOUND = Regex("""(?:(?:(?:UK|US|IPA)[^/\[]{0,12})?(?:/[^/]+/|\[[^\]]+])[,;]?\s*)+""")

/** Whether a line of a meaning only says how the word sounds. */
fun isSound(line: String): Boolean = SOUND.matches(line.trim())

// "adj. 1." and the like, before what is meant
private val LABEL = Regex(
    """^(?:(?:adj|adv|n|v|prep|conj|interj|pron)\.\s*|(?:noun|verb|adjective|adverb)\s+(?=\d))?""" +
            """(?:\d+[.):]\s*)?(?:\([a-z, -]+\)\s*)?"""
)

/** The first thing a meaning says, short, and without the word itself to give it away. */
fun gist(word: SavedWord): String {
    val lines = word.meaning.lines().map { it.trim() }.filter { it.isNotEmpty() && !isSound(it) }
    // not an example, nor a bare heading such as "adj"
    val line = lines.firstOrNull { it.first() !in "\"“‘'" && it.length > 8 }
        ?: lines.firstOrNull() ?: return ""
    val said = line.replace(LABEL, "").replace(wholeWord(word.word), "…")
    return shortened(said, 140)
}

/** The sentence with the word taken out; null when it is not there. */
fun blanked(word: SavedWord): String? = wholeWord(word.word)
    .takeIf { it.containsMatchIn(word.sentence) }?.replace(word.sentence, GAP)

/**
 * What to ask of [word]. [others] lend wrong meanings. One forgotten in this sitting is simply
 * recalled, as is one for which there is not enough to ask anything harder. [seed] keeps the
 * order of the choices the same for one card.
 */
fun exercise(word: SavedWord, others: List<SavedWord>, missed: Boolean, seed: Int): Exercise {
    if (missed || word.box < 2) return Exercise.Recall
    if (word.box >= 4) {
        return blanked(word)?.let { Exercise.Fill(it, gist(word)) } ?: Exercise.Recall
    }
    val right = gist(word)
    val random = Random(seed)
    val wrong = others.filter { it.word != word.word && !isPassage(it.word) }
        .map(::gist).filter { it.isNotEmpty() && it != right }.distinct()
        .shuffled(random).take(OTHERS)
    if (right.isEmpty() || wrong.size < OTHERS) return Exercise.Recall
    return Exercise.Choose((wrong + right).shuffled(random), right)
}

/**
 * Whether books in [a] and [b], as language tags, share a language. One not known goes with any.
 */
fun sameLanguage(a: String, b: String): Boolean = a.isEmpty() || b.isEmpty() ||
        a.substringBefore('-').equals(b.substringBefore('-'), ignoreCase = true)

/** What a typed answer is worth: right, one letter out (in a word long enough), or wrong. */
fun typedGrade(typed: String, word: String): Grade {
    val a = cleanWord(typed).lowercase()
    val b = word.lowercase()
    return when {
        a == b -> Grade.KNEW
        b.length >= 4 && oneApart(a, b) -> Grade.HARD
        else -> Grade.FORGOT
    }
}

// a letter wrong, missing or extra, or two next to each other swapped
private fun oneApart(a: String, b: String): Boolean {
    var start = 0
    while (start < a.length && start < b.length && a[start] == b[start]) start++
    var end = 0
    while (end < a.length - start && end < b.length - start &&
        a[a.lastIndex - end] == b[b.lastIndex - end]
    ) end++
    val x = a.substring(start, a.length - end)
    val y = b.substring(start, b.length - end)
    return (x.length <= 1 && y.length <= 1) ||
            (x.length == 2 && y.length == 2 && x == y.reversed())
}
