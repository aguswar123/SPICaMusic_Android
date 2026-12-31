// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from Coda's cover softening and modified in 2026.
package me.spica27.spicamusic.addons.artworkflow

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.os.Build
import android.util.Half
import androidx.annotation.RequiresApi
import java.nio.ShortBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val LONG_SIDE = 320
private const val SIGMA = 14f

/** Shrinks the cover to at most 320 px and blurs it, kept in half-float precision to avoid banding. */
@RequiresApi(Build.VERSION_CODES.O)
internal fun softenCover(source: Bitmap): Bitmap {
    val fit = min(1f, LONG_SIDE.toFloat() / max(source.width, source.height))
    val width = max(1, (source.width * fit).roundToInt())
    val height = max(1, (source.height * fit).roundToInt())
    val small = Bitmap.createScaledBitmap(source, width, height, true)
    val pixels = IntArray(width * height)
    small.getPixels(pixels, 0, width, 0, 0, width, height)

    val input = FloatArray(width * height * 3)
    for (i in pixels.indices) {
        val pixel = pixels[i]
        val alpha = (pixel ushr 24) / 255f
        input[i * 3] = ((pixel shr 16) and 0xFF) / 255f * alpha
        input[i * 3 + 1] = ((pixel shr 8) and 0xFF) / 255f * alpha
        input[i * 3 + 2] = (pixel and 0xFF) / 255f * alpha
    }

    val radius = (SIGMA * 3).toInt()
    val kernel = FloatArray(radius * 2 + 1) { exp(-((it - radius) * (it - radius)) / (2 * SIGMA * SIGMA)) }
    val total = kernel.sum()
    for (i in kernel.indices) kernel[i] /= total

    val middle = FloatArray(input.size)
    val output = FloatArray(input.size)
    blurPass(input, middle, width, height, kernel, horizontal = true)
    blurPass(middle, output, width, height, kernel, horizontal = false)

    val halves = ShortArray(width * height * 4)
    val one = Half.toHalf(1f)
    for (i in 0 until width * height) {
        for (channel in 0 until 3) halves[i * 4 + channel] = Half.toHalf(output[i * 3 + channel])
        halves[i * 4 + 3] = one
    }
    val result =
        Bitmap.createBitmap(width, height, Bitmap.Config.RGBA_F16, true, ColorSpace.get(ColorSpace.Named.SRGB))
    result.copyPixelsFromBuffer(ShortBuffer.wrap(halves))
    return result
}

/** One direction of a Gaussian blur; pixels outside the picture repeat the edge. */
private fun blurPass(
    from: FloatArray,
    to: FloatArray,
    width: Int,
    height: Int,
    kernel: FloatArray,
    horizontal: Boolean,
) {
    val radius = kernel.size / 2
    for (y in 0 until height) {
        for (x in 0 until width) {
            var r = 0f
            var g = 0f
            var b = 0f
            for (k in kernel.indices) {
                val offset = k - radius
                val sx = if (horizontal) (x + offset).coerceIn(0, width - 1) else x
                val sy = if (horizontal) y else (y + offset).coerceIn(0, height - 1)
                val at = (sy * width + sx) * 3
                val weight = kernel[k]
                r += from[at] * weight
                g += from[at + 1] * weight
                b += from[at + 2] * weight
            }
            val at = (y * width + x) * 3
            to[at] = r
            to[at + 1] = g
            to[at + 2] = b
        }
    }
}
