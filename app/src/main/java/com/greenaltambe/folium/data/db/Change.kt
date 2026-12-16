package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.serialization.Serializable

/**
 * When something was last removed or changed by hand, which the thing itself cannot say. Sync
 * goes by it: the later of two devices' actions wins.
 */
@Serializable
@Entity(tableName = "changes", primaryKeys = ["kind", "item"])
data class Change(
    val kind: String,
    val item: String, // which one, in words that mean the same on every device
    val at: Long,
    val gone: Boolean = false,
) {
    companion object {
        const val HIGHLIGHT = "highlight"
        const val BOOKMARK = "bookmark"
        const val WORD = "word"
        const val COLLECTION = "collection"
        const val MEMBER = "member"

        // what is said of a book, each on its own
        const val STATUS = "status"
        const val SERIES = "series"
        const val NAMES = "names"
        const val HIDDEN = "hidden"
    }
}

fun passageOf(it: Highlight) = "${it.bookHash}|${it.chapterIndex}|${it.start}|${it.end}"

fun placeOf(it: Bookmark) = "${it.bookHash}|${it.chapterIndex}|${it.chapterProgress}"

/** A collection is known by its name, its number meaning nothing elsewhere; favourites by none. */
fun collectionOf(name: String) = name.lowercase()

fun memberOf(name: String, bookHash: String) = "${collectionOf(name)}\n$bookHash"

@Dao
interface ChangeDao {
    @Query("SELECT * FROM changes")
    suspend fun getAll(): List<Change>

    @Upsert
    suspend fun upsert(changes: List<Change>)
}
