package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * What is kept about a book apart from its file: when it arrived, and what the reader has said
 * of it. Like [ReadingProgress] it is user data keyed by [bookHash], so a scan never touches it.
 */
@Entity
data class BookState(
    @PrimaryKey
    val bookHash: String,
    val addedAt: Long,
    val status: String? = null, // a status chosen by hand; null works it out from the reading
)

@Dao
interface BookStateDao {
    @Query("SELECT * FROM BookState")
    fun observeAll(): Flow<List<BookState>>

    // only for books not seen before: the first date stays
    @Query("INSERT OR IGNORE INTO BookState (bookHash, addedAt) VALUES (:bookHash, :addedAt)")
    suspend fun add(bookHash: String, addedAt: Long)

    @Query("UPDATE BookState SET status = :status WHERE bookHash = :bookHash")
    suspend fun setStatus(bookHash: String, status: String?)

    // opening a book again undoes "unread" or "set aside", but not "finished"
    @Query("UPDATE BookState SET status = NULL WHERE bookHash = :bookHash AND status != 'FINISHED'")
    suspend fun read(bookHash: String)
}
