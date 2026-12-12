package com.greenaltambe.folium.ui.reader

import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * This class handles the logic of how the gestures of pull are handled
 */
class EdgePullDetector(
    private val thresholdPx: Float,
    private val touchSlopPx: Float,
    private val onStateChanged: (EdgePullState) -> Unit,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit
) {
    var hasPreviousChapter = false
    var hasNextChapter = false

    private var startY = 0f
    private var lastY = 0f
    private var pullDistance = 0f

    private var startedAtTop = false
    private var startedAtBottom = false

    private var direction = PullDirection.NONE
    private var wasArmed = false
    private var cancelled = false

    fun onTouchEvent(view: View, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = event.y
                lastY = event.y

                startedAtTop = !view.canScrollVertically(-1) // checks whether it can scroll upwards
                startedAtBottom =
                    !view.canScrollVertically(1) // checks whether it can scroll downwards

                pullDistance = 0f
                direction = PullDirection.NONE
                wasArmed = false
                cancelled = false

                publishState()
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                cancelGesture()
            }

            MotionEvent.ACTION_MOVE -> {
                if (cancelled || event.pointerCount > 1) {
                    cancelGesture()
                    return
                }

                val dy = event.y - lastY
                lastY = event.y

                // Ignore tiny movements before the gesture becomes intentional.
                if (direction == PullDirection.NONE) {
                    if (abs(event.y - startY) < touchSlopPx) return

                    direction = when {
                        dy < 0f && startedAtBottom && hasNextChapter -> PullDirection.NEXT

                        dy > 0f && startedAtTop && hasPreviousChapter -> PullDirection.PREVIOUS

                        else -> PullDirection.NONE
                    }
                }

                pullDistance = when (direction) {
                    PullDirection.NEXT -> {
                        (pullDistance - dy).coerceAtLeast(0f)
                    }

                    PullDirection.PREVIOUS -> {
                        (pullDistance + dy).coerceAtLeast(0f)
                    }

                    PullDirection.NONE -> return
                }

                val progress = (pullDistance / thresholdPx).coerceIn(0f, 1f)
                val isArmed = progress >= 1f

                if (isArmed && !wasArmed) {
                    view.performHapticFeedback(
                        HapticFeedbackConstants.CLOCK_TICK
                    )
                }

                wasArmed = isArmed
                onStateChanged(
                    EdgePullState(
                        direction = direction, progress = progress, isArmed = isArmed
                    )
                )
            }

            MotionEvent.ACTION_UP -> {
                if (!cancelled && pullDistance >= thresholdPx) {
                    // Defer navigation until WebView finishes this touch event.
                    when (direction) {
                        PullDirection.PREVIOUS -> view.post(onPrevious)
                        PullDirection.NEXT -> view.post(onNext)
                        PullDirection.NONE -> Unit
                    }
                }

                reset()
            }

            MotionEvent.ACTION_CANCEL -> {
                cancelGesture()
            }
        }
    }

    private fun cancelGesture() {
        cancelled = true
        reset()
    }

    private fun reset() {
        pullDistance = 0f
        direction = PullDirection.NONE
        wasArmed = false
        onStateChanged(EdgePullState())
    }

    private fun publishState() {
        onStateChanged(EdgePullState())
    }
}
