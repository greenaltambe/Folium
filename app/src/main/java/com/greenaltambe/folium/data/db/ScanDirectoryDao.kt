package com.greenaltambe.folium.data.db

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDirectoryDao {
    @Query("SELECT * FROM ScanDirectory ORDER BY addedAt")
    fun observeAll(): Flow<List<ScanDirectory>>

    @Query("SELECT * FROM ScanDirectory")
    suspend fun getAll(): List<ScanDirectory>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(scanDirectory: ScanDirectory)

    @Delete
    suspend fun delete(scanDirectory: ScanDirectory)
}