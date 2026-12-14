package com.greenaltambe.folium.data.db

import kotlinx.serialization.Serializable
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * Where the user stopped reading a book.
 *
 * This is user data, so it deliberately has NO foreign key to [Book]: when the scanner deletes a
 * book row (file removed, folder unscanned), the progress stays. It is keyed by [bookHash], the
 * SHA-256 of the file bytes, so it matches again if the same file is re-imported or moved.
 */
@Serializable
@Entity
data class ReadingProgress(
    @PrimaryKey
    val bookHash: String,
    val chapterIndex: Int, // the chapter number
    val chapterProgress: Double, // the progress obtained via js
    val updatedAt: Long,
    val fraction: Double? = null, // how far through the whole book, when that was known
)
