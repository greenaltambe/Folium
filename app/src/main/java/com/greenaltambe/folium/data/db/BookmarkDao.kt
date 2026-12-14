package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    // in reading order
    @Query("SELECT * FROM bookmarks WHERE bookHash = :bookHash ORDER BY chapterIndex, chapterProgress")
    fun observeForBook(bookHash: String): Flow<List<Bookmark>>

    // every book's, in reading order
    @Query("SELECT * FROM bookmarks ORDER BY chapterIndex, chapterProgress")
    fun observeAll(): Flow<List<Bookmark>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAll(): List<Bookmark>

    @Insert
    suspend fun insert(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
