package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

@Dao
interface ReadingProgressDao {
    @Query("SELECT * FROM ReadingProgress WHERE bookHash = :bookHash")
    suspend fun get(bookHash: String): ReadingProgress?

    @Upsert
    suspend fun upsert(progress: ReadingProgress)
}
