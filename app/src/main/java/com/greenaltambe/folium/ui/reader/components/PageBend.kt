package com.greenaltambe.folium.ui.reader.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader

private const val ROWS = 24

/**
 * A page curling off the next one, shaped as Play Books does it: it stays held at the spine while
 * the curl rises just in from there, and its free edge stays straight under the finger. Once the
 * curl has formed it stays where it is on the screen, and the page is drawn through it.
 */
internal class PageBend {
    private val columns = across[0].size - 1
    private val points = FloatArray((maxOf(columns, ROWS) + 1) * (minOf(columns, ROWS) + 1) * 2)
    private val places = FloatArray(columns + 1) // where each place along the page lands
    private val sizes = FloatArray(columns + 1) // and how tall it stands
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shadow = Paint(Paint.DITHER_FLAG)
    private val flip = Matrix()

    /** Draws [page] drawn off by [progress], 0 to 1; upwards if [vertical], else to the left. */
    fun draw(canvas: Canvas, page: Bitmap, progress: Float, vertical: Boolean, paper: Int) {
        if (progress <= 0f) {
            canvas.drawBitmap(page, 0f, 0f, paint)
            return
        }
        if (progress >= 1f) return
        val length = (if (vertical) page.height else page.width).toFloat()
        val breadth = (if (vertical) page.width else page.height).toFloat()
        shape(progress)

        // the mesh follows the bitmap's rows, whichever way the page is going
        val wide = if (vertical) ROWS else columns
        val tall = if (vertical) columns else ROWS
        var at = 0
        for (row in 0..tall) {
            for (column in 0..wide) {
                val along = if (vertical) row else column // along the turn
                val v = if (vertical) column.toFloat() / wide else row.toFloat() / tall
                val side = breadth / 2 + (v - 0.5f) * breadth * sizes[along]
                val place = places[along] * length
                points[at++] = if (vertical) side else place
                points[at++] = if (vertical) place else side
            }
        }

        drawShadow(canvas, places[columns] * length, breadth, progress, vertical, paper)
        canvas.drawBitmapMesh(page, wide, tall, points, 0, null, 0, paint)
    }

    // fills [places] and [sizes] for this far through the turn
    private fun shape(progress: Float) {
        val last = moments.lastIndex
        if (progress >= moments[last]) {
            // the curl stands still from here, and the page moves through it
            var from = 0
            for (i in 0..columns) {
                val place = across[last][i] - (progress - moments[last])
                places[i] = place
                while (from < columns - 1 && across[last][from + 1] < place) from++
                val t = ((place - across[last][from]) /
                        (across[last][from + 1] - across[last][from])).coerceIn(0f, 1f)
                sizes[i] = height[last][from] + (height[last][from + 1] - height[last][from]) * t
            }
            return
        }
        var next = 1
        while (moments[next] < progress) next++
        val t = (progress - moments[next - 1]) / (moments[next] - moments[next - 1])
        for (i in 0..columns) {
            places[i] = across[next - 1][i] + (across[next][i] - across[next - 1][i]) * t
            sizes[i] = height[next - 1][i] + (height[next][i] - height[next - 1][i]) * t
        }
    }

    // on the page beneath, past the free edge: a faint glow on dark paper, a shade on light
    private fun drawShadow(
        canvas: Canvas,
        edge: Float,
        breadth: Float,
        progress: Float,
        vertical: Boolean,
        paper: Int,
    ) {
        val dark = Color.luminance(paper) < 0.2f
        val tone = if (dark) 0xFFFFFF else 0x000000
        val strength = ((if (dark) 0x20 else 0x48) * (progress / 0.03f).coerceAtMost(1f)).toInt()
        val reach = (if (vertical) canvas.height else canvas.width) * 0.08f
        shadow.shader = LinearGradient(
            edge, 0f, edge + reach, 0f,
            (strength shl 24) or tone, tone, Shader.TileMode.CLAMP,
        )
        canvas.save()
        if (vertical) {
            // the same, with the two directions swapped over
            flip.setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f))
            canvas.concat(flip)
        }
        canvas.drawRect(edge, 0f, edge + reach, breadth, shadow)
        canvas.restore()
    }
}

/*
 * The shape of the page at moments through a turn, measured from a screen recording of Play Books
 * by following the text from where it lay at rest. Each row holds 37 places along the page, from
 * the spine to the free edge.
 */

/** How far through the turn each row was taken. */
private val moments = floatArrayOf(0.000f, 0.021f, 0.029f, 0.036f, 0.047f, 0.079f, 0.118f, 0.157f, 0.199f, 0.297f, 0.398f, 0.549f)

