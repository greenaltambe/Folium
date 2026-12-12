package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomReaderThemeDao {
    @Query("SELECT * FROM reader_themes ORDER BY createdAt")
    fun observeAll(): Flow<List<CustomReaderTheme>>

    @Query("SELECT createdAt FROM reader_themes WHERE id = :id")
    suspend fun getCreatedAt(id: String): Long?

    // insert a new theme, or update an edited one
    @Upsert
    suspend fun upsert(theme: CustomReaderTheme)

    @Query("DELETE FROM reader_themes WHERE id = :id")
    suspend fun deleteById(id: String)
}
