package com.greenaltambe.folium.data.db

import androidx.room3.Transaction
import androidx.room3.Upsert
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

    // what the reader does, which is noted for sync

    /** The new id. One put back after being removed counts as kept again. */
    @Transaction
    suspend fun insert(highlight: Highlight): Long {
        revive(Change.HIGHLIGHT, passageOf(highlight), System.currentTimeMillis())
        return put(highlight)
    }

    @Transaction
    suspend fun setColor(id: Long, color: Int) {
        paint(id, color)
        byId(id)?.let { note(Change(Change.HIGHLIGHT, passageOf(it), System.currentTimeMillis())) }
    }

    @Transaction
    suspend fun setNote(id: Long, note: String?) {
        write(id, note)
        byId(id)?.let { note(Change(Change.HIGHLIGHT, passageOf(it), System.currentTimeMillis())) }
    }

    @Transaction
    suspend fun deleteById(id: Long) {
        byId(id)?.let {
            note(Change(Change.HIGHLIGHT, passageOf(it), System.currentTimeMillis(), gone = true))
        }
        remove(id)
    }

    // the same, unnoted: for taking in what another device noted

    @Insert
    suspend fun put(highlight: Highlight): Long

    @Query("UPDATE highlights SET color = :color WHERE id = :id")
    suspend fun paint(id: Long, color: Int)

    @Query("UPDATE highlights SET note = :note WHERE id = :id")
    suspend fun write(id: Long, note: String?)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun remove(id: Long)

    @Query("SELECT * FROM highlights WHERE id = :id")
    suspend fun byId(id: Long): Highlight?

    @Upsert
    suspend fun note(change: Change)

    @Query("UPDATE changes SET gone = 0, at = :at WHERE kind = :kind AND item = :item AND gone = 1")
    suspend fun revive(kind: String, item: String, at: Long)
}
