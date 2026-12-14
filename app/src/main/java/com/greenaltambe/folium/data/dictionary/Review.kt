package com.greenaltambe.folium.data.dictionary

import com.greenaltambe.folium.data.db.SavedWord
import java.util.Calendar

// days until a word comes up again, by how many times running it has been known
private val DAYS = listOf(1, 3, 7, 16, 35, 90)

/** How a word was recalled. */
enum class Grade { FORGOT, HARD, KNEW }

/** The start of the day [days] after the one [time] falls in, where the phone is. */
internal fun dayAfter(time: Long, days: Int): Long = Calendar.getInstance().run {
    timeInMillis = time
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, days)
    timeInMillis
}

fun dueOn(word: SavedWord): Long =
    if (word.dueAt > 0) word.dueAt else dayAfter(word.createdAt, DAYS.first())

/** The words to go over now, the longest waiting first. Translated passages are left out. */
fun due(words: List<SavedWord>, now: Long): List<SavedWord> =
    words.filter { !isPassage(it.word) && dueOn(it) <= now }.sortedBy(::dueOn)

private fun boxAfter(word: SavedWord, grade: Grade) = when (grade) {
    Grade.FORGOT -> 0
    Grade.HARD -> word.box
    Grade.KNEW -> word.box + 1
}.coerceIn(DAYS.indices)

/** [word] after being recalled, or not, at [now]. */
fun answered(word: SavedWord, grade: Grade, now: Long): SavedWord {
    val box = boxAfter(word, grade)
    return word.copy(box = box, dueAt = dayAfter(now, DAYS[box]), reviewedAt = now)
}

/** How long a word answered so now would wait, in days. */
fun wait(word: SavedWord, grade: Grade): Int = DAYS[boxAfter(word, grade)]

/**
 * What to keep when [word] is looked up and [before] is already here: the newest place but the
 * first date, and, as it had to be asked for, forgotten. A second meaning for the same lookup
 * changes only that.
 */
fun lookedUpAgain(before: SavedWord, word: SavedWord): SavedWord =
    if (before.lookedAt == word.lookedAt) before.copy(meaning = word.meaning)
    else answered(word.copy(createdAt = before.createdAt), Grade.FORGOT, word.lookedAt)

/** How well a word is known, for showing. */
enum class Stage(val label: String) {
    NEW("New"), LEARNING("Learning"), STRONG("Strong"), MASTERED("Mastered")
}

fun stage(word: SavedWord): Stage = when {
    word.reviewedAt == 0L -> Stage.NEW
    word.box >= DAYS.lastIndex -> Stage.MASTERED
    word.box >= 3 -> Stage.STRONG
    else -> Stage.LEARNING
}

/** Days until the next word comes up after [now]; null when none is waiting. */
fun daysToNext(words: List<SavedWord>, now: Long): Int? {
    val next = words.filterNot { isPassage(it.word) }.map(::dueOn).filter { it > now }
        .minOrNull() ?: return null
    // rounded, as a day is now and then an hour out
    val day = 86_400_000L
    return ((dayAfter(next, 0) - dayAfter(now, 0) + day / 2) / day).toInt()
}
