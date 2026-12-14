package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.ime
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import com.greenaltambe.folium.ui.theme.fadeIn
import com.greenaltambe.folium.ui.theme.fadeOut
import com.greenaltambe.folium.ui.theme.scaleIn
import com.greenaltambe.folium.ui.theme.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * The card that pops out of a toolbar button, shared by the chapter list and the settings.
 * Tapping outside it, or pressing Back, closes it.
 *
 * @param originX where the card grows from, as a fraction of its width (under the button it belongs to)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderPopup(
    visible: Boolean,
    originX: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    // Dp.Unspecified lets long lists use all the height there is
    maxHeight: Dp = 520.dp,
    content: @Composable () -> Unit,
) {
    // only composed while open, so it is registered last and gets Back before the reader does
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // scrim: barely dims the page (so the card's shadow stays visible) and closes on tap
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.08f))
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            )
        }

        // grows out of the button using Compose's default spring
        val origin = TransformOrigin(pivotFractionX = originX, pivotFractionY = 1f)
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(initialScale = 0.92f, transformOrigin = origin) + fadeIn(tween(200)),
            exit = scaleOut(
                animationSpec = tween(180, easing = FastOutLinearInEasing),
                targetScale = 0.92f,
                transformOrigin = origin,
            ) + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // stays above the keyboard when one is open (for the chapter search)
                .windowInsetsPadding(
                    WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.ime)
                )
                // sits just above the toolbar (plus the shadow room below); the keyboard covers
                // the toolbar, so no room is kept for it then
                .padding(bottom = if (WindowInsets.isImeVisible) 0.dp else 84.dp)
                // never reach under the status bar or the top bar (64dp): the card shrinks instead
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 64.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    // the padding is room for the shadow, so it is not cut off while animating
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    // nearly the whole screen width, but not stretched out on tablets
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(28.dp),
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.6f),
                        spotColor = Color.Black.copy(alpha = 0.6f),
                    ),
                content = content,
            )
        }
    }
}
