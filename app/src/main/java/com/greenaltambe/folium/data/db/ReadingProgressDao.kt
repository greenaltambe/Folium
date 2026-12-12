package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

@Dao
interface ReadingProgressDao {
    // saved position for a book, null if it was never opened
    @Query("SELECT * FROM ReadingProgress WHERE bookHash = :bookHash")
    suspend fun get(bookHash: String): ReadingProgress?

    // insert on first save, update after that
    @Upsert
    suspend fun upsert(progress: ReadingProgress)
}
