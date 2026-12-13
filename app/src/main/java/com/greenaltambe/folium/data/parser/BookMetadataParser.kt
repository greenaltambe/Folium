package com.greenaltambe.folium.data.parser

interface BookMetadataParser {
    fun supports(mimeType: String?, fileName: String) : Boolean
    suspend fun parse(uri: String) : BookMetadataParserResult
    suspend fun parseDetails(uri: String) : FileDetails
}

data class BookMetadataParserResult(
    val uri: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val cover: String? = null,
    val lastModified: Long,
    val sizeBytes: Long,
    val details: FileDetails = FileDetails(),
)
