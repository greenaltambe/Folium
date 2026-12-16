package com.greenaltambe.folium.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

// 10 -> 11: collections of the reader's own. Only new tables: nothing there is touched
val MIGRATION_10_11 = object : Migration(10, 11) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `BookCollection` " +
                    "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `CollectionBook` " +
                    "(`collectionId` INTEGER NOT NULL, `bookHash` TEXT NOT NULL, " +
                    "PRIMARY KEY(`collectionId`, `bookHash`))"
        )
    }
}

// 9 -> 10: what the reader can say of a book besides its status and series
val MIGRATION_9_10 = object : Migration(9, 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `BookState` ADD COLUMN `title` TEXT")
        connection.execSQL("ALTER TABLE `BookState` ADD COLUMN `author` TEXT")
        connection.execSQL("ALTER TABLE `BookState` ADD COLUMN `hidden` INTEGER NOT NULL DEFAULT 0")
    }
}

// 8 -> 9: nothing new to keep, but authors, series and genres are read better: forgetting the
// genres has every book read again
val MIGRATION_8_9 = object : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("UPDATE `Book` SET `genres` = NULL")
    }
}

// 7 -> 8: more of what the file says of itself
val MIGRATION_7_8 = object : Migration(7, 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
        listOf("genres", "language", "publisher").forEach {
            connection.execSQL("ALTER TABLE `Book` ADD COLUMN `$it` TEXT")
        }
        connection.execSQL("ALTER TABLE `Book` ADD COLUMN `year` INTEGER")
    }
}

// 6 -> 7: series, as the file has it and as the reader has it
val MIGRATION_6_7 = object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        listOf("Book", "BookState").forEach { table ->
            connection.execSQL("ALTER TABLE `$table` ADD COLUMN `series` TEXT")
            connection.execSQL("ALTER TABLE `$table` ADD COLUMN `seriesIndex` REAL")
        }
    }
}

// 5 -> 6: books get their hash, reading gets how far through, and a table for what is said of them
val MIGRATION_5_6 = object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `Book` ADD COLUMN `contentHash` TEXT")
        connection.execSQL("ALTER TABLE `ReadingProgress` ADD COLUMN `fraction` REAL")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `BookState` (
                `bookHash` TEXT NOT NULL,
                `addedAt` INTEGER NOT NULL,
                `status` TEXT,
                PRIMARY KEY(`bookHash`)
            )
            """.trimIndent()
        )
    }
}

// 4 -> 5: adds the highlights table
val MIGRATION_4_5 = object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `highlights` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `bookHash` TEXT NOT NULL,
                `chapterIndex` INTEGER NOT NULL,
                `start` INTEGER NOT NULL,
                `end` INTEGER NOT NULL,
                `text` TEXT NOT NULL,
                `color` INTEGER NOT NULL,
                `note` TEXT,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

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

// 11 -> 12: adds the words looked up and the reading sessions
val MIGRATION_11_12 = object : Migration(11, 12) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `words` (
                `word` TEXT NOT NULL,
                `bookHash` TEXT NOT NULL,
                `chapterIndex` INTEGER NOT NULL,
                `chapterProgress` REAL NOT NULL,
                `sentence` TEXT NOT NULL,
                `meaning` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `lookedAt` INTEGER NOT NULL,
                PRIMARY KEY(`word`)
            )
            """.trimIndent()
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reading_sessions` (
                `bookHash` TEXT NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `millis` INTEGER NOT NULL,
                `fromFraction` REAL,
                `toFraction` REAL,
                PRIMARY KEY(`bookHash`, `startedAt`)
            )
            """.trimIndent()
        )
    }
}

// 12 -> 13: adds where each word stands in review
val MIGRATION_12_13 = object : Migration(12, 13) {
    override suspend fun migrate(connection: SQLiteConnection) {
        listOf("box", "dueAt", "reviewedAt").forEach {
            connection.execSQL("ALTER TABLE `words` ADD COLUMN `$it` INTEGER NOT NULL DEFAULT 0")
        }
    }
}

// 13 -> 14: adds the record of answers given in review
val MIGRATION_14_15 = object : Migration(14, 15) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            ALTER TABLE `words` ADD COLUMN `asideAt` INTEGER NOT NULL DEFAULT 0
            """.trimIndent()
        )
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `review_log` (
                `word` TEXT NOT NULL,
                `at` INTEGER NOT NULL,
                `grade` INTEGER NOT NULL,
                PRIMARY KEY(`word`, `at`)
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `reading_sessions` ADD COLUMN `words` INTEGER")
        connection.execSQL("ALTER TABLE `reading_sessions` ADD COLUMN `pacedMillis` INTEGER")
    }
}

// 16 -> 17: when things were removed or changed, for sync. Only a new table
val MIGRATION_16_17 = object : Migration(16, 17) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `changes` (`kind` TEXT NOT NULL, `item` TEXT NOT NULL, " +
                    "`at` INTEGER NOT NULL, `gone` INTEGER NOT NULL, PRIMARY KEY(`kind`, `item`))"
        )
    }
}
