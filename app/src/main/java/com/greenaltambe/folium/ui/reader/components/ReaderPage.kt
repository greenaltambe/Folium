package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.tween
import com.greenaltambe.folium.ui.theme.LEAVE
import com.greenaltambe.folium.ui.theme.Glide
import com.greenaltambe.folium.ui.theme.ARRIVE
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex

/**
 * A full page over the reader, with its own top bar. It slides in from the side; the back arrow
 * or the phone's Back button returns to the book.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
internal fun ReaderPage(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    // only composed while open, so it gets Back before the reader does
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        // above the reader's bars, wherever it is declared
        modifier = Modifier.zIndex(1f),
        enter = slideInHorizontally(tween(ARRIVE, easing = Glide)) { it } + fadeIn(tween(240)),
        exit = slideOutHorizontally(tween(LEAVE, easing = Glide)) { it } + fadeOut(tween(LEAVE)),
    ) {
        // a Surface also stops touches from reaching the page underneath
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        // the same button, in the same place, as on the reader's top bar
                        Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                            BouncyToolbarButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                onClick = onDismiss,
                            )
                        }
                    },
                    actions = actions,
                    // the status bar may be hidden by now: keep its room, so nothing jumps
                    windowInsets = WindowInsets.statusBarsIgnoringVisibility,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.ime)
                        ),
                    content = content,
                )
            }
        }
    }
}
