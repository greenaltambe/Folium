package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.OverscrollEffect
import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.material3.MotionScheme
import com.greenaltambe.folium.ui.theme.SheetMotion
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * A sheet that slides up over the page, and can be dragged down by its top to close.
 * It always takes [heightFraction] of the screen, so its contents never make it jump.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReaderSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    heightFraction: Float,
    dim: Float = 0.32f,
    header: @Composable RowScope.() -> Unit, // sits beside the close button
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // stays true while the sheet slides away
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            if (shown) state.show() else shown = true
        } else if (shown) {
            state.hide()
            shown = false
        }
    }

    if (shown) {
        // the sheet itself glides; what is in it moves as the rest of the app does
        val motion = MaterialTheme.motionScheme
        SheetTheme(SheetMotion) {
            ModalBottomSheet(
                onDismissRequest = {
                    shown = false
                    onDismiss()
                },
                sheetState = state,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                scrimColor = Color.Black.copy(alpha = dim),
            ) {
                SheetTheme(motion) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(heightFraction),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 24.dp, end = 16.dp, bottom = 12.dp),
                        ) {
                            header()
                            // tonal, and its shape morphs while pressed (Material 3 Expressive)
                            FilledTonalIconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                                Icon(Ph.X, contentDescription = "Close")
                            }
                        }
                        // drags and left-over scrolling stop here, so only the handle and the
                        // title bar above move the sheet
                        val stretch = rememberOverscrollEffect()
                        val keep = remember(stretch) { KeepScrolls(stretch) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .overscroll(stretch)
                                .nestedScroll(keep)
                                .draggable(rememberDraggableState {}, Orientation.Vertical),
                        ) { content() }
                    }
                }
            }
        }
    }
}

/** The header of a sheet that only needs a name. */
@Composable
internal fun RowScope.SheetTitle(title: String, detail: String? = null) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.weight(1f),
    )
    if (detail != null) {
        Text(
            text = detail,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(end = 12.dp),
        )
    }
}

/**
 * Takes what a list could not scroll or fling any further, before it reaches the sheet, and spends
 * it on Android's stretch. A sheet handed it is dragged out of its place and sticks before settling.
 */
private class KeepScrolls(private val stretch: OverscrollEffect?) : NestedScrollConnection {
    // swiping back lets the stretch go before the list moves
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (stretch == null || !stretch.isInProgress) return Offset.Zero
        var left = available
        stretch.applyToScroll(available, source) { left = it; it }
        return available - left
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val over = Offset(0f, available.y)
        if (over.y != 0f) stretch?.applyToScroll(over, source) { Offset.Zero }
        return over
    }

    // also where a finger lifts, so the stretch is let go here
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val over = Velocity(0f, available.y)
        stretch?.applyToFling(over) { Velocity.Zero }
        return over
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SheetTheme(motion: MotionScheme, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        motionScheme = motion,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        content = content,
    )
}
