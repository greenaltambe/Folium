package com.greenaltambe.folium.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.scanner.DirectoryScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Worker to scan a directory for books.
 * @param context The application context.
 * @param params The worker parameters.
 */
class DirectoryScannerWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    companion object {
        const val KEY_URI = "folder_uri" // Input
        const val KEY_BOOK_COUNT = "book_count" // Output
        const val KEY_FAILED_COUNT = "failed_count" // Output

    }

    // withContext(Dispatchers.IO) switches to an IO-optimized thread pool
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val uri = inputData.getString(KEY_URI)
                ?: return@withContext Result.failure() // Return with failure if uri is null
            val scanResult =
                DirectoryScanner(applicationContext).scanDirectory(uri) // Scan the directory

            // with the books uri, parse the metadata, and set the book object in the repository
            val repository =
                (applicationContext as FoliumApplication).container.bookRepository // access the book repository from the application container
            repository.syncDirectory(
                uri, scanResult.books
            ) // Sync the books with the repository (database) // removes the deleted books as well

            // Here we are not returning all the books as list, because workers have a size limit on how much data can be sent
            Result.success(
                workDataOf(
                    KEY_BOOK_COUNT to scanResult.books.size, KEY_FAILED_COUNT to scanResult.failed
                )
            ) // return the count of books scanned
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SCAN", "Scan failed", e)
            Result.failure()
        }
    }
}