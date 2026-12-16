package com.greenaltambe.folium.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

/**
 * The Room database for this app.
 * Contains a table for [Book], [ScanDirectory], [ReadingProgress], [CustomReaderTheme], [Bookmark] and [Highlight].
 */
@Database(entities = [Book::class, ScanDirectory::class, ReadingProgress::class, CustomReaderTheme::class, Bookmark::class, Highlight::class, BookState::class, BookCollection::class, CollectionBook::class, SavedWord::class, ReadingSession::class, ReviewLog::class, Change::class], version = 17, exportSchema = true)
abstract class FoliumDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun scanDirectoryDao(): ScanDirectoryDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun customReaderThemeDao(): CustomReaderThemeDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun bookStateDao(): BookStateDao
    abstract fun collectionDao(): CollectionDao
    abstract fun wordDao(): WordDao
    abstract fun readingSessionDao(): ReadingSessionDao
    abstract fun reviewLogDao(): ReviewLogDao
    abstract fun changeDao(): ChangeDao

    companion object {
        @Volatile // Volatile makes this variable visible to other threads
        private var INSTANCE: FoliumDatabase? = null // Instance of the database

        fun getFoliumDatabase(context: Context): FoliumDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context, FoliumDatabase::class.java, "folium_database"
                )
                    // real migrations keep user data; wiping is only the fallback for versions without one
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
                    .fallbackToDestructiveMigration()
                    .setDriver(BundledSQLiteDriver()).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}