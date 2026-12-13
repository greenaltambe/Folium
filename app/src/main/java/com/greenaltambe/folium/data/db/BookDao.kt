package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM Book")
    fun getAll(): Flow<List<Book>>

    @Query("SELECT * FROM Book WHERE uri = :bookUri")
    suspend fun getBookByUri(bookUri: String): Book?

    @Insert
    suspend fun insert(book: Book)

    @Delete
    suspend fun delete(book: Book)

    @Upsert
    suspend fun upsert(book: Book)

    @Query("SELECT uri FROM Book WHERE directoryUri = :directoryUri")
    suspend fun getUrisForDirectory(directoryUri: String): List<String>

    @Query("SELECT * FROM Book WHERE directoryUri = :directoryUri")
    suspend fun getForDirectory(directoryUri: String): List<Book>

    @Query("UPDATE Book SET contentHash = :contentHash WHERE uri = :uri")
    suspend fun setHash(uri: String, contentHash: String)

    @Query(
        "UPDATE Book SET series = :series, seriesIndex = :index, genres = :genres, " +
            "language = :language, publisher = :publisher, year = :year, " +
            "author = COALESCE(:author, author) WHERE uri = :uri"
    )
    suspend fun setDetails(
        uri: String,
        series: String,
        index: Double?,
        genres: String,
        language: String,
        publisher: String,
        year: Int?,
        author: String?, // null keeps what there is
    )

    @Query("DELETE FROM Book WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)
}