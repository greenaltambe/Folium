package com.greenaltambe.folium.data

import com.greenaltambe.folium.ui.incoming.IncomingBooks
import com.greenaltambe.folium.data.moon.MoonImport
import com.greenaltambe.folium.data.db.ReadingSessionDao
import com.greenaltambe.folium.data.download.BookSaver
import com.greenaltambe.folium.data.db.ReviewLogDao
import com.greenaltambe.folium.data.db.WordDao
import com.greenaltambe.folium.data.backup.LibraryBackup
import com.greenaltambe.folium.data.dictionary.DictionaryRepository
import com.greenaltambe.folium.data.preferences.FontRepository
import com.greenaltambe.folium.data.db.HighlightDao
import com.greenaltambe.folium.data.db.BookmarkDao
import com.greenaltambe.folium.data.db.ReaderThemeRepository
import com.greenaltambe.folium.data.db.DefaultReaderThemeRepository
import android.content.Context
import androidx.datastore.dataStore
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.db.DefaultBookRepository
import com.greenaltambe.folium.data.db.DefaultReadingProgressRepository
import com.greenaltambe.folium.data.db.DefaultScanDirectoryRepository
import com.greenaltambe.folium.data.db.FoliumDatabase
import com.greenaltambe.folium.data.db.ReadingProgressRepository
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import com.greenaltambe.folium.data.parser.BookMetadataParser
import com.greenaltambe.folium.data.parser.EpubMetadataParser
import com.greenaltambe.folium.data.parser.EpubParser
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.data.preferences.readerDataStore
import com.greenaltambe.folium.data.sync.SyncSettings
import com.greenaltambe.folium.data.sync.Syncer
import com.greenaltambe.folium.data.sync.syncDataStore
import android.net.Uri
import com.greenaltambe.folium.data.sync.FolderStore
import java.io.File

class AppContainer(context: Context) {
    private val database by lazy { FoliumDatabase.getFoliumDatabase(context) }

    val bookRepository: BookRepository by lazy {
        DefaultBookRepository(database.bookDao(), database.bookStateDao(), database.collectionDao()) {
            isThere(context, it)
        }
    }

    val libraryFiles: LibraryFiles by lazy {
        LibraryFiles(context, bookRepository, scanDirectoryRepository)
    }

    val bookSaver: BookSaver by lazy {
        BookSaver(context, bookRepository, scanDirectoryRepository)
    }

    val incomingBooks: IncomingBooks by lazy {
        IncomingBooks(
            context, bookRepository, bookSaver, readerPreferencesRepository, epubMetadataParser,
        )
    }

    val libraryBackup: LibraryBackup by lazy {
        LibraryBackup(
            database.bookStateDao(), database.readingProgressDao(), database.bookmarkDao(),
            database.highlightDao(), database.collectionDao(), database.customReaderThemeDao(),
            readerPreferencesRepository, dictionaryRepository, fontRepository,
            database.wordDao(), database.readingSessionDao(), database.reviewLogDao(),
            database.changeDao(),
        )
    }

    val syncSettings: SyncSettings by lazy { SyncSettings(context.syncDataStore) }

    val syncer: Syncer by lazy { Syncer(syncSettings, libraryBackup, openFolder = { FolderStore(context, Uri.parse(it)) }) }

    val wordDao: WordDao by lazy {
        database.wordDao()
    }

    val readingSessionDao: ReadingSessionDao by lazy {
        database.readingSessionDao()
    }

    val moonImport: MoonImport by lazy {
        MoonImport(
            context, bookRepository, database.readingSessionDao(), database.readingProgressDao(),
            epubParser, database.highlightDao(),
        )
    }

    val readingRecord: ReadingRecord by lazy {
        ReadingRecord(database.wordDao(), database.readingSessionDao(), readerPreferencesRepository)
    }

    val reviewLogDao: ReviewLogDao by lazy {
        database.reviewLogDao()
    }

    val bookmarkDao: BookmarkDao by lazy {
        database.bookmarkDao()
    }

    val highlightDao: HighlightDao by lazy {
        database.highlightDao()
    }

    val readingProgressRepository: ReadingProgressRepository by lazy {
        DefaultReadingProgressRepository(
            database.readingProgressDao(), database.bookStateDao()
        )
    }

    val fontRepository: FontRepository by lazy {
        FontRepository(context)
    }

    val dictionaryRepository: DictionaryRepository by lazy {
        DictionaryRepository(context)
    }

    val readerThemeRepository: ReaderThemeRepository by lazy {
        DefaultReaderThemeRepository(database.customReaderThemeDao())
    }

    val scanDirectoryRepository: ScanDirectoryRepository by lazy {
        DefaultScanDirectoryRepository(database.scanDirectoryDao(), context)
    }

    val epubMetadataParser : BookMetadataParser by lazy {
        EpubMetadataParser(contentResolver = context.contentResolver, coverPath = File(context.filesDir, "covers"))
    }

    val epubParser: EpubParser by lazy {
        EpubParser(contentResolver = context.contentResolver)
    }

    val readerPreferencesRepository : ReaderPreferencesRepository by lazy {
        ReaderPreferencesRepository(dataStore = context.readerDataStore)
    }
}