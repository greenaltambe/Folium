package com.greenaltambe.folium.data.db

import kotlinx.coroutines.flow.Flow

interface ScanDirectoryRepository {
    fun observeDirectories(): Flow<List<ScanDirectory>>
    suspend fun getDirectories(): List<ScanDirectory>
    suspend fun addDirectory(uri: String, displayName: String)
    suspend fun removeDirectory(directory: ScanDirectory)
}

class DefaultScanDirectoryRepository(private val scanDirectoryDao: ScanDirectoryDao): ScanDirectoryRepository {
    override fun observeDirectories(): Flow<List<ScanDirectory>> = scanDirectoryDao.observeAll()
    override suspend fun getDirectories(): List<ScanDirectory> = scanDirectoryDao.getAll()
    override suspend fun addDirectory(uri: String, displayName: String) = scanDirectoryDao.insert(
        ScanDirectory(
            uri = uri,
            displayName = displayName,
            addedAt = System.currentTimeMillis()
        )
    )
    override suspend fun removeDirectory(directory: ScanDirectory) {
        scanDirectoryDao.delete(directory)
    }
}