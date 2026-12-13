package com.greenaltambe.folium.ui.reader.components

import android.view.animation.PathInterpolator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.PixelCopy
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.webkit.WebView
import androidx.core.animation.doOnEnd
import androidx.core.graphics.createBitmap
import com.greenaltambe.folium.data.preferences.TurnAnimation

/**
 * One animated page turn over the whole screen, which can be dragged by a finger.
 *
 * A picture of the screen is put up in a window of its own, and the WebView moves to the next page
 * underneath it. Being a separate window, it is left out when the screen is copied again, so the
 * new page can be photographed while it is still covered.
 *
 * [begin] a turn, [drag] it, and [release] it to finish or to fall back. A tap does all but drag.
 * A turn held by a finger follows it from the first moment, over blank paper until the other page
 * is ready; [prepare] as the finger lands so that even the first picture need not be waited for.
 * [hurry] a turn along when the next one is already waiting; [onFinished] then starts that one.
 */
internal class PageTurner {
    private var overlay: TurnView? = null
    private var move: (step: Int) -> Unit = {} // moves the WebView one page on or back
    private var step = 0
    private var token = 0 // tells a late callback that its turn is over
    private var progress = 0f // where the finger is, 0 to 1
    private var lean = 0f // and how far it has strayed across, as an angle
    private var release: Boolean? = null // the finger lifted: true to finish, false to fall back
    private var moved = false // the WebView has been told to move
    private var waiting = false // for the WebView to show the page it was moved to
    private var ready = false // both pages are there to be drawn
    private var returning = false // fallen back: moving the WebView to where it was
    private var animator: ValueAnimator? = null
    private var hurried = false // another turn is waiting for this one
    private var quick = false // this one was waited for, so it is kept short
    private var held = false // a finger has it, so it cannot wait to be ready
    private var finishing = false // played to the end before the new page arrived
    private var fallingBack = false // and here, played back to the start before it did
    private var spare: Bitmap? = null // the screen, pictured ahead of a drag
    private var spareToken = 0
    var onFinished: () -> Unit = {} // a turn played to its end
    private val handler = Handler(Looper.getMainLooper())

    /** True while a fallen back turn is putting the page back, when no new one may start. */
    val isReturning get() = returning
    val isBusy get() = step != 0

    /** Pictures the screen in case the touch just begun turns into a drag. */
    fun prepare(view: View) {
        forgetSpare()
        if (isBusy) return // the page is about to change
        val current = spareToken
        copyScreen(view) { if (current == spareToken) spare = it }
    }

    fun forgetSpare() {
        spareToken++
        spare = null
    }

    fun begin(
        view: View,
        step: Int,
        style: TurnAnimation,
        vertical: Boolean,
        paper: Int,
        grab: Float,
        move: (step: Int) -> Unit,
        quick: Boolean = false,
        held: Boolean = false,
    ) {
        val ahead = spare.takeIf { held && !isBusy }
        forgetSpare()
        finishNow()
        this.held = held
        this.quick = quick
        this.step = step
        this.move = move
        val current = token
        // never leave a picture up if a page does not arrive
        handler.postDelayed({ if (current == token) close() }, 8_000)

        val show = show@{ page: Bitmap? ->
            if (current != token) return@show
            val activity = view.context.activity()
            if (page == null || activity == null) {
                // no picture, so just turn
                val wanted = release != false
                close()
                if (wanted) move(step)
                return@show
            }
            val turn = TurnView(activity, page, style, step > 0, vertical, paper, grab)
            overlay = turn
            turn.followsAtOnce = held
            turn.lean = lean
            turn.progress = progress
            turn.attach(activity)
            // only move once the picture is really covering the page
            turn.afterFrames(2) {
                if (current != token) return@afterFrames
                waiting = true
                moved = true
                move(step)
            }
            // a flick may be over already
            if (held) release?.let(::settle)
        }
        if (ahead != null) show(ahead) else copyScreen(view, show)
    }

    /** The WebView shows the page it was moved to (or, for a new chapter, has loaded it). */
    fun arrived(webView: WebView) {
        if (!waiting) return
        val current = token
        webView.postVisualStateCallback(current.toLong(), object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) {
                val turn = overlay ?: return
                if (current != token) return
                // a few frames for it to reach the screen, and for the status bar to catch up
                turn.afterFrames(3) {
                    if (current != token || !waiting) return@afterFrames
                    waiting = false
                    if (returning) {
                        close()
                    } else if (fallingBack) {
                        goBack(turn)
                    } else if (finishing) {
                        close()
                        onFinished()
                    } else if (turn.needsNewPage) {
                        copyScreen(webView) { page ->
                            if (current != token) return@copyScreen
                            if (page == null) close() else {
                                turn.newPage = page
                                start(turn)
                            }
                        }
                    } else {
                        start(turn)
                    }
                }
            }
        })
    }

    private fun start(turn: TurnView) {
        ready = true
        turn.ready = true
        if (release != null && held) return // already playing out
        turn.lean = lean
        turn.progress = progress
        release?.let(::settle)
    }

    fun drag(progress: Float, lean: Float) {
        if (release != null) return
        this.progress = progress
        this.lean = lean
        overlay?.takeIf { ready || held && !returning }?.let {
            it.lean = lean
            it.progress = progress // draws
        }
    }

    fun release(finish: Boolean) {
        if (step == 0 || release != null) return
        release = finish
        if (ready || held) settle(finish)
    }

    fun hurry() {
        hurried = true
        // already on its way: play the rest of it fast
        if (animator != null && release == true && !returning) settle(finish = true)
    }

    private fun settle(finish: Boolean) {
        val turn = overlay ?: return
        val target = if (finish) 1f else 0f
        animator?.let {
            animator = null // so that cancelling it does not count as its end
            it.cancel()
        }
        animator = ValueAnimator.ofFloat(turn.progress, target).apply {
            val full = when {
                hurried -> 110
                quick -> 220
                turn.style == TurnAnimation.CURL -> 380
                else -> 230
            }
            duration = (full * kotlin.math.abs(target - turn.progress)).toLong().coerceAtLeast(60)
            // from rest a page gathers speed and settles; let go on the way, it only settles
            interpolator = if (turn.progress < 0.02f) PathInterpolator(0.35f, 0f, 0.2f, 1f)
            else DecelerateInterpolator(1.4f)
            addUpdateListener { turn.progress = it.animatedValue as Float }
            doOnEnd {
                if (animator != it) return@doOnEnd // cut short by another turn
                when {
                    // closing now would show the old page again
                    finish && (waiting || !moved) && held -> finishing = true
                    finish -> {
                        close()
                        onFinished()
                    }
                    !moved -> close() // nothing has happened underneath
                    waiting -> fallingBack = true // the page must arrive before it can go back
                    else -> goBack(turn)
                }
            }
            start()
        }
    }

    // the finger went back: so does the WebView, still under the old picture
    private fun goBack(turn: TurnView) {
        fallingBack = false
        returning = true
        ready = false
        turn.ready = false
        waiting = true
        move(-step)
    }

    /** Drops the animation of a turn under way, leaving the WebView where the turn was headed. */
    fun finishNow() {
        if (release != false && step != 0 && !moved) move(step)
        else if (release == false && moved && !returning) move(-step)
        close()
    }

    /** Ends the turn at once; the screen shows whatever page the WebView is on. */
    fun close() {
        token++
        val running = animator
        animator = null
        running?.cancel()
        handler.removeCallbacksAndMessages(null)
        overlay?.detach()
        overlay = null
        step = 0
        hurried = false
        quick = false
        progress = 0f
        lean = 0f
        release = null
        moved = false
        waiting = false
        ready = false
        returning = false
        held = false
        finishing = false
        fallingBack = false
    }
}

