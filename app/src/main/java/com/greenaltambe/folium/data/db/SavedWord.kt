package com.greenaltambe.folium.data.db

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
)

@Dao
interface WordDao {
    @Query("SELECT * FROM words ORDER BY lookedAt DESC")
    fun observeAll(): Flow<List<SavedWord>>

    @Query("SELECT * FROM words")
    suspend fun getAll(): List<SavedWord>

    @Query("SELECT * FROM words WHERE word = :word")
    suspend fun get(word: String): SavedWord?

    @Upsert
    suspend fun upsert(word: SavedWord)

    @Query("DELETE FROM words WHERE word = :word")
    suspend fun delete(word: String)
}
