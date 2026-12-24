package me.spica27.spicamusic.addons.colorfulx

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Picks the gradient colors from a cover image. (This part is not in the original ColorfulX;
 * it is the rule we designed in the demo.)
 *
 * Steps: shrink to 40x40, group similar pixels, keep up to 6 distinct colors, weigh each by how
 * much of the image it covers and how vivid it is, drop the ones under 4% of the image, keep
 * [maxColors], then boost saturation and limit brightness so the background stays dark enough.
 * Gray covers stay gray.
 */
object ColorfulXArtworkPalette {
    private const val SIZE = 40
    private const val MIN_PIXELS = 64 // 4% of 40 x 40
    private const val MIN_DISTANCE = 0.16

    private class Candidate(
        val r: Double,
        val g: Double,
        val b: Double,
        var count: Int,
    ) {
        val vividness get() = max(r, max(g, b)) - min(r, min(g, b))
        val weight get() = sqrt(count.toDouble()) * (0.35 + vividness)
    }

    fun fromBitmap(
        bitmap: Bitmap,
        maxColors: Int,
        saturationBoost: Float,
        brightnessLimit: Float,
        repeats: Boolean,
    ): List<ColorfulXColor> {
        val small = Bitmap.createScaledBitmap(bitmap, SIZE, SIZE, true)
        val pixels = IntArray(SIZE * SIZE)
        small.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        return fromPixels(pixels, maxColors, saturationBoost, brightnessLimit, repeats)
    }

    /** [pixels] are ARGB Ints (any size; the shrinking is done by [fromBitmap]). */
    fun fromPixels(
        pixels: IntArray,
        maxColors: Int,
        saturationBoost: Float,
        brightnessLimit: Float,
        repeats: Boolean,
    ): List<ColorfulXColor> {
        val candidates = candidates(pixels)
        if (candidates.isEmpty()) return listOf(ColorfulXColor(0.5f, 0.5f, 0.5f))
        val keep =
            candidates
                .sortedByDescending { it.weight }
                .filterIndexed { i, c -> i == 0 || c.count >= MIN_PIXELS }
                .take(maxColors.coerceAtLeast(1))
        val toColor = { c: Candidate -> pop(c, saturationBoost, brightnessLimit) }
        if (!repeats) return keep.map(toColor)

        // Share the 8 slots between the colors in proportion to their weight.
        val got = IntArray(keep.size)
        return List(ColorfulXLimits.COLOR_SLOTS) {
            var best = 0
            for (j in keep.indices) {
                if (keep[j].weight / (got[j] + 1) > keep[best].weight / (got[best] + 1)) best = j
            }
            got[best]++
            toColor(keep[best])
        }
    }

    private fun candidates(pixels: IntArray): List<Candidate> {
        val sums = HashMap<Int, DoubleArray>()
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val key = (r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)
            val s = sums.getOrPut(key) { DoubleArray(4) }
            s[0] += r.toDouble()
            s[1] += g.toDouble()
            s[2] += b.toDouble()
            s[3] += 1.0
        }
        val ranked =
            sums.entries
                .sortedWith(compareByDescending<Map.Entry<Int, DoubleArray>> { it.value[3] }.thenBy { it.key })
                .map { Candidate(it.value[0] / it.value[3] / 255, it.value[1] / it.value[3] / 255, it.value[2] / it.value[3] / 255, it.value[3].toInt()) }

        // Up to 6 colors that differ from each other
        val picked = ArrayList<Candidate>()
        for (r in ranked) {
            if (picked.all { distance(it, r) > MIN_DISTANCE }) picked.add(Candidate(r.r, r.g, r.b, 0))
            if (picked.size == 6) break
        }
        // Every group of pixels counts for its nearest picked color
        for (r in ranked) {
            val nearest = picked.minByOrNull { distance(it, r) } ?: continue
            nearest.count += r.count
        }
        return picked
    }

    private fun distance(
        a: Candidate,
        b: Candidate,
    ) = sqrt((a.r - b.r) * (a.r - b.r) + (a.g - b.g) * (a.g - b.g) + (a.b - b.b) * (a.b - b.b))

    private fun pop(
        c: Candidate,
        saturationBoost: Float,
        brightnessLimit: Float,
    ): ColorfulXColor {
        val hsv = rgbToHsv(c.r, c.g, c.b)
        var s = hsv[1]
        if (s > 0.12) {
            s = min(0.92, s * (1 + saturationBoost) + (if (saturationBoost > 0f) 0.06 else 0.0))
        }
        val v = min(max(hsv[2], 0.3), brightnessLimit.toDouble())
        val rgb = hsvToRgb(hsv[0], s, v)
        return ColorfulXColor(rgb[0].toFloat(), rgb[1].toFloat(), rgb[2].toFloat())
    }

    private fun rgbToHsv(
        r: Double,
        g: Double,
        b: Double,
    ): DoubleArray {
        val v = max(r, max(g, b))
        val d = v - min(r, min(g, b))
        var h = 0.0
        if (d > 0) {
            h =
                when (v) {
                    r -> ((g - b) / d + 6) % 6
                    g -> (b - r) / d + 2
                    else -> (r - g) / d + 4
                }
        }
        return doubleArrayOf(h / 6, if (v > 0) d / v else 0.0, v)
    }

    private fun hsvToRgb(
        h: Double,
        s: Double,
        v: Double,
    ): DoubleArray =
        doubleArrayOf(5.0, 3.0, 1.0).map { n ->
            val k = (n + h * 6) % 6
            v - v * s * max(0.0, min(min(k, 4 - k), 1.0))
        }.toDoubleArray()

    /** Hue, saturation, value of a palette color. Handy for tests. */
    internal fun hsvOf(c: ColorfulXColor) = rgbToHsv(c.r.toDouble(), c.g.toDouble(), c.b.toDouble())
}
