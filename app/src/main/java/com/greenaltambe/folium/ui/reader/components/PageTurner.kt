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

/** Which page of the book a picture shows. [look] changes with anything that redraws the text. */
internal data class PageMark(val chapter: Int, val screen: Int, val screens: Int, val look: Int) {
    fun isJustBefore(next: PageMark) = look == next.look &&
            (chapter == next.chapter && screen == next.screen - 1 ||
                    chapter == next.chapter - 1 && screen == screens && next.screen == 1)
}

private const val BEND_LEAD = 0.1f // about a page's margin, as a share of the screen
private const val PAGES_KEPT = 3 // each is a screenful of memory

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
    private var millis = 0 // how long a whole turn takes
    private var held = false // a finger has it, so it cannot wait to be ready
    private var finishing = false // played to the end before the new page arrived
    private var fallingBack = false // and here, played back to the start before it did
    private var spare: Bitmap? = null // the screen, pictured ahead of a drag
    private var spareToken = 0
    // pages turned past, newest last, so going back need not wait to see them again
    private val passed = ArrayDeque<Pair<PageMark, Bitmap>>()
    private var coming: Pair<PageMark, Bitmap>? = null // and the page after this one
    var onFinished: () -> Unit = {} // a turn played to its end

    // a look at the pages either side, taken while the reader rests on this one
    private var peekCover: TurnView? = null // keeps this page on screen meanwhile
    private var peekPage: Bitmap? = null // this page's picture
    private var peekReturn: (() -> Unit)? = null // set while the WebView is away
    private var peekToken = 0
    private val peeking get() = peekPage != null
    private val handler = Handler(Looper.getMainLooper())

    /** True while a fallen back turn is putting the page back, when no new one may start. */
    val isReturning get() = returning
    val isBusy get() = step != 0

    /** Pictures the screen in case the touch just begun turns into a drag. */
    fun prepare(view: View) {
        forgetSpare()
        // the screen is already pictured, and copying it now could catch the other page
        if (peeking) {
            spare = peekPage
            return
        }
        if (isBusy) return // the page is about to change
        val current = spareToken
        copyScreen(view) { if (current == spareToken) spare = it }
    }

    /**
     * Pictures the pages either side of [here], so that a turn need not wait to show them. A
     * picture of this page is held over the screen while [webView] steps away and returns; [move]
     * does the stepping. A turn begun meanwhile cuts it short.
     */
    fun peek(webView: WebView, here: PageMark, paper: Int, move: (step: Int) -> Unit) {
        if (isBusy || peeking) return
        val sides = buildList {
            if (here.screen > 1 && passed.lastOrNull()?.first?.isJustBefore(here) != true) add(-1)
            if (here.screen < here.screens && coming?.first?.let(here::isJustBefore) != true) add(1)
        }
        if (sides.isEmpty()) return
        val current = ++peekToken
        copyScreen(webView) { page ->
            val activity = webView.context.activity()
            if (current != peekToken || isBusy || page == null || activity == null) return@copyScreen
            peekPage = page
            val cover = TurnView(
                activity, page, TurnAnimation.COVER, forward = true, vertical = false, paper, 0.5f
            )
            peekCover = cover
            cover.attach(activity)
            // never leave it up if the page does not answer
            handler.postDelayed({ if (current == peekToken) endPeek() }, 2_000)

            var away = 0 // pages from this one that the WebView is now

            // moves to [side] pages from this one, and runs [then] once that is on the screen
            fun goTo(side: Int, then: () -> Unit) {
                move(side - away)
                away = side
                peekReturn = if (side == 0) null else ({ move(-side) })
                webView.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        cover.afterFrames(3) { if (current == peekToken) then() }
                    }
                })
            }

            fun picture(from: Int) {
                val side = sides.getOrNull(from)
                if (side == null) {
                    goTo(0) { endPeek() }
                    return
                }
                goTo(side) {
                    copyScreen(webView) { seen ->
                        if (current != peekToken) return@copyScreen
                        if (seen != null) {
                            val at = here.copy(screen = here.screen + side)
                            if (side < 0) keep(at to seen) else coming = at to seen
                        }
                        picture(from + 1)
                    }
                }
            }
            cover.afterFrames(2) { if (current == peekToken) picture(0) }
        }
    }

    // puts the WebView back if it is away, and takes the cover down
    private fun endPeek() {
        peekToken++
        peekReturn?.invoke()
        peekReturn = null
        peekCover?.detach()
        peekCover = null
        peekPage = null
    }

    private fun keep(page: Pair<PageMark, Bitmap>) {
        passed.addLast(page)
        if (passed.size > PAGES_KEPT) passed.removeFirst()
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
        held: Boolean = false,
        here: PageMark? = null, // the page being left, if it is known for certain
    ) {
        // cutting a look back short leaves this page's picture to start from
        val ahead = peekPage ?: spare.takeIf { held && !isBusy }
        forgetSpare()
        finishNow()
        val before = passed.lastOrNull()
            ?.takeIf { step < 0 && here != null && it.first.isJustBefore(here) }
            ?.also { passed.removeLast() }?.second
        val after = coming?.takeIf { step > 0 && here?.isJustBefore(it.first) == true }?.second
        coming = null
        // with the other page already to hand there is nothing to wait for
        this.held = held || before != null || after != null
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
            if (page == null || activity == null) {
                // no picture, so just turn
                val wanted = release != false
                close()
                if (wanted) move(step)
                return@show
            }
            // the page being left is a neighbour of the one being turned to
            if (here != null) if (step > 0) keep(here to page) else coming = here to page
            val turn = TurnView(activity, page, style, step > 0, vertical, paper, grab)
            turn.newPage = before ?: after
            overlay = turn
            turn.followsAtOnce = this.held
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
            if (this.held) release?.let(::settle)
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
        endPeek()
        if (release != false && step != 0 && !moved) move(step)
        else if (release == false && moved && !returning) move(-step)
        close()
    }

    /** Ends the turn at once; the screen shows whatever page the WebView is on. */
    fun close() {
        endPeek()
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
    private val bend = PageBend()
    private val paint = Paint()
    private val shadow = Paint(Paint.DITHER_FLAG)

    override fun onDraw(canvas: Canvas) {
        if (!ready) {
            if (!followsAtOnce) {
                canvas.drawBitmap(oldPage, 0f, 0f, paint)
                return
            }
            // Where the screen underneath is to show the next page, it is left to be seen: it
            // changes within a frame or two, where blank paper would blink. Otherwise the other
            // page is drawn here, and there is only paper for it until it has been pictured
            // The page underneath is drawn too if it was pictured, so that nothing changes
            // there when the screen underneath catches up
            val under = newPage
            if (needsNewPage) canvas.drawColor(paper)
            else if (under != null) canvas.drawBitmap(under, 0f, 0f, paint)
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
