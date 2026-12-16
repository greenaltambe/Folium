package com.greenaltambe.folium.data.db

import androidx.room3.Transaction
import androidx.room3.Upsert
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

    // what the reader does, which is noted for sync

    @Transaction
    suspend fun insert(bookmark: Bookmark) {
        revive(Change.BOOKMARK, placeOf(bookmark), System.currentTimeMillis())
        put(bookmark)
    }

    @Transaction
    suspend fun deleteById(id: Long) {
        byId(id)?.let {
            note(Change(Change.BOOKMARK, placeOf(it), System.currentTimeMillis(), gone = true))
        }
        remove(id)
    }

    // the same, unnoted

    @Insert
    suspend fun put(bookmark: Bookmark)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun remove(id: Long)

    @Query("SELECT * FROM bookmarks WHERE id = :id")
    suspend fun byId(id: Long): Bookmark?

    @Upsert
    suspend fun note(change: Change)

    @Query("UPDATE changes SET gone = 0, at = :at WHERE kind = :kind AND item = :item AND gone = 1")
    suspend fun revive(kind: String, item: String, at: Long)
}
