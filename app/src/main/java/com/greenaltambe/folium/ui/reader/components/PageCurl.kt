package com.greenaltambe.folium.ui.reader.components

import kotlin.math.sqrt
import kotlin.math.asin
import kotlin.math.hypot
import android.graphics.Path
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Mesh cells in the direction the page turns, where it bends, and across it. Both need to be
// fine: at a steep angle the fold runs through many rows, and coarse ones show as steps.
private const val ALONG = 80
private const val ACROSS = 120
private const val RADIUS = 0.09f // of the page's length: how tight the roll is
private const val GRAB_TILT = 0.22f // radians, from where the page was taken hold of
private const val MAX_TILT = 0.6f

/**
 * Draws a page rolled around a cylinder, like a leaf being turned in a book.
 *
 * The fold is a line across the page. What is before it lies flat, what is just past it wraps
 * around the cylinder, and the rest lies back over the page showing the paper's other side.
 * The page leaves towards the left, or upwards when [vertical].
 */
internal class PageCurl {
    private val points = (ALONG + 1) * (ACROSS + 1)
    private val vertices = FloatArray(points * 2)
    private val shades = IntArray(points)
    private val white = createBitmap(2, 2).apply { eraseColor(-1) } // tinted to draw the shading
    private val pagePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG) // no banding

    // the mirror image of the last page lifted from the top, or the left when turning upwards
    private var mirroredFrom: Bitmap? = null
    private var mirrored: Bitmap? = null

    private fun mirror(page: Bitmap, vertical: Boolean): Bitmap {
        if (mirroredFrom !== page) {
            val flip = Matrix().apply { setScale(if (vertical) -1f else 1f, if (vertical) 1f else -1f) }
            mirrored = Bitmap.createBitmap(page, 0, 0, page.width, page.height, flip, false)
            mirroredFrom = page
        }
        return mirrored!!
    }

    /**
     * @param turned 0 (flat) to 1 (gone)
     * @param grab where across the page it was touched, 0 to 1: that side lifts first
     * @param lean how far, in radians, the finger has since moved across: the fold follows it
     * @param paper the page's background colour, for its back
     */
    fun draw(
        canvas: android.graphics.Canvas,
        page: Bitmap,
        turned: Float,
        grab: Float,
        lean: Float,
        vertical: Boolean,
        paper: Int,
    ) {
        // the angle of the fold; it straightens as the page goes
        val tilt = (((grab - 0.5f) * 2 * GRAB_TILT + lean) * (1 - turned))
            .coerceIn(-MAX_TILT, MAX_TILT)

        // The mesh is painted row by row, so what is folded over only ends up on top when the
        // later rows are the raised ones: when the far side lifts first. For the near side,
        // draw its mirror image that way, and mirror the whole drawing back.
        if (tilt >= 0f) {
            drawRolled(canvas, page, turned, tilt, vertical, paper)
            return
        }
        canvas.save()
        if (vertical) canvas.scale(-1f, 1f, page.width / 2f, 0f)
        else canvas.scale(1f, -1f, 0f, page.height / 2f)
        drawRolled(canvas, mirror(page, vertical), turned, -tilt, vertical, paper)
        canvas.restore()
    }

    private fun drawRolled(
        canvas: android.graphics.Canvas,
        page: Bitmap,
        turned: Float,
        wanted: Float, // the fold's angle, 0 or more
        vertical: Boolean,
        paper: Int,
    ) {
        // u runs the way the page turns, v across it
        val length = (if (vertical) page.height else page.width).toFloat()
        val breadth = (if (vertical) page.width else page.height).toFloat()
        val radius = length * RADIUS
        // from just clear of the page to past its far edge
        val end = -(PI.toFloat() * radius)
        fun foldAt(sine: Float): Float {
            val start = length * sqrt(1 - sine * sine) + breadth * sine
            return start + (end - start) * turned
        }
        // the leaf is bound along its near edge: lean no further than leaves that edge down
        val asked = sin(wanted)
        val sine = min(asked, max(0f, foldAt(asked)) / breadth + 0.06f * (1 - turned))
        val cosine = sqrt(1 - sine * sine)
        val tilt = asin(sine)
        val fold = foldAt(sine)

        val dark = ColorUtils.calculateLuminance(paper) < 0.3
        // the mesh is laid out in the bitmap's own rows and columns, finer the way it bends
        val columns = if (vertical) ACROSS else ALONG
        val rows = if (vertical) ALONG else ACROSS
        // how far past the fold the two ends of the page's far edge are
        fun pastAtFarEdge(v: Float) = length * cosine + v * sine - fold
        val farEdge = min(pastAtFarEdge(0f), pastAtFarEdge(breadth))
        var i = 0
        for (row in 0..rows) {
            for (column in 0..columns) {
                val x = page.width * column / columns.toFloat()
                val y = page.height * row / rows.toFloat()
                val u = if (vertical) y else x
                val v = if (vertical) x else y

                val past = u * cosine + v * sine - fold // distance beyond the fold
                val angle = (past / radius).coerceIn(0f, PI.toFloat())
                val lands = when {
                    past <= 0f -> past
                    angle < PI.toFloat() -> radius * sin(angle)
                    else -> -(past - PI.toFloat() * radius)
                }
                val moved = past - lands
                val newU = u - moved * cosine
                val newV = v - moved * sine
                vertices[i * 2] = if (vertical) newV else newU
                vertices[i * 2 + 1] = if (vertical) newU else newV
                shades[i] = shade(past, angle, paper, dark)
                i++
            }
        }

        // The roll throws a shadow on the page it is uncovering. It gathers as the page lifts,
        // widening as the roll rises, and dies away before the page is gone.
        val cast = ease(turned / 0.1f) * ease((1 - turned) / 0.3f)
        if (cast > 0f) {
            // it starts a little under the page, so no sliver shows between the two
            rollShadow(
                canvas, vertical, breadth, cosine, sine, fold + radius * 0.94f,
                reach = radius * (0.7f + 0.9f * ease(turned / 0.35f)), strength = cast,
            )
        }
        // far cells come later in the mesh, so the folded-over part is drawn on top
        canvas.drawBitmapMesh(page, columns, rows, vertices, 0, null, 0, pagePaint)
        canvas.drawBitmapMesh(white, columns, rows, vertices, 0, shades, 0, shadePaint)

        // and once the whole far edge has folded over, it casts one on the page still flat,
        // fading in so that it does not pop up
        val over = ease((farEdge - PI.toFloat() * radius) / radius) * ease((1 - turned) / 0.2f)
        if (over > 0f) {
            val first = (if (vertical) rows * (columns + 1) else columns) * 2
            val last = (points - 1) * 2
            edgeShadow(
                canvas, vertical,
                vertices[first], vertices[first + 1], vertices[last], vertices[last + 1],
                reach = radius * 0.7f, strength = over,
            )
        }
    }

    // a tint over the page: nothing where flat, darker as it bends, paper colour on the back
    private fun shade(past: Float, angle: Float, paper: Int, dark: Boolean): Int {
        if (past <= 0f) return 0
        val bend = abs(sin(angle))
        val half = PI.toFloat() / 2
        if (angle < half) return ((bend * sqrt(bend) * 0.26f * 255).toInt() shl 24)

        // the back: the paper, with the print faintly showing through. A line of light along
        // the upper side of the roll is what makes it read as round.
        val light = ease(1 - abs(angle - PI.toFloat() * 0.74f) / (PI.toFloat() * 0.2f))
        var color = if (dark) ColorUtils.blendARGB(paper, -1, 0.07f + 0.08f * light) else paper
        val shadow = (0.055f + 0.2f * bend * bend) * (1 - 0.8f * light)
        color = ColorUtils.blendARGB(color, 0xFF000000.toInt(), shadow)
        return ColorUtils.setAlphaComponent(color, 232)
    }

    // 0 to 1, starting and ending gently
    private fun ease(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    // dark against the page, then a long soft tail, as a shadow really falls
    private fun falloff(x0: Float, y0: Float, x1: Float, y1: Float, strength: Int) = LinearGradient(
        x0, y0, x1, y1,
        intArrayOf(strength shl 24, (strength * 2 / 5) shl 24, (strength / 10) shl 24, 0),
        floatArrayOf(0f, 0.3f, 0.65f, 1f),
        Shader.TileMode.CLAMP,
    )

    // a band that fades away from a line running along the fold
    private fun rollShadow(
        canvas: android.graphics.Canvas,
        vertical: Boolean,
        breadth: Float,
        cosine: Float,
        sine: Float,
        line: Float, // distance of the line from the corner, along the fold's normal
        reach: Float,
        strength: Float, // 0 to 1
    ) {
        canvas.save()
        // turn the canvas so that u is x, then lean the band with the fold
        if (vertical) canvas.concat(Matrix().apply {
            setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f))
        })
        canvas.translate(line * cosine, line * sine)
        canvas.rotate(Math.toDegrees(kotlin.math.atan2(sine, cosine).toDouble()).toFloat())
        shadowPaint.shader = falloff(0f, 0f, reach, 0f, (0x66 * strength).toInt())
        canvas.drawRect(0f, -breadth, reach, breadth * 2, shadowPaint)
        canvas.restore()
    }

    // a band beside the straight line between two points, on the side the page came from
    private fun edgeShadow(
        canvas: android.graphics.Canvas,
        vertical: Boolean,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        reach: Float,
        strength: Float, // 0 to 1
    ) {
        val length = hypot(x1 - x0, y1 - y0)
        if (length == 0f) return
        var normalX = -(y1 - y0) / length
        var normalY = (x1 - x0) / length
        if ((if (vertical) normalY else normalX) > 0) {
            normalX = -normalX
            normalY = -normalY
        }
        val outX = normalX * reach
        val outY = normalY * reach
        shadowPaint.shader = falloff(x0, y0, x0 + outX, y0 + outY, (0x44 * strength).toInt())
        canvas.drawPath(
            Path().apply {
                moveTo(x0, y0)
                lineTo(x1, y1)
                lineTo(x1 + outX, y1 + outY)
                lineTo(x0 + outX, y0 + outY)
                close()
            },
            shadowPaint,
        )
    }
}
