package me.spica27.spicamusic.addons.colorfulx

import kotlin.math.max
import kotlin.math.min

/** HSV helpers (all values 0..1) shared by the palette and the color editor. */
internal object ColorfulXHsv {
    fun fromRgb(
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

    fun toRgb(
        h: Double,
        s: Double,
        v: Double,
    ): DoubleArray =
        doubleArrayOf(5.0, 3.0, 1.0)
            .map { n ->
                val k = (n + h * 6) % 6
                v - v * s * max(0.0, min(min(k, 4 - k), 1.0))
            }.toDoubleArray()

    fun of(c: ColorfulXColor) = fromRgb(c.r.toDouble(), c.g.toDouble(), c.b.toDouble())

    fun color(
        h: Double,
        s: Double,
        v: Double,
    ): ColorfulXColor {
        val rgb = toRgb(h, s, v)
        return ColorfulXColor(rgb[0].toFloat(), rgb[1].toFloat(), rgb[2].toFloat())
    }

    /** Lower the saturation to at most [maxS] and keep the brightness between [lo] and [hi]. */
    fun tone(
        c: ColorfulXColor,
        maxS: Double,
        lo: Double,
        hi: Double,
    ): ColorfulXColor {
        val hsv = of(c)
        return color(hsv[0], min(hsv[1], maxS), min(max(hsv[2], lo), hi))
    }
}
