package com.greenaltambe.folium.data.parser

data class BookMetadataParserResult(
    val uri: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val cover: String? = null,
    val lastModified: Long,
    val sizeBytes: Long
)

interface BookMetadataParser {
    fun supports(mimeType: String?, fileName: String) : Boolean
    suspend fun parse(uri: String) : BookMetadataParserResult
}
