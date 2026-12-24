package me.spica27.spicamusic.addons.colorfulx

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** What the artwork gives the page: gradient colors, text colors and ready-made swatches. */
class ColorfulXArtworkLook(
    val colors: List<ColorfulXColor>,
    val title: ColorfulXColor,
    val body: ColorfulXColor,
    val textSwatches: List<ColorfulXColor>,
    val backgroundSwatches: List<ColorfulXColor>,
)

/**
 * Picks the gradient colors from a cover image. (This part is not in the original ColorfulX;
 * it is the rule we designed in the demo.)
 *
 * Steps: shrink to 40x40, group similar pixels, keep up to 6 distinct colors, weigh each by how
 * much of the image it covers and how vivid it is, drop the ones under 4% of the image, keep
 * [maxColors], then boost saturation and limit brightness so the background stays dark enough.
 * Gray covers stay gray.
 * The title color is a vivid color of the cover with a hue different from the main one,
 * the body color is a tint of the main color.
 */
object ColorfulXArtworkPalette {
    private const val SIZE = 40
    private const val MIN_PIXELS = 64 // 4% of 40 x 40
    private const val MIN_ACCENT_PIXELS = 16 // 1%
    private const val MIN_DISTANCE = 0.16

    private class Candidate(
        val r: Double,
        val g: Double,
        val b: Double,
        var count: Int,
    ) {
        val vividness get() = max(r, max(g, b)) - min(r, min(g, b))
        val weight get() = sqrt(count.toDouble()) * (0.35 + vividness)
        val color get() = ColorfulXColor(r.toFloat(), g.toFloat(), b.toFloat())
    }

    private class Analysis(
        val ranked: List<Candidate>,
        val picked: List<Candidate>,
    )

    private fun scaledPixels(bitmap: Bitmap): IntArray {
        val small = Bitmap.createScaledBitmap(bitmap, SIZE, SIZE, true)
        val pixels = IntArray(SIZE * SIZE)
        small.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        return pixels
    }

    fun fromBitmap(
        bitmap: Bitmap,
        maxColors: Int,
        saturationBoost: Float,
        brightnessLimit: Float,
        repeats: Boolean,
    ): List<ColorfulXColor> = fromPixels(scaledPixels(bitmap), maxColors, saturationBoost, brightnessLimit, repeats)

    fun lookFromBitmap(
        bitmap: Bitmap,
        maxColors: Int,
        saturationBoost: Float,
        brightnessLimit: Float,
        repeats: Boolean,
    ): ColorfulXArtworkLook = look(scaledPixels(bitmap), maxColors, saturationBoost, brightnessLimit, repeats)

    /** [pixels] are ARGB Ints (any size; the shrinking is done by [fromBitmap]). */
    fun fromPixels(
        pixels: IntArray,
        maxColors: Int,
        saturationBoost: Float,
        brightnessLimit: Float,
        repeats: Boolean,
    ): List<ColorfulXColor> = look(pixels, maxColors, saturationBoost, brightnessLimit, repeats).colors

    fun look(
        pixels: IntArray,
        maxColors: Int,
        saturationBoost: Float,
        brightnessLimit: Float,
        repeats: Boolean,
    ): ColorfulXArtworkLook {
        val analysis = analyze(pixels)
        if (analysis.picked.isEmpty()) {
            val gray = ColorfulXColor(0.5f, 0.5f, 0.5f)
            return ColorfulXArtworkLook(listOf(gray), ColorfulXColor(1f, 1f, 1f), ColorfulXColor(0.85f, 0.85f, 0.85f), listOf(ColorfulXColor(1f, 1f, 1f)), listOf(gray))
        }
        val keep =
            analysis.picked
                .sortedByDescending { it.weight }
                .filterIndexed { i, c -> i == 0 || c.count >= MIN_PIXELS }
                .take(maxColors.coerceAtLeast(1))
        val toColor = { c: Candidate -> pop(c, saturationBoost, brightnessLimit) }

        val colors =
            if (!repeats) {
                keep.map(toColor)
            } else {
                // Share the 8 slots between the colors in proportion to their weight.
                val got = IntArray(keep.size)
                List(ColorfulXLimits.COLOR_SLOTS) {
                    var best = 0
                    for (j in keep.indices) {
                        if (keep[j].weight / (got[j] + 1) > keep[best].weight / (got[best] + 1)) best = j
                    }
                    got[best]++
                    toColor(keep[best])
                }
            }

        // Text colors
        val main = keep[0]
        val mainHue = ColorfulXHsv.fromRgb(main.r, main.g, main.b)[0]
        fun accentScore(c: Candidate): Double {
            val gap = abs(ColorfulXHsv.fromRgb(c.r, c.g, c.b)[0] - mainHue)
            return c.vividness * (0.4 + min(gap, 1 - gap) * 2)
        }
        val accent = analysis.ranked.filter { it.count >= MIN_ACCENT_PIXELS }.maxByOrNull { accentScore(it) } ?: main
        val title = ColorfulXHsv.tone(accent.color, 0.55, 1.0, 1.0)
        val body = ColorfulXHsv.tone(main.color, 0.55, 0.85, 0.85)

        val raw = keep.map { it.color }
        val textSwatches =
            (raw.map { ColorfulXHsv.tone(it, 0.3, 0.95, 0.95) } + raw.map { ColorfulXHsv.tone(it, 0.6, 1.0, 1.0) } + ColorfulXColor(1f, 1f, 1f))
                .distinctBy { swatchKey(it) }
                .take(7)
        val backgroundSwatches =
            (keep.map(toColor) + raw.map { ColorfulXHsv.tone(it, 0.8, 0.25, 0.35) })
                .distinctBy { swatchKey(it) }
                .take(8)
        return ColorfulXArtworkLook(colors, title, body, textSwatches, backgroundSwatches)
    }

    private fun swatchKey(c: ColorfulXColor) = Triple((c.r * 255).toInt(), (c.g * 255).toInt(), (c.b * 255).toInt())

    private fun analyze(pixels: IntArray): Analysis {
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
                .map {
                    Candidate(it.value[0] / it.value[3] / 255, it.value[1] / it.value[3] / 255, it.value[2] / it.value[3] / 255, it.value[3].toInt())
                }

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
        return Analysis(ranked, picked)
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
        val hsv = ColorfulXHsv.fromRgb(c.r, c.g, c.b)
        var s = hsv[1]
        if (s > 0.12) {
            s = min(0.92, s * (1 + saturationBoost) + (if (saturationBoost > 0f) 0.06 else 0.0))
        }
        val v = min(max(hsv[2], 0.3), brightnessLimit.toDouble())
        return ColorfulXHsv.color(hsv[0], s, v)
    }

    /** Hue, saturation, value of a palette color. Handy for tests. */
    internal fun hsvOf(c: ColorfulXColor) = ColorfulXHsv.of(c)
}