/** Where each place is on the screen, as a share of its width. */
private val across = arrayOf(
    floatArrayOf(
        0.000f, 0.028f, 0.056f, 0.083f, 0.111f, 0.139f, 0.167f, 0.194f, 0.222f,
        0.250f, 0.278f, 0.306f, 0.333f, 0.361f, 0.389f, 0.417f, 0.444f, 0.472f,
        0.500f, 0.528f, 0.556f, 0.583f, 0.611f, 0.639f, 0.667f, 0.694f, 0.722f,
        0.750f, 0.778f, 0.806f, 0.833f, 0.861f, 0.889f, 0.917f, 0.944f, 0.972f,
        1.000f,
    ),
    floatArrayOf(
        -0.006f, 0.020f, 0.046f, 0.072f, 0.098f, 0.124f, 0.152f, 0.179f, 0.207f,
        0.235f, 0.263f, 0.292f, 0.320f, 0.348f, 0.376f, 0.404f, 0.432f, 0.460f,
        0.487f, 0.515f, 0.543f, 0.570f, 0.598f, 0.626f, 0.653f, 0.681f, 0.708f,
        0.736f, 0.764f, 0.791f, 0.819f, 0.847f, 0.873f, 0.900f, 0.926f, 0.953f,
        0.979f,
    ),
    floatArrayOf(
        -0.010f, 0.015f, 0.041f, 0.066f, 0.091f, 0.116f, 0.143f, 0.170f, 0.199f,
        0.227f, 0.255f, 0.284f, 0.312f, 0.341f, 0.369f, 0.397f, 0.425f, 0.453f,
        0.480f, 0.508f, 0.535f, 0.563f, 0.591f, 0.618f, 0.646f, 0.673f, 0.701f,
        0.728f, 0.756f, 0.784f, 0.811f, 0.839f, 0.865f, 0.892f, 0.918f, 0.944f,
        0.971f,
    ),
    floatArrayOf(
        -0.013f, 0.011f, 0.035f, 0.059f, 0.084f, 0.108f, 0.135f, 0.162f, 0.190f,
        0.218f, 0.247f, 0.276f, 0.305f, 0.333f, 0.361f, 0.390f, 0.418f, 0.445f,
        0.473f, 0.501f, 0.528f, 0.556f, 0.583f, 0.611f, 0.638f, 0.666f, 0.693f,
        0.721f, 0.748f, 0.776f, 0.804f, 0.831f, 0.858f, 0.884f, 0.911f, 0.937f,
        0.964f,
    ),
    floatArrayOf(
        -0.018f, 0.005f, 0.028f, 0.050f, 0.073f, 0.095f, 0.122f, 0.149f, 0.177f,
        0.206f, 0.235f, 0.265f, 0.293f, 0.322f, 0.351f, 0.379f, 0.407f, 0.435f,
        0.463f, 0.490f, 0.518f, 0.545f, 0.573f, 0.600f, 0.627f, 0.655f, 0.682f,
        0.710f, 0.737f, 0.765f, 0.793f, 0.820f, 0.847f, 0.873f, 0.900f, 0.926f,
        0.953f,
    ),
    floatArrayOf(
        -0.019f, 0.000f, 0.019f, 0.038f, 0.056f, 0.075f, 0.098f, 0.122f, 0.149f,
        0.175f, 0.204f, 0.233f, 0.262f, 0.291f, 0.320f, 0.349f, 0.377f, 0.406f,
        0.434f, 0.461f, 0.489f, 0.516f, 0.544f, 0.571f, 0.598f, 0.626f, 0.653f,
        0.680f, 0.708f, 0.735f, 0.763f, 0.790f, 0.816f, 0.842f, 0.868f, 0.895f,
        0.921f,
    ),
    floatArrayOf(
        -0.019f, -0.005f, 0.009f, 0.022f, 0.036f, 0.050f, 0.069f, 0.088f, 0.112f,
        0.136f, 0.163f, 0.191f, 0.220f, 0.250f, 0.280f, 0.309f, 0.338f, 0.367f,
        0.395f, 0.423f, 0.451f, 0.479f, 0.506f, 0.534f, 0.561f, 0.588f, 0.615f,
        0.642f, 0.669f, 0.696f, 0.724f, 0.751f, 0.777f, 0.803f, 0.829f, 0.856f,
        0.882f,
    ),
    floatArrayOf(
        -0.030f, -0.019f, -0.008f, 0.003f, 0.015f, 0.026f, 0.040f, 0.056f, 0.077f,
        0.098f, 0.124f, 0.150f, 0.180f, 0.210f, 0.240f, 0.270f, 0.300f, 0.329f,
        0.358f, 0.386f, 0.414f, 0.442f, 0.470f, 0.497f, 0.524f, 0.551f, 0.578f,
        0.605f, 0.632f, 0.659f, 0.686f, 0.713f, 0.739f, 0.765f, 0.791f, 0.817f,
        0.843f,
    ),
    floatArrayOf(
        -0.074f, -0.060f, -0.047f, -0.033f, -0.020f, -0.006f, 0.007f, 0.021f, 0.038f,
        0.056f, 0.080f, 0.106f, 0.135f, 0.165f, 0.196f, 0.227f, 0.257f, 0.287f,
        0.316f, 0.345f, 0.373f, 0.402f, 0.429f, 0.457f, 0.484f, 0.511f, 0.538f,
        0.565f, 0.592f, 0.619f, 0.646f, 0.672f, 0.698f, 0.724f, 0.750f, 0.776f,
        0.801f,
    ),
    floatArrayOf(
        -0.358f, -0.327f, -0.296f, -0.265f, -0.234f, -0.204f, -0.173f, -0.142f, -0.111f,
        -0.080f, -0.049f, -0.019f, 0.012f, 0.043f, 0.076f, 0.108f, 0.140f, 0.173f,
        0.203f, 0.233f, 0.263f, 0.292f, 0.320f, 0.348f, 0.376f, 0.403f, 0.430f,
        0.457f, 0.484f, 0.511f, 0.538f, 0.565f, 0.593f, 0.620f, 0.648f, 0.675f,
        0.703f,
    ),
    floatArrayOf(
        -0.511f, -0.478f, -0.446f, -0.413f, -0.380f, -0.348f, -0.315f, -0.283f, -0.250f,
        -0.218f, -0.185f, -0.153f, -0.120f, -0.088f, -0.055f, -0.022f, 0.010f, 0.043f,
        0.075f, 0.107f, 0.139f, 0.171f, 0.201f, 0.232f, 0.262f, 0.292f, 0.320f,
        0.349f, 0.377f, 0.405f, 0.432f, 0.460f, 0.488f, 0.517f, 0.545f, 0.573f,
        0.602f,
    ),
    floatArrayOf(
        -0.710f, -0.677f, -0.644f, -0.610f, -0.577f, -0.544f, -0.510f, -0.477f, -0.444f,
        -0.411f, -0.377f, -0.344f, -0.311f, -0.278f, -0.244f, -0.211f, -0.178f, -0.145f,
        -0.111f, -0.078f, -0.045f, -0.011f, 0.022f, 0.055f, 0.088f, 0.122f, 0.153f,
        0.185f, 0.215f, 0.245f, 0.274f, 0.303f, 0.333f, 0.362f, 0.392f, 0.422f,
        0.451f,
    ),
)

