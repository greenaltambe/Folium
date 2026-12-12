package com.greenaltambe.folium.ui.reader

enum class PullDirection {
    NONE,
    PREVIOUS,
    NEXT
}

data class EdgePullState(
    val direction: PullDirection = PullDirection.NONE,
    val progress: Float = 0f,
    val isArmed: Boolean = false
)