package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingProgressDao {
    // saved position for a book, null if it was never opened
    @Query("SELECT * FROM ReadingProgress WHERE bookHash = :bookHash")
    suspend fun get(bookHash: String): ReadingProgress?

    @Query("SELECT * FROM ReadingProgress")
    fun observeAll(): Flow<List<ReadingProgress>>

    @Query("DELETE FROM ReadingProgress WHERE bookHash = :bookHash")
    suspend fun delete(bookHash: String)

    // insert on first save, update after that
    @Upsert
    suspend fun upsert(progress: ReadingProgress)
}
