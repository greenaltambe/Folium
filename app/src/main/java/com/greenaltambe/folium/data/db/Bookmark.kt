package com.greenaltambe.folium.data.db

import kotlinx.serialization.Serializable
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A saved place in a book. Like reading progress it is keyed by the file's hash, so it survives
 * the file being moved or renamed.
 */
@Serializable
@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookHash: String,
    val chapterIndex: Int,
    val chapterProgress: Double, // 0 to 1 within the chapter
    val snippet: String, // the first words on screen, to tell bookmarks apart
    val createdAt: Long,
)