/** How much taller than at rest the page stands there, about the middle of the screen. */
private val height = arrayOf(
    floatArrayOf(
        1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f,
    ),
    floatArrayOf(
        1.003f, 1.005f, 1.007f, 1.009f, 1.011f, 1.013f, 1.014f, 1.016f, 1.016f,
        1.016f, 1.016f, 1.015f, 1.014f, 1.013f, 1.012f, 1.011f, 1.010f, 1.009f,
        1.008f, 1.007f, 1.006f, 1.005f, 1.004f, 1.003f, 1.002f, 1.002f, 1.001f,
        1.001f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f,
    ),
    floatArrayOf(
        1.005f, 1.008f, 1.011f, 1.014f, 1.017f, 1.021f, 1.022f, 1.024f, 1.025f,
        1.025f, 1.024f, 1.023f, 1.022f, 1.021f, 1.019f, 1.017f, 1.016f, 1.014f,
        1.012f, 1.010f, 1.009f, 1.007f, 1.006f, 1.004f, 1.003f, 1.002f, 1.002f,
        1.001f, 1.001f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f,
    ),
    floatArrayOf(
        1.007f, 1.011f, 1.015f, 1.020f, 1.024f, 1.028f, 1.031f, 1.033f, 1.034f,
        1.034f, 1.033f, 1.032f, 1.030f, 1.028f, 1.026f, 1.024f, 1.021f, 1.019f,
        1.016f, 1.014f, 1.012f, 1.010f, 1.008f, 1.006f, 1.005f, 1.003f, 1.002f,
        1.001f, 1.001f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f,
    ),
    floatArrayOf(
        1.010f, 1.016f, 1.021f, 1.027f, 1.033f, 1.039f, 1.043f, 1.046f, 1.047f,
        1.048f, 1.046f, 1.045f, 1.042f, 1.039f, 1.036f, 1.033f, 1.030f, 1.026f,
        1.023f, 1.019f, 1.016f, 1.013f, 1.011f, 1.008f, 1.006f, 1.004f, 1.003f,
        1.002f, 1.001f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f, 1.000f,
        1.000f,
    ),
    floatArrayOf(
        1.009f, 1.016f, 1.023f, 1.030f, 1.037f, 1.044f, 1.049f, 1.054f, 1.056f,
        1.058f, 1.058f, 1.057f, 1.055f, 1.053f, 1.050f, 1.046f, 1.043f, 1.039f,
        1.035f, 1.031f, 1.028f, 1.024f, 1.021f, 1.018f, 1.016f, 1.013f, 1.011f,
        1.009f, 1.008f, 1.006f, 1.006f, 1.005f, 1.005f, 1.004f, 1.004f, 1.003f,
        1.003f,
    ),
    floatArrayOf(
        1.008f, 1.016f, 1.024f, 1.032f, 1.040f, 1.048f, 1.055f, 1.062f, 1.065f,
        1.069f, 1.071f, 1.072f, 1.071f, 1.070f, 1.067f, 1.064f, 1.060f, 1.056f,
        1.052f, 1.047f, 1.043f, 1.039f, 1.035f, 1.031f, 1.028f, 1.024f, 1.022f,
        1.019f, 1.017f, 1.015f, 1.013f, 1.012f, 1.011f, 1.010f, 1.009f, 1.008f,
        1.007f,
    ),
    floatArrayOf(
        1.007f, 1.016f, 1.025f, 1.034f, 1.043f, 1.051f, 1.060f, 1.069f, 1.075f,
        1.080f, 1.084f, 1.087f, 1.086f, 1.086f, 1.083f, 1.081f, 1.077f, 1.073f,
        1.067f, 1.062f, 1.057f, 1.053f, 1.048f, 1.044f, 1.040f, 1.035f, 1.032f,
        1.028f, 1.026f, 1.023f, 1.020f, 1.018f, 1.017f, 1.015f, 1.014f, 1.012f,
        1.011f,
    ),
    floatArrayOf(
        1.003f, 1.013f, 1.024f, 1.035f, 1.045f, 1.056f, 1.067f, 1.077f, 1.085f,
        1.092f, 1.098f, 1.103f, 1.104f, 1.104f, 1.102f, 1.099f, 1.095f, 1.091f,
        1.085f, 1.079f, 1.074f, 1.068f, 1.063f, 1.058f, 1.053f, 1.047f, 1.043f,
        1.039f, 1.035f, 1.031f, 1.028f, 1.025f, 1.023f, 1.021f, 1.019f, 1.017f,
        1.015f,
    ),
    floatArrayOf(
        1.119f, 1.122f, 1.124f, 1.127f, 1.130f, 1.133f, 1.135f, 1.138f, 1.141f,
        1.143f, 1.146f, 1.149f, 1.152f, 1.154f, 1.152f, 1.150f, 1.145f, 1.140f,
        1.133f, 1.125f, 1.118f, 1.110f, 1.102f, 1.095f, 1.087f, 1.080f, 1.073f,
        1.067f, 1.061f, 1.054f, 1.049f, 1.043f, 1.040f, 1.037f, 1.033f, 1.030f,
        1.027f,
    ),
    floatArrayOf(
        1.210f, 1.207f, 1.204f, 1.202f, 1.199f, 1.196f, 1.194f, 1.191f, 1.188f,
        1.185f, 1.183f, 1.180f, 1.177f, 1.175f, 1.172f, 1.169f, 1.167f, 1.164f,
        1.159f, 1.155f, 1.149f, 1.143f, 1.137f, 1.130f, 1.123f, 1.116f, 1.109f,
        1.101f, 1.094f, 1.087f, 1.080f, 1.073f, 1.067f, 1.061f, 1.056f, 1.050f,
        1.044f,
    ),
    floatArrayOf(
        1.294f, 1.289f, 1.284f, 1.279f, 1.274f, 1.269f, 1.264f, 1.259f, 1.254f,
        1.249f, 1.244f, 1.239f, 1.234f, 1.228f, 1.223f, 1.218f, 1.213f, 1.208f,
        1.203f, 1.198f, 1.193f, 1.188f, 1.183f, 1.178f, 1.172f, 1.166f, 1.159f,
        1.152f, 1.144f, 1.137f, 1.128f, 1.119f, 1.110f, 1.100f, 1.091f, 1.082f,
        1.072f,
    ),
)
