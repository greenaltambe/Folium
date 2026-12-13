package com.greenaltambe.folium.data.db

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    indices = [
        Index("directoryUri")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ScanDirectory::class,
            parentColumns = ["uri"],
            childColumns = ["directoryUri"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class Book(
    @PrimaryKey
    val uri: String,
    val mimeType: String? = null, // The file of book, it will be .epub for now TODO() add other formats later
    val title: String,
    val author: String? = null,
    val directoryUri: String,
    val coverPath: String? = null, // the cover will be saved in the app's directory path instead of using the cover from the epub
    val lastModified: Long,
    val sizeBytes: Long,
    // SHA-256 of the file, which progress, highlights and the rest are kept under
    val contentHash: String? = null,
    // what the file says of its series: "" for none, null when not yet read
    val series: String? = null,
    val seriesIndex: Double? = null,
    // and of the rest, in the same way: "" for none, null when not yet read
    val genres: String? = null, // one to a line
    val language: String? = null, // a tag, such as "en-GB"
    val publisher: String? = null,
    val year: Int? = null, // of publication
)