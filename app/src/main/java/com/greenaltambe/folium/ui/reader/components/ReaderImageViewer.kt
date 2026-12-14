package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalButton
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.scaleIn
import com.greenaltambe.folium.ui.theme.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.ui.reader.BookPathHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_ZOOM = 6f

/**
 * A picture from the book, full screen: pinch or double tap to zoom, drag to move around.
 *
 * @param url the picture's address on the page
 * @param background the page colour, so drawings on a clear background stay visible
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReaderImageViewer(
    visible: Boolean,
    url: String?,
    bookSession: BookSession?, // only needed for a [url]
    background: Color,
    onDismiss: () -> Unit,
    onShowInBook: (() -> Unit)? = null, // for a picture opened from the list of them
    file: Any? = null, // shown instead of [url]: a cover, as a path or its bytes
) {
    if (visible) BackHandler(onBack = onDismiss)

    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.zIndex(2f),
        enter = fadeIn() + scaleIn(
            spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), initialScale = 0.92f
        ),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
    ) {
        // the same bytes the page was served
        val bytes by produceState<ByteArray?>(null, url) {
            value = withContext(Dispatchers.IO) {
                url?.substringAfter("/book/")
                    ?.let { bookSession?.let { session -> BookPathHandler(session).handle(it) } }
                    ?.data?.readBytes()
            }
        }
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val scope = rememberCoroutineScope()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                        // no further than the picture's own edges
                        val x = size.width * (scale - 1) / 2
                        val y = size.height * (scale - 1) / 2
                        val moved = offset + pan
                        offset = Offset(moved.x.coerceIn(-x, x), moved.y.coerceIn(-y, y))
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            val from = scale
                            val start = offset
                            val to = if (scale > 1f) 1f else 2.5f
                            scope.launch {
                                animate(0f, 1f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { t, _ ->
                                    scale = from + (to - from) * t
                                    offset = start * (1 - t)
                                }
                            }
                        }
                    )
                },
        ) {
            AsyncImage(
                model = file ?: bytes,
                contentDescription = "Picture from the book",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            if (onShowInBook != null) {
                FilledTonalButton(
                    onClick = onShowInBook,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                        .padding(16.dp),
                ) { Text("Show in book") }
            }
            FilledTonalIconButton(
                onClick = onDismiss,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(16.dp),
            ) {
                Icon(Ph.X, contentDescription = "Close picture")
            }
        }
    }
}
