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
import androidx.core.view.doOnAttach
import com.greenaltambe.folium.data.preferences.TurnAnimation

private const val BEND_LEAD = 0.1f // about a page's margin, as a share of the screen
/**
 * One animated page turn over the whole screen, which can be dragged by a finger.
 *
 * A picture of the screen is put up in a window of its own, and the WebView moves to the next page
 * underneath it. Being a separate window, it is left out when the screen is copied again, so the
 * new page can be photographed while it is still covered.
 *
 * [begin] a turn, [drag] it, and [release] it to finish or to fall back. A tap does all but drag.
 * [prepare] captures the outgoing page on touch down. It follows the finger over opaque
 * paper until the destination frame has been submitted.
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
    private var phase = TurnPhase.CAPTURING_SOURCE
    private var animator: ValueAnimator? = null
    private var hurried = false // another turn is waiting for this one
    private var quick = false // this one was waited for, so it is kept short
    private var millis = 0 // how long a whole turn takes
    private var spare: Bitmap? = null // the screen, pictured ahead of a drag
    private var spareToken = 0
    var onFinished: () -> Unit = {} // a turn played to its end

    private val handler = Handler(Looper.getMainLooper())

    /** True while a fallen back turn is putting the page back, when no new one may start. */
    val isReturning get() = phase == TurnPhase.RETURNING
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
        lasting: Int? = null, // the reader's own choice of how long a turn takes
    ) {
        if (isBusy) return
        val ahead = spare
        forgetSpare()
        token++
        this.quick = quick
        millis = lasting ?: style.millis
        this.step = step
        this.move = move
        val current = token
        // never leave a picture up if a page does not arrive
        handler.postDelayed({ if (current == token) close() }, 8_000)

        val show = show@{ page: Bitmap? ->
            if (current != token) return@show
            val activity = view.context.activity()
            val turn = if (page != null && activity != null) {
                TurnView(activity, page, style, step > 0, vertical, paper, grab)
            } else null
            if (activity == null || turn == null || !turn.attach(activity)) {
                phase = TurnPhase.NO_SOURCE
                handleRelease()
                return@show
            }
            overlay = turn
            turn.lean = lean
            turn.progress = progress
            turn.doOnAttach {
                if (current == token) turn.afterDraw {
                    if (current == token) requestMove()
                }
            }
        }
        if (ahead != null) show(ahead) else copyScreen(view, show)
    }

    private fun requestMove() {
        phase = TurnPhase.MOVING
        move(step)
    }

    /** The WebView shows the page it was moved to (or, for a new chapter, has loaded it). */
    fun arrived(webView: WebView) {
        val expected = phase
        if (expected != TurnPhase.MOVING && !isReturning) return
        val current = token
        webView.postVisualStateCallback(current.toLong(), object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) {
                val turn = overlay
                if (current != token) return
                webView.afterDraw {
                    if (current != token || phase != expected) return@afterDraw
                    phase = TurnPhase.CAPTURING_DESTINATION
                    when {
                        expected == TurnPhase.RETURNING || turn == null -> complete()
                        release == false -> settle(false)
                        turn.needsNewPage -> copyScreen(webView) { page ->
                            if (current != token) return@copyScreen
                            when {
                                release == false -> settle(false)
                                page == null -> {
                                    // Hold the outgoing page until the gesture is decided.
                                    phase = TurnPhase.NO_DESTINATION
                                    handleRelease()
                                }
                                else -> {
                                    turn.newPage = page
                                    start(turn)
                                }
                            }
                        }
                        else -> start(turn)
                    }
                }
            }
        })
    }

    private fun start(turn: TurnView) {
        phase = TurnPhase.READY
        turn.reveal()
        if (release != null) handleRelease()
    }

    fun drag(progress: Float, lean: Float) {
        if (release != null) return
        this.progress = progress
        this.lean = lean
        overlay?.let {
            it.lean = lean
            it.progress = progress
        }
    }

    fun release(finish: Boolean) {
        if (step == 0 || release != null) return
        release = finish
        handleRelease()
    }

    private fun handleRelease() {
        when (phase.onRelease(release)) {
            TurnPhase.Action.WAIT -> Unit
            TurnPhase.Action.MOVE -> requestMove()
            TurnPhase.Action.SETTLE -> settle(release == true)
            TurnPhase.Action.RESTORE -> settle(false)
            TurnPhase.Action.COMPLETE -> complete()
        }
    }

    fun hurry() {
        hurried = true
        // already on its way: play the rest of it fast
        if (animator != null && release == true && !isReturning) settle(finish = true)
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
                quick -> minOf(220, millis)
                else -> millis
            }
            duration = (full * kotlin.math.abs(target - turn.progress)).toLong().coerceAtLeast(60)
            // from rest a page gathers speed and settles; let go on the way, it only settles
            interpolator = if (turn.progress < 0.02f) PathInterpolator(0.35f, 0f, 0.2f, 1f)
            else DecelerateInterpolator(1.4f)
            addUpdateListener { turn.progress = it.animatedValue as Float }
            doOnEnd {
                if (animator != it) return@doOnEnd // cut short by another turn
                if (finish) complete() else goBack()
            }
        }
        animator?.start()
    }

    // the finger went back: so does the WebView, still under the old picture
    private fun goBack() {
        phase = TurnPhase.RETURNING
        overlay?.progress = 0f
        move(-step)
    }

    private fun complete() {
        close()
        onFinished()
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
        phase = TurnPhase.CAPTURING_SOURCE
        forgetSpare()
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
    var newPage: Bitmap? = null
    private var reveal = 0f
    private val blank by lazy {
        createBitmap(oldPage.width, oldPage.height).apply { eraseColor(paper) }
    }

    fun reveal() {
        if (progress == 0f) {
            reveal = 1f
            invalidate()
            return
        }
        // Only the incoming ink fades in. The page geometry stays tied to the finger.
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 64L
            addUpdateListener {
                reveal = it.animatedValue as Float
                invalidate()
            }
            start()
        }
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
    private val blankCurl by lazy { PageCurl() }
    private val bend = PageBend()
    private val paint = Paint()
    private val shadow = Paint(Paint.DITHER_FLAG)

    override fun onDraw(canvas: Canvas) {
        if (progress <= 0f) {
            canvas.drawBitmap(oldPage, 0f, 0f, paint)
            return
        }
        if (needsNewPage) {
            canvas.drawColor(paper)
        } else if (reveal < 1f) {
            // Keep the live WebView completely hidden until its destination frame commits.
            canvas.drawColor(android.graphics.Color.argb(
                ((1f - reveal) * 255).toInt(),
                android.graphics.Color.red(paper), android.graphics.Color.green(paper),
                android.graphics.Color.blue(paper)
            ))
        }
        if (!forward && style != TurnAnimation.SLIDE && reveal < 1f) {
            drawPages(canvas, blank)
            if (reveal == 0f) return
            val layer = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(),
                (255 * reveal).toInt())
            drawPages(canvas, newPage)
            canvas.restoreToCount(layer)
        } else {
            drawPages(canvas, newPage)
        }
    }

    private fun drawPages(canvas: Canvas, incoming: Bitmap?) {
        val length = (if (vertical) height else width).toFloat()
        when (style) {
            TurnAnimation.CURL ->
                if (forward) {
                    curl.draw(canvas, oldPage, progress, grab, lean, vertical, paper)
                } else {
                    // the earlier page unrolls back over this one
                    canvas.drawBitmap(oldPage, 0f, 0f, paint)
                    if (incoming != null) {
                        val renderer = if (incoming === newPage) curl else blankCurl
                        renderer.draw(canvas, incoming, 1f - progress, grab, lean, vertical, paper)
                    }
                }

            TurnAnimation.BEND ->
                if (forward) {
                    bend.draw(canvas, oldPage, progress, vertical, paper)
                } else {
                    // the earlier page straightens out back over this one
                    canvas.drawBitmap(oldPage, 0f, 0f, paint)
                    // what comes in first is the page's blank margin, so it starts that far in,
                    // for its words to show as soon as the finger moves
                    val lead = BEND_LEAD * (progress / 0.03f).coerceAtMost(1f)
                    if (incoming != null) {
                        bend.draw(canvas, incoming, (1f - progress) * (1f - lead), vertical, paper)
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
                    paint.alpha = (255 * reveal).toInt()
                    drawShifted(canvas, incoming, -direction * (1f - progress) * length)
                    paint.alpha = 255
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
    fun attach(activity: Activity): Boolean {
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
        return runCatching { activity.windowManager.addView(this, params) }.isSuccess
    }

    fun detach() {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (isAttachedToWindow || parent != null) runCatching { manager.removeViewImmediate(this) }
    }

}

// A WebView visual-state callback promises content on the next draw. Wait for that
// frame to be submitted before copying the window or uncovering the WebView.
private fun View.afterDraw(action: () -> Unit) {
    val observer = viewTreeObserver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isHardwareAccelerated) {
        observer.registerFrameCommitCallback { post { action() } }
    } else {
        observer.addOnDrawListener(object : android.view.ViewTreeObserver.OnDrawListener {
            private var drawn = false
            override fun onDraw() {
                if (drawn) return
                drawn = true
                post {
                    if (observer.isAlive) observer.removeOnDrawListener(this)
                    postOnAnimation { action() }
                }
            }
        })
    }
    invalidate()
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
