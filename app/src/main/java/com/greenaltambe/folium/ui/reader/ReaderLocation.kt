package com.greenaltambe.folium.ui.reader

data class ReaderLocation(
    val chapterIndex: Int,
    val chapterProgress: Double = 0.0,
    val atEnd: Boolean = false, // on the last screen of the chapter
)