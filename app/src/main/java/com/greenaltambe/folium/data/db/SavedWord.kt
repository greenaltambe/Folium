package com.greenaltambe.folium.data.db

import androidx.room3.Transaction
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * A word looked up while reading, kept once however often it is asked: the book, sentence and
 * place are those of the last time.
 */
@Serializable
@Entity(tableName = "words")
data class SavedWord(
    @PrimaryKey
    val word: String, // or a passage that was translated
    val bookHash: String,
    val chapterIndex: Int,
    val chapterProgress: Double, // 0 to 1 within the chapter
    val sentence: String = "", // where it was met
    val meaning: String = "", // as a dictionary first gave it
    val createdAt: Long,
    val lookedAt: Long,
    // how review stands: how many times running it was known, when it comes up next (0 before
    // it has been set, which is the day after it was first looked up), and when last answered
    @ColumnInfo(defaultValue = "0")
    val box: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val dueAt: Long = 0,
    @ColumnInfo(defaultValue = "0")
    val reviewedAt: Long = 0,
    // when it was set aside from review; below nought, when it was brought back
    @ColumnInfo(defaultValue = "0")
    val asideAt: Long = 0,
)

@Dao
interface WordDao {
    @Query("SELECT * FROM words ORDER BY lookedAt DESC")
    fun observeAll(): Flow<List<SavedWord>>

    @Query("SELECT * FROM words")
    suspend fun getAll(): List<SavedWord>

    @Query("SELECT * FROM words WHERE word = :word")
    suspend fun get(word: String): SavedWord?

    // what the reader does, which is noted for sync

    @Transaction
    suspend fun upsert(word: SavedWord) {
        revive(Change.WORD, word.word, System.currentTimeMillis())
        put(word)
    }

    @Transaction
    suspend fun delete(word: String) {
        note(Change(Change.WORD, word, System.currentTimeMillis(), gone = true))
        remove(word)
    }

    // the same, unnoted

    @Upsert
    suspend fun put(word: SavedWord)

    @Query("DELETE FROM words WHERE word = :word")
    suspend fun remove(word: String)

    @Upsert
    suspend fun note(change: Change)

    @Query("UPDATE changes SET gone = 0, at = :at WHERE kind = :kind AND item = :item AND gone = 1")
    suspend fun revive(kind: String, item: String, at: Long)
}
