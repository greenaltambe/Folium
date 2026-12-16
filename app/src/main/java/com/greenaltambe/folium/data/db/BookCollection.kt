package com.greenaltambe.folium.data.db

import androidx.room3.Transaction
import androidx.room3.Upsert
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** A set of books the reader has put together under a name. */
@Entity
data class BookCollection(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
)

/** A book in a collection, by the file's hash so that it stays when the file moves. */
@Entity(primaryKeys = ["collectionId", "bookHash"])
data class CollectionBook(
    val collectionId: Long,
    val bookHash: String,
)

/** Favourites is always there and has no row of its own; made ones count from 1. */
const val FAVOURITES = 0L

@Dao
interface CollectionDao {
    @Query("SELECT * FROM BookCollection")
    fun observeAll(): Flow<List<BookCollection>>

    @Query("SELECT * FROM CollectionBook")
    fun observeMembers(): Flow<List<CollectionBook>>

    // what the reader does, which is noted for sync

    @Transaction
    suspend fun insert(collection: BookCollection): Long {
        note(Change(Change.COLLECTION, collectionOf(collection.name), System.currentTimeMillis()))
        return put(collection)
    }

    // to other devices the old name is gone and the new one made
    @Transaction
    suspend fun rename(id: Long, name: String) {
        val at = System.currentTimeMillis()
        nameOf(id)?.let { note(Change(Change.COLLECTION, collectionOf(it), at, gone = true)) }
        note(Change(Change.COLLECTION, collectionOf(name), at))
        retitle(id, name)
    }

    @Transaction
    suspend fun delete(id: Long) {
        nameOf(id)?.let {
            note(Change(Change.COLLECTION, collectionOf(it), System.currentTimeMillis(), gone = true))
        }
        drop(id)
    }

    @Transaction
    suspend fun add(members: List<CollectionBook>) {
        noteMembers(members.map { it.collectionId to it.bookHash }, gone = false)
        putMembers(members)
    }

    @Transaction
    suspend fun remove(id: Long, hashes: List<String>) {
        noteMembers(hashes.map { id to it }, gone = true)
        take(id, hashes)
    }

    @Transaction
    suspend fun noteMembers(members: List<Pair<Long, String>>, gone: Boolean) {
        val at = System.currentTimeMillis()
        members.forEach { (id, hash) ->
            val name = if (id == FAVOURITES) "" else nameOf(id) ?: return@forEach
            note(Change(Change.MEMBER, memberOf(name, hash), at, gone))
        }
    }

    // the same, unnoted

    @Insert
    suspend fun put(collection: BookCollection): Long

    @Query("UPDATE BookCollection SET name = :name WHERE id = :id")
    suspend fun retitle(id: Long, name: String)

    @Query("DELETE FROM BookCollection WHERE id = :id")
    suspend fun drop(id: Long)

    @Query("DELETE FROM CollectionBook WHERE collectionId = :id")
    suspend fun empty(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putMembers(members: List<CollectionBook>)

    @Query("DELETE FROM CollectionBook WHERE collectionId = :id AND bookHash IN (:hashes)")
    suspend fun take(id: Long, hashes: List<String>)

    @Query("SELECT name FROM BookCollection WHERE id = :id")
    suspend fun nameOf(id: Long): String?

    @Upsert
    suspend fun note(change: Change)
}
