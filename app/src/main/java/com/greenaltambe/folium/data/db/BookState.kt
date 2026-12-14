package com.greenaltambe.folium.data.db

import kotlinx.serialization.Serializable
import androidx.room3.Update
import androidx.room3.ColumnInfo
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
@Serializable
@Entity
data class BookState(
    @PrimaryKey
    val bookHash: String,
    val addedAt: Long,
    val status: String? = null, // a status chosen by hand; null works it out from the reading
    // a series given by hand, over the file's: "" takes the book out of one
    val series: String? = null,
    val seriesIndex: Double? = null,
    // a title and author given by hand, over the file's
    val title: String? = null,
    val author: String? = null,
    @ColumnInfo(defaultValue = "0")
    val hidden: Boolean = false, // taken out of the library, its file left where it is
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

    @Query("UPDATE BookState SET series = :series, seriesIndex = :index WHERE bookHash = :bookHash")
    suspend fun setSeries(bookHash: String, series: String, index: Double?)

    @Query("UPDATE BookState SET series = NULL, seriesIndex = NULL WHERE bookHash = :bookHash")
    suspend fun resetSeries(bookHash: String)

    @Upsert
    suspend fun upsert(states: List<BookState>)

    @Update
    suspend fun update(states: List<BookState>)

    @Query("SELECT * FROM BookState WHERE bookHash = :bookHash")
    suspend fun get(bookHash: String): BookState?

    @Query("UPDATE BookState SET title = :title, author = :author WHERE bookHash = :bookHash")
    suspend fun setNames(bookHash: String, title: String?, author: String?)

    @Query("UPDATE BookState SET author = :author WHERE bookHash = :bookHash")
    suspend fun setAuthor(bookHash: String, author: String?)

    @Query("UPDATE BookState SET hidden = :hidden WHERE bookHash = :bookHash")
    suspend fun setHidden(bookHash: String, hidden: Boolean)

    // opening a book again undoes "unread" or "set aside", but not "finished"
    @Query("UPDATE BookState SET status = NULL WHERE bookHash = :bookHash AND status != 'FINISHED'")
    suspend fun read(bookHash: String)
}
