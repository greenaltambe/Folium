package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** One stretch of reading a book. */
@Serializable
@Entity(tableName = "reading_sessions", primaryKeys = ["bookHash", "startedAt"])
data class ReadingSession(
    val bookHash: String,
    val startedAt: Long,
    val millis: Long, // how long it was read for
    val fromFraction: Double? = null, // how far through the book, when that was known
    val toFraction: Double? = null,
    // the words passed at a pace that can only have been reading, and how long those took:
    // less than the whole, as leaps and lingering are left out. Null before this was kept
    val words: Int? = null,
    val pacedMillis: Long? = null,
)

@Dao
interface ReadingSessionDao {
    @Query("SELECT * FROM reading_sessions ORDER BY startedAt")
    suspend fun getAll(): List<ReadingSession>

    @Query("SELECT * FROM reading_sessions ORDER BY startedAt")
    fun observeAll(): Flow<List<ReadingSession>>

    @Query("DELETE FROM reading_sessions")
    suspend fun clear()

    @Query("DELETE FROM reading_sessions WHERE bookHash = :bookHash")
    suspend fun delete(bookHash: String)

    // for a day brought over from elsewhere, where the later telling is the fuller one
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(session: ReadingSession)

    // one already here stays as it is
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(session: ReadingSession)

    /** Many at once, as one write; those already here stay as they are. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAll(sessions: List<ReadingSession>)
}
