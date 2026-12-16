package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** One answer given in review, of those that set when a word comes up next. */
@Serializable
@Entity(tableName = "review_log", primaryKeys = ["word", "at"])
data class ReviewLog(
    val word: String,
    val at: Long,
    val grade: Int, // 0 forgot, 1 hard, 2 knew
)

@Dao
interface ReviewLogDao {
    @Query("SELECT * FROM review_log ORDER BY at")
    suspend fun getAll(): List<ReviewLog>

    @Query("SELECT * FROM review_log")
    fun observeAll(): Flow<List<ReviewLog>>

    // for an answer taken back
    @Query("DELETE FROM review_log WHERE word = :word AND at = :at")
    suspend fun delete(word: String, at: Long)

    // one already here stays as it is
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(entry: ReviewLog)

    /** Many at once, as one write; those already here stay as they are. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAll(entries: List<ReviewLog>)
}
