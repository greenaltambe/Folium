package com.greenaltambe.folium.data.db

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

    @Insert
    suspend fun insert(collection: BookCollection): Long

    @Query("UPDATE BookCollection SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM BookCollection WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM CollectionBook WHERE collectionId = :id")
    suspend fun empty(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(members: List<CollectionBook>)

    @Query("DELETE FROM CollectionBook WHERE collectionId = :id AND bookHash IN (:hashes)")
    suspend fun remove(id: Long, hashes: List<String>)
}
