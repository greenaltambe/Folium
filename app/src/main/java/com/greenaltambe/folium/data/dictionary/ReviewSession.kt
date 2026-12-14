package com.greenaltambe.folium.data.dictionary

import com.greenaltambe.folium.data.db.SavedWord

private const val MOST = 20 // words in one sitting
private const val LATER = 3 // cards before a forgotten word comes round again

/**
 * One sitting of review: the words still to be recalled, in turn. A forgotten one stays until it
 * is recalled. In [practice] nothing is written down.
 */
data class ReviewSession(
    val queue: List<String>,
    val practice: Boolean = false,
    val missed: Set<String> = emptySet(), // forgotten at least once
    val turn: Int = 0, // counts the cards shown, as one can follow itself
    val first: Map<String, Grade> = emptyMap(), // the first answer for each word
    val boxes: Map<String, Int> = emptyMap(), // where each stood at the start
    val id: Long = 0, // tells one sitting from the next
) {
    val total: Int get() = (first.keys + queue).size

    /** Whether the answer to the card in front is the one that sets when it comes up next. */
    val counts: Boolean get() = !practice && queue.firstOrNull() !in missed

    fun answered(grade: Grade): ReviewSession {
        val word = queue.firstOrNull() ?: return this
        val rest = queue.drop(1)
        val firsts = if (word in first) first else first + (word to grade)
        if (grade != Grade.FORGOT) return copy(queue = rest, turn = turn + 1, first = firsts)
        val at = minOf(LATER, rest.size)
        return copy(
            queue = rest.take(at) + word + rest.drop(at),
            missed = missed + word,
            turn = turn + 1,
            first = firsts,
        )
    }
}

/** A sitting of what is due at [now], or for [practice] of whatever would come up soonest. */
fun reviewSession(words: List<SavedWord>, now: Long, practice: Boolean = false): ReviewSession {
    val chosen = if (practice) words.filterNot { isPassage(it.word) }.sortedBy(::dueOn)
    else due(words, now)
    val sitting = chosen.take(MOST)
    return ReviewSession(
        sitting.map { it.word }, practice, boxes = sitting.associate { it.word to it.box }, id = now,
    )
}