// Draws the two pages at their places for how far the turn has got
private class TurnView(
    context: Context,
    private val oldPage: Bitmap,
    val style: TurnAnimation,
    private val forward: Boolean,
    private val vertical: Boolean,
    private val paper: Int,
    private val grab: Float,
) : View(context) {
    var followsAtOnce = false // moves before the other page is there
    private var blank: Bitmap? = null
    var newPage: Bitmap? = null
    var ready = false
        set(value) {
            field = value
            invalidate()
        }
    var lean = 0f
    var progress = 0f
        set(value) {
            field = value
            invalidate()
        }

    // going on with Cover or Curl, the screen underneath already is the new page
    val needsNewPage = !forward || style == TurnAnimation.SLIDE

    private val curl = PageCurl()
    private val paint = Paint()
    private val shadow = Paint(Paint.DITHER_FLAG)

    override fun onDraw(canvas: Canvas) {
        if (!ready) {
            if (!followsAtOnce) {
                canvas.drawBitmap(oldPage, 0f, 0f, paint)
                return
            }
            canvas.drawColor(paper) // what is under the page until the next one is there
        }
        val length = (if (vertical) height else width).toFloat()
        // going back with Cover or Curl, a blank page comes in until the real one can
        val incoming = newPage ?: if (ready || forward || style == TurnAnimation.SLIDE) null
        else blank ?: createBitmap(oldPage.width, oldPage.height)
            .also { it.eraseColor(paper); blank = it }
        when (style) {
            TurnAnimation.CURL ->
                if (forward) {
                    curl.draw(canvas, oldPage, progress, grab, lean, vertical, paper)
                } else {
                    // the earlier page unrolls back over this one
                    canvas.drawBitmap(oldPage, 0f, 0f, paint)
                    if (incoming != null) {
                        curl.draw(canvas, incoming, 1f - progress, grab, lean, vertical, paper)
                    }
                }

            TurnAnimation.COVER ->
                if (forward) {
                    drawShifted(canvas, oldPage, -progress * length)
                    drawShadow(canvas, (1f - progress) * length)
                } else {
                    canvas.drawBitmap(oldPage, 0f, 0f, paint)
                    if (incoming != null) drawShifted(canvas, incoming, -(1f - progress) * length)
                    drawShadow(canvas, progress * length)
                }

            else -> {
                val direction = if (forward) -1f else 1f
                drawShifted(canvas, oldPage, direction * progress * length)
                if (incoming != null) {
                    drawShifted(canvas, incoming, -direction * (1f - progress) * length)
                }
            }
        }
    }

    private fun drawShifted(canvas: Canvas, page: Bitmap, by: Float) {
        canvas.drawBitmap(page, if (vertical) 0f else by, if (vertical) by else 0f, paint)
    }

    // cast past the edge of the page that is moving, onto the one beneath
    private fun drawShadow(canvas: Canvas, edge: Float) {
        val strength = (progress / 0.12f).coerceAtMost(1f) * ((1 - progress) / 0.3f).coerceAtMost(1f)
        if (strength <= 0f) return
        val reach = 32 * resources.displayMetrics.density
        val dark = (0x70 * strength).toInt()
        val colors = intArrayOf(dark shl 24, (dark * 2 / 5) shl 24, 0)
        val stops = floatArrayOf(0f, 0.35f, 1f)
        shadow.shader = if (vertical) {
            LinearGradient(0f, edge, 0f, edge + reach, colors, stops, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(edge, 0f, edge + reach, 0f, colors, stops, Shader.TileMode.CLAMP)
        }
        if (vertical) canvas.drawRect(0f, edge, width.toFloat(), edge + reach, shadow)
        else canvas.drawRect(edge, 0f, edge + reach, height.toFloat(), shadow)
    }

    // its own window, exactly over the activity's, which passes every touch through
    fun attach(activity: Activity) {
        val decor = activity.window.decorView
        val params = WindowManager.LayoutParams(
            decor.width,
            decor.height,
            WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.TOP or Gravity.LEFT
        params.token = decor.windowToken
        params.windowAnimations = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        runCatching { activity.windowManager.addView(this, params) }
    }

    fun detach() {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (isAttachedToWindow || parent != null) runCatching { manager.removeViewImmediate(this) }
    }

    fun afterFrames(count: Int, action: () -> Unit) {
        if (count == 0) action() else postOnAnimation { afterFrames(count - 1, action) }
    }
}

// What the activity's window shows, or null if it cannot be copied (before Android 8)
private fun copyScreen(view: View, onDone: (Bitmap?) -> Unit) {
    val window = view.context.activity()?.window
    val decor = window?.decorView
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || decor == null ||
        decor.width <= 0 || decor.height <= 0
    ) {
        onDone(null)
        return
    }
    val bitmap = createBitmap(decor.width, decor.height)
    runCatching {
        PixelCopy.request(window, bitmap, { result ->
            onDone(bitmap.takeIf { result == PixelCopy.SUCCESS })
        }, Handler(Looper.getMainLooper()))
    }.onFailure { onDone(null) }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
