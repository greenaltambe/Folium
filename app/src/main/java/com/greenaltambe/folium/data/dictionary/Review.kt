package com.greenaltambe.folium.data.dictionary

import com.greenaltambe.folium.data.db.ReviewLog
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

/** Whether [word] is one to go over: not a translated passage, nor set aside. */
fun isLearnt(word: SavedWord): Boolean = !isPassage(word.word) && word.asideAt <= 0

/** The words to go over now, the longest waiting first. Translated passages and words set aside are left out. */
fun due(words: List<SavedWord>, now: Long): List<SavedWord> =
    words.filter { isLearnt(it) && dueOn(it) <= now }.sortedBy(::dueOn)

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

/** [word] as though never gone over, so due at once. */
// the date is kept, below nought, so that an older backup does not undo this
fun restarted(word: SavedWord, now: Long): SavedWord =
    word.copy(box = 0, dueAt = 0, reviewedAt = -now)

/** [word] said at [now] to be known already: as far off as a word can be. */
fun known(word: SavedWord, now: Long): SavedWord =
    word.copy(box = DAYS.lastIndex, dueAt = dayAfter(now, DAYS.last()), reviewedAt = now)

/** [word] taken out of review at [now], or with [aside] false, put back. */
fun setAside(word: SavedWord, aside: Boolean, now: Long): SavedWord =
    word.copy(asideAt = if (aside) now else -now)

/** How long a word answered so now would wait, in days. */
fun wait(word: SavedWord, grade: Grade): Int = DAYS[boxAfter(word, grade)]

/**
 * What to keep when [word] is looked up and [before] is already here: the newest place but the
 * first date. Having had to ask for it, a word that has been reviewed goes down a step and comes
 * no later than it would have. A second meaning for the same lookup changes only that.
 */
fun lookedUpAgain(before: SavedWord, word: SavedWord): SavedWord {
    if (before.lookedAt == word.lookedAt) return before.copy(meaning = word.meaning)
    val moved = word.copy(
        createdAt = before.createdAt, box = before.box, dueAt = before.dueAt,
        reviewedAt = before.reviewedAt, asideAt = before.asideAt,
    )
    if (stage(before) == Stage.NEW) return moved
    val box = (before.box - 1).coerceAtLeast(0)
    return moved.copy(box = box, dueAt = minOf(dueOn(before), dayAfter(word.lookedAt, DAYS[box])))
}

/** How well a word is known, for showing. */
enum class Stage(val label: String) {
    NEW("New"), LEARNING("Learning"), STRONG("Strong"), MASTERED("Mastered")
}

fun stage(word: SavedWord): Stage = when {
    word.reviewedAt <= 0L -> Stage.NEW
    word.box >= DAYS.lastIndex -> Stage.MASTERED
    word.box >= 3 -> Stage.STRONG
    else -> Stage.LEARNING
}

/**
 * Days in a row, up to today, with a review among [times]. Yesterday's still stands until today
 * is over.
 */
fun streak(times: List<Long>, now: Long): Int {
    val days = times.mapTo(mutableSetOf()) { dayAfter(it, 0) }
    var day = dayAfter(now, 0)
    if (day !in days) day = dayAfter(day, -1)
    var many = 0
    while (day in days) {
        many++
        day = dayAfter(day, -1)
    }
    return many
}

private const val LATELY = 6 // answers looked at
private const val OFTEN = 3 // of them forgotten

/** The words forgotten again and again: [OFTEN] of their last [LATELY] answers in [log]. */
fun trickyWords(log: List<ReviewLog>): Set<String> = log.groupBy { it.word }
    .filterValues { answers ->
        answers.sortedBy { it.at }.takeLast(LATELY)
            .count { it.grade == Grade.FORGOT.ordinal } >= OFTEN
    }
    .keys

/** Days until the next word comes up after [now]; null when none is waiting. */
fun daysToNext(words: List<SavedWord>, now: Long): Int? {
    val next = words.filter(::isLearnt).map(::dueOn).filter { it > now }
        .minOrNull() ?: return null
    // rounded, as a day is now and then an hour out
    val day = 86_400_000L
    return ((dayAfter(next, 0) - dayAfter(now, 0) + day / 2) / day).toInt()
}
