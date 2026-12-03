package com.greenaltambe.folium.data.db

import android.content.Context
import android.util.Log
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.greenaltambe.folium.workers.DirectoryScannerWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Repository for scan directories.
 */
interface ScanDirectoryRepository {
    fun observeDirectories(): Flow<List<ScanDirectory>>
    suspend fun getDirectories(): List<ScanDirectory>
    suspend fun addDirectory(uri: String, displayName: String)
    suspend fun removeDirectory(directory: ScanDirectory)

    suspend fun scanDirectory(directory: ScanDirectory)
}

/**
 * Default implementation of [ScanDirectoryRepository].
 * @param scanDirectoryDao The DAO for scan directories. (Provided by the container)
 * @param context The application context.
 */
class DefaultScanDirectoryRepository(private val scanDirectoryDao: ScanDirectoryDao, context: Context): ScanDirectoryRepository {
    private val workManager = WorkManager.getInstance(context)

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

    override suspend fun scanDirectory(directory: ScanDirectory) {
        val request = OneTimeWorkRequestBuilder<DirectoryScannerWorker>().setInputData(
            workDataOf(DirectoryScannerWorker.KEY_URI to directory.uri)
        ).build()
        workManager.enqueue(request)

        val workInfo = workManager
            .getWorkInfoByIdFlow(request.id)
            .filterNotNull()
            .first {
                it.state.isFinished
            }

        if (workInfo.state == WorkInfo.State.SUCCEEDED) {
            val count = workInfo.outputData.getInt(DirectoryScannerWorker.KEY_BOOK_COUNT, 0)
            Log.d("SCAN", "Found $count books in ${directory.displayName}")
        } else {
            throw Exception("Directory scan failed: ${workInfo.state}")
        }
    }
}