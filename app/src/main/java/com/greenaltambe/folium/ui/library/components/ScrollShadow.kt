package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow

/** Whether the page under the islands has left its top, so that they stand over something. */
val LocalScrolled = compositionLocalOf<MutableState<Boolean>> { mutableStateOf(true) }

/** Keeps [to] saying whether [state] is away from its top. */
@Composable
fun ReportScroll(state: ScrollableState, to: MutableState<Boolean> = LocalScrolled.current) {
    LaunchedEffect(state, to) {
        snapshotFlow { state.canScrollBackward }.collect { to.value = it }
    }
}
