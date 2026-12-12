package com.greenaltambe.folium.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

// 3 -> 4: adds the bookmarks table
val MIGRATION_3_4 = object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bookmarks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `bookHash` TEXT NOT NULL,
                `chapterIndex` INTEGER NOT NULL,
                `chapterProgress` REAL NOT NULL,
                `snippet` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

// 2 -> 3: adds the custom themes table and leaves all existing data (library, progress) alone
val MIGRATION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reader_themes` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `backgroundColor` INTEGER NOT NULL,
                `textColor` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}
