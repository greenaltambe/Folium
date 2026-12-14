@file:Suppress("ktlint")

package com.greenaltambe.folium.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.animateColorAsState as movingColor
import androidx.compose.animation.togetherWith as movingTogether
import androidx.compose.animation.animateContentSize as movingSize
import androidx.compose.animation.Crossfade as movingCrossfade
import androidx.compose.animation.core.animateDpAsState as movingDp
import androidx.compose.animation.core.animateFloatAsState as movingFloat
import androidx.compose.animation.expandHorizontally as movingExpandAcross
import androidx.compose.animation.expandVertically as movingExpandDown
import androidx.compose.animation.fadeIn as movingFadeIn
import androidx.compose.animation.fadeOut as movingFadeOut
import androidx.compose.animation.scaleIn as movingScaleIn
import androidx.compose.animation.scaleOut as movingScaleOut
import androidx.compose.animation.shrinkHorizontally as movingShrinkAcross
import androidx.compose.animation.shrinkVertically as movingShrinkUp
import androidx.compose.animation.slideInHorizontally as movingInAcross
import androidx.compose.animation.slideInVertically as movingInDown
import androidx.compose.animation.slideOutHorizontally as movingOutAcross
import androidx.compose.animation.slideOutVertically as movingOutDown

/*
 * The app's extra movement, all of which can be switched off. These stand in for Compose's own
 * under the same names: a file that imports them follows the switch with nothing else to do.
 * Pages sliding, sheets and swiping use Compose's directly, and always move.
 */
object Motion {
    var extras by mutableStateOf(true)
}

private fun <T> unless(spec: AnimationSpec<T>): AnimationSpec<T> = if (Motion.extras) spec else snap()

@Composable
fun animateFloatAsState(
    targetValue: Float,
    animationSpec: AnimationSpec<Float> = spring(),
    label: String = "float",
): State<Float> = movingFloat(targetValue, unless(animationSpec), label = label)

@Composable
fun animateDpAsState(
    targetValue: Dp,
    animationSpec: AnimationSpec<Dp> = spring(visibilityThreshold = Dp.VisibilityThreshold),
    label: String = "dp",
): State<Dp> = movingDp(targetValue, unless(animationSpec), label = label)

@Composable
fun animateColorAsState(
    targetValue: Color,
    animationSpec: AnimationSpec<Color> = spring(),
    label: String = "color",
): State<Color> = movingColor(targetValue, unless(animationSpec), label = label)

@Composable
fun <T> Crossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    animationSpec: FiniteAnimationSpec<Float> = tween(),
    label: String = "crossfade",
    content: @Composable (T) -> Unit,
) = movingCrossfade(
    targetState, modifier, if (Motion.extras) animationSpec else snap(), label, content,
)

fun Modifier.animateContentSize(
    animationSpec: FiniteAnimationSpec<IntSize> =
        spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntSize.VisibilityThreshold),
): Modifier = if (Motion.extras) movingSize(animationSpec) else this

private val soft = spring<Float>(stiffness = Spring.StiffnessMediumLow)
private val slid = spring(
    stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold,
)
private val grown = spring(
    stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntSize.VisibilityThreshold,
)

private inline fun arriving(how: () -> EnterTransition) =
    if (Motion.extras) how() else EnterTransition.None

private inline fun leaving(how: () -> ExitTransition) =
    if (Motion.extras) how() else ExitTransition.None

fun fadeIn(animationSpec: FiniteAnimationSpec<Float> = soft, initialAlpha: Float = 0f) =
    arriving { movingFadeIn(animationSpec, initialAlpha) }

fun fadeOut(animationSpec: FiniteAnimationSpec<Float> = soft, targetAlpha: Float = 0f) =
    leaving { movingFadeOut(animationSpec, targetAlpha) }

fun scaleIn(
    animationSpec: FiniteAnimationSpec<Float> = soft,
    initialScale: Float = 0f,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
) = arriving { movingScaleIn(animationSpec, initialScale, transformOrigin) }

fun scaleOut(
    animationSpec: FiniteAnimationSpec<Float> = soft,
    targetScale: Float = 0f,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
) = leaving { movingScaleOut(animationSpec, targetScale, transformOrigin) }

fun slideInHorizontally(
    animationSpec: FiniteAnimationSpec<IntOffset> = slid,
    initialOffsetX: (Int) -> Int = { -it / 2 },
) = arriving { movingInAcross(animationSpec, initialOffsetX) }

fun slideOutHorizontally(
    animationSpec: FiniteAnimationSpec<IntOffset> = slid,
    targetOffsetX: (Int) -> Int = { -it / 2 },
) = leaving { movingOutAcross(animationSpec, targetOffsetX) }

fun slideInVertically(
    animationSpec: FiniteAnimationSpec<IntOffset> = slid,
    initialOffsetY: (Int) -> Int = { -it / 2 },
) = arriving { movingInDown(animationSpec, initialOffsetY) }

fun slideOutVertically(
    animationSpec: FiniteAnimationSpec<IntOffset> = slid,
    targetOffsetY: (Int) -> Int = { -it / 2 },
) = leaving { movingOutDown(animationSpec, targetOffsetY) }

fun expandHorizontally(
    animationSpec: FiniteAnimationSpec<IntSize> = grown,
    expandFrom: Alignment.Horizontal = Alignment.End,
) = arriving { movingExpandAcross(animationSpec, expandFrom) }

fun shrinkHorizontally(
    animationSpec: FiniteAnimationSpec<IntSize> = grown,
    shrinkTowards: Alignment.Horizontal = Alignment.End,
) = leaving { movingShrinkAcross(animationSpec, shrinkTowards) }

fun expandVertically(
    animationSpec: FiniteAnimationSpec<IntSize> = grown,
    expandFrom: Alignment.Vertical = Alignment.Bottom,
) = arriving { movingExpandDown(animationSpec, expandFrom) }

fun shrinkVertically(
    animationSpec: FiniteAnimationSpec<IntSize> = grown,
    shrinkTowards: Alignment.Vertical = Alignment.Bottom,
) = leaving { movingShrinkUp(animationSpec, shrinkTowards) }

// with nothing moving, the room a change takes is not grown into either
infix fun EnterTransition.togetherWith(exit: ExitTransition): ContentTransform =
    if (Motion.extras) this movingTogether exit
    else ContentTransform(this, exit, sizeTransform = null)
