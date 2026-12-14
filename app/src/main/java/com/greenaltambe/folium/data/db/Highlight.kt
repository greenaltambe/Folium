package com.greenaltambe.folium.data.db

import kotlinx.serialization.Serializable
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A highlighted passage. [start] and [end] are positions in the chapter's plain text (as the page
 * scripts build it), so a highlight survives changes of font, size and theme.
 */
@Serializable
@Entity(tableName = "highlights")
data class Highlight(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookHash: String,
    val chapterIndex: Int,
    val start: Int,
    val end: Int, // exclusive
    val text: String,
    val color: Int = 0, // for choosing colours later
    val note: String? = null, // for notes later
    val createdAt: Long,
)
