package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HighlightDao {
    // in reading order
    @Query("SELECT * FROM highlights WHERE bookHash = :bookHash ORDER BY chapterIndex, start")
    fun observeForBook(bookHash: String): Flow<List<Highlight>>

    // every book's, in reading order
    @Query("SELECT * FROM highlights ORDER BY chapterIndex, start")
    fun observeAll(): Flow<List<Highlight>>

    @Query("SELECT * FROM highlights")
    suspend fun getAll(): List<Highlight>

    @Insert
    suspend fun insert(highlight: Highlight): Long // the new id

    @Query("UPDATE highlights SET color = :color WHERE id = :id")
    suspend fun setColor(id: Long, color: Int)

    @Query("UPDATE highlights SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String?)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteById(id: Long)
}
