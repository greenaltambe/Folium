package com.greenaltambe.folium.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * A reading theme made by the user. Built-in themes live in code, not in this table.
 * Link colour is not stored: it is derived from these two.
 */
@Serializable
@Entity(tableName = "reader_themes")
data class CustomReaderTheme(
    @PrimaryKey
    val id: String, // a UUID, so it never clashes with the built-in "preset_..." ids
    val name: String,
    val backgroundColor: Int,
    val textColor: Int,
    val createdAt: Long, // keeps the list in the order the themes were made
)
