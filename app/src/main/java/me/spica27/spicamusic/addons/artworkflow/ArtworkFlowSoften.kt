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
import kotlin.math.pow
import kotlin.math.roundToInt

private const val LONG_SIDE = 320
private const val SIGMA = 14f

/** Shrinks the cover to at most 320 px and blurs it, kept in half-float precision to avoid banding. */
@RequiresApi(Build.VERSION_CODES.O)
internal fun softenCover(source: Bitmap): Bitmap {
    val fit = min(1f, LONG_SIDE.toFloat() / max(source.width, source.height))
    val width = max(1, (source.width * fit).roundToInt())
    val height = max(1, (source.height * fit).roundToInt())
    val input = resampleLinear(source, width, height)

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
        for (channel in 0 until 3) halves[i * 4 + channel] = Half.toHalf(toSrgb(output[i * 3 + channel]))
        halves[i * 4 + 3] = one
    }
    val result =
        Bitmap.createBitmap(width, height, Bitmap.Config.RGBA_F16, true, ColorSpace.get(ColorSpace.Named.SRGB))
    result.copyPixelsFromBuffer(ShortBuffer.wrap(halves))
    return result
}

/** Shrinks the picture with bilinear sampling in linear light, over black. */
private fun resampleLinear(
    source: Bitmap,
    width: Int,
    height: Int,
): FloatArray {
    val sourceWidth = source.width
    val sourceHeight = source.height
    val pixels = IntArray(sourceWidth * sourceHeight)
    source.getPixels(pixels, 0, sourceWidth, 0, 0, sourceWidth, sourceHeight)
    val linear = FloatArray(256) { toLinear(it / 255f) }
    val result = FloatArray(width * height * 3)
    for (y in 0 until height) {
        val sy = ((y + 0.5f) * sourceHeight / height - 0.5f).coerceIn(0f, sourceHeight - 1f)
        val top = sy.toInt()
        val bottom = min(top + 1, sourceHeight - 1)
        val fy = sy - top
        for (x in 0 until width) {
            val sx = ((x + 0.5f) * sourceWidth / width - 0.5f).coerceIn(0f, sourceWidth - 1f)
            val left = sx.toInt()
            val right = min(left + 1, sourceWidth - 1)
            val fx = sx - left
            val at = (y * width + x) * 3

            fun add(
                pixel: Int,
                weight: Float,
            ) {
                val w = weight * ((pixel ushr 24) / 255f)
                result[at] += linear[(pixel shr 16) and 0xFF] * w
                result[at + 1] += linear[(pixel shr 8) and 0xFF] * w
                result[at + 2] += linear[pixel and 0xFF] * w
            }
            add(pixels[top * sourceWidth + left], (1 - fx) * (1 - fy))
            add(pixels[top * sourceWidth + right], fx * (1 - fy))
            add(pixels[bottom * sourceWidth + left], (1 - fx) * fy)
            add(pixels[bottom * sourceWidth + right], fx * fy)
        }
    }
    return result
}

private fun toLinear(value: Float): Float = if (value <= 0.04045f) value / 12.92f else ((value + 0.055f) / 1.055f).pow(2.4f)

private fun toSrgb(value: Float): Float = if (value <= 0.0031308f) value * 12.92f else 1.055f * value.pow(1 / 2.4f) - 0.055f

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
