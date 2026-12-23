package me.spica27.spicamusic.addons.colorfulx.engine

import android.graphics.Bitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The blend of the shader, calculated on the CPU for one pixel. Same steps as the shader:
 * weight every color point by 1 / (bias + distance^power), blend in LAB, convert to sRGB.
 * (The noise jitter is left out: at this low resolution it would only add blotches.)
 */
internal object ColorfulXCpuBlend {
    /**
     * Fills [out] (w * h pixels, row by row) with straight (not premultiplied) ARGB values,
     * which is what [Bitmap.setPixels] expects.
     */
    fun render(
        frame: ColorfulXFrame,
        w: Int,
        h: Int,
        out: IntArray,
    ) {
        val aspect = h.toDouble() / w
        val rgb = DoubleArray(3)
        val count = frame.pointCount
        val bias = frame.bias.toDouble()
        val power = frame.power.toDouble()
        val fourth = power == 4.0
        for (y in 0 until h) {
            val v = (y + 0.5) / w
            for (x in 0 until w) {
                val u = (x + 0.5) / w
                out[y * w + x] = pixel(frame, count, u, v, aspect, bias, power, fourth, rgb)
            }
        }
    }

    /** One pixel at position ([u], [v]) in the shader's units (both divided by the width). */
    fun pixel(
        frame: ColorfulXFrame,
        count: Int,
        u: Double,
        v: Double,
        aspect: Double,
        bias: Double,
        power: Double,
        fourth: Boolean,
        rgb: DoubleArray,
    ): Int {
        if (count <= 0) return 0
        var total = 0.0
        var l = 0.0
        var a = 0.0
        var b = 0.0
        var alpha = 0.0
        for (i in 0 until count) {
            val dx = u - frame.points[i * 2]
            val dy = v - frame.points[i * 2 + 1] * aspect
            val d2 = dx * dx + dy * dy
            val d = if (fourth) d2 * d2 else Math.sqrt(d2).pow(power)
            val c = 1.0 / (bias + d)
            total += c
            l += frame.colors[i * 4] * c
            a += frame.colors[i * 4 + 1] * c
            b += frame.colors[i * 4 + 2] * c
            alpha += frame.colors[i * 4 + 3] * c
        }
        if (total <= 0.0) return 0
        ColorfulXColorSpace.labToSrgb(l / total, a / total, b / total, rgb)
        val al = (alpha / total).coerceIn(0.0, 1.0)
        return (to255(al) shl 24) or (to255(rgb[0]) shl 16) or (to255(rgb[1]) shl 8) or to255(rgb[2])
    }

    private fun to255(v: Double) = (v.coerceIn(0.0, 1.0) * 255.0 + 0.5).toInt()
}

/**
 * Fallback for Android 10-12, which have no AGSL shaders. Draws the gradient into a small
 * bitmap (about 64 pixels wide) and stretches it with smoothing. The gradient is very soft,
 * so the difference is hard to see.
 */
internal class ColorfulXCpuRenderer {
    private var bitmap: Bitmap? = null
    private var image: ImageBitmap? = null
    private var pixels = IntArray(0)

    fun draw(
        scope: DrawScope,
        frame: ColorfulXFrame,
    ) {
        with(scope) {
            if (size.width < 1f || size.height < 1f) return
            val w = TARGET_WIDTH
            val h = (w * size.height / size.width).roundToInt().coerceIn(1, MAX_HEIGHT)
            var bmp = bitmap
            if (bmp == null || bmp.width != w || bmp.height != h) {
                bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bitmap = bmp
                image = bmp.asImageBitmap()
                pixels = IntArray(w * h)
            }
            ColorfulXCpuBlend.render(frame, w, h, pixels)
            bmp.setPixels(pixels, 0, w, 0, 0, w, h)
            val img = image ?: return
            drawImage(
                image = img,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
    }

    private companion object {
        const val TARGET_WIDTH = 64
        const val MAX_HEIGHT = 256
    }
}
