package com.greenaltambe.folium.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith

/*
 * How things move in the app, in one place: quick off the mark with a long, soft landing, and
 * always fading as they go. Leaving is quicker than arriving.
 */

/** Sets off fast and eases a long way into place. */
internal val Glide = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

internal const val ARRIVE = 420 // milliseconds
internal const val LEAVE = 260

/** One thing giving way to another beside it; [towards] is 1 going onward and -1 going back. */
internal fun fadeThrough(towards: Int): ContentTransform =
    (fadeIn(tween(300, delayMillis = 60)) +
            slideInHorizontally(tween(ARRIVE, easing = Glide)) { it / 8 * towards } +
            scaleIn(tween(ARRIVE, easing = Glide), initialScale = 0.97f)) togetherWith
            (fadeOut(tween(110)) +
                    slideOutHorizontally(tween(LEAVE, easing = Glide)) { -it / 12 * towards })

/** A bar coming in from an edge: [edge] is -1 for the top and 1 for the bottom. */
internal fun barEnter(edge: Int): EnterTransition =
    slideInVertically(tween(ARRIVE, easing = Glide)) { it / 2 * edge } + fadeIn(tween(240))

internal fun barExit(edge: Int): ExitTransition =
    slideOutVertically(tween(LEAVE, easing = Glide)) { it / 2 * edge } + fadeOut(tween(200))

/**
 * Sheets move on the same glide. Material sheets take their timing from the theme, so this is
 * given to them alone.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val SheetMotion: MotionScheme = object : MotionScheme by MotionScheme.standard() {
    // coming up
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = tween(ARRIVE, easing = Glide)

    // going away
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(LEAVE, easing = Glide)
}
