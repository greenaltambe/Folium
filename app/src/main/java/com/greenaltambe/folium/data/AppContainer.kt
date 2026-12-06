package com.greenaltambe.folium.data

import android.content.Context
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.db.DefaultBookRepository
import com.greenaltambe.folium.data.db.DefaultScanDirectoryRepository
import com.greenaltambe.folium.data.db.FoliumDatabase
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import com.greenaltambe.folium.data.parser.BookMetadataParser
import com.greenaltambe.folium.data.parser.EpubMetadataParser
import java.io.File

class AppContainer(context: Context) {
    private val database by lazy { FoliumDatabase.getFoliumDatabase(context) }

    val bookRepository: BookRepository by lazy {
        DefaultBookRepository(database.bookDao())
    }

    val scanDirectoryRepository: ScanDirectoryRepository by lazy {
        DefaultScanDirectoryRepository(database.scanDirectoryDao(), context)
    }

    val epubMetadataParser : BookMetadataParser by lazy {
        EpubMetadataParser(contentResolver = context.contentResolver, coverPath = File(context.filesDir, "covers"))
    }
}