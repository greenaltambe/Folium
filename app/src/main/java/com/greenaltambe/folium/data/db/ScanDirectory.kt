package com.greenaltambe.folium.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity
data class ScanDirectory(
    @PrimaryKey
    val uri: String,
    val displayName: String,
    val addedAt: Long,
)