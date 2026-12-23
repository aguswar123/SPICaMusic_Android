package me.spica27.spicamusic.addons.colorfulx.engine

import me.spica27.spicamusic.addons.colorfulx.ColorfulXColor
import kotlin.math.cbrt
import kotlin.math.pow

/**
 * A color in CIE LAB (D65) plus opacity. The engine blends colors in LAB, like the original.
 * Values use Double here; the shader gets Float later.
 */
data class LabColor(
    val l: Double,
    val a: Double,
    val b: Double,
    val alpha: Double = 1.0,
) {
    /** Straight per-component interpolation (the original `ColorVector.lerp`). */
    fun lerp(
        to: LabColor,
        percent: Double,
    ) = LabColor(
        l + (to.l - l) * percent,
        a + (to.a - a) * percent,
        b + (to.b - b) * percent,
        alpha + (to.alpha - alpha) * percent,
    )

    companion object {
        /** All zero, including opacity (the original uses it when a color list is empty). */
        val Zero = LabColor(0.0, 0.0, 0.0, 0.0)
    }
}

/**
 * sRGB <-> LAB conversion.
 *
 * [labToSrgb] is a line-by-line copy of the original Metal shader (LABToXYZ, xyz to rgb,
 * gamma), so the shader port in a later patch matches. [srgbToLab] is the standard inverse
 * (D65 white 95.047 / 100 / 108.883, same matrix numbers). The original gets it from the
 * ColorVector library, which we could not read, so this half is the one assumption.
 */
object ColorfulXColorSpace {
    private const val WHITE_X = 95.047
    private const val WHITE_Y = 100.0
    private const val WHITE_Z = 108.883
    private const val EPSILON = 0.008856
    private const val OFFSET = 0.137931034 // 16 / 116, same literal as the shader

    fun toLab(color: ColorfulXColor): LabColor =
        srgbToLab(color.r.toDouble(), color.g.toDouble(), color.b.toDouble(), color.a.toDouble())

    fun srgbToLab(
        r: Double,
        g: Double,
        b: Double,
        alpha: Double = 1.0,
    ): LabColor {
        val lr = decode(r)
        val lg = decode(g)
        val lb = decode(b)
        val x = (lr * 0.4124 + lg * 0.3576 + lb * 0.1805) * 100.0 / WHITE_X
        val y = (lr * 0.2126 + lg * 0.7152 + lb * 0.0722) * 100.0 / WHITE_Y
        val z = (lr * 0.0193 + lg * 0.1192 + lb * 0.9505) * 100.0 / WHITE_Z
        val fx = f(x)
        val fy = f(y)
        val fz = f(z)
        return LabColor(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz), alpha)
    }

    /** Returns r, g, b (not clamped). The shader clamps the final color to 0..1. */
    fun labToSrgb(lab: LabColor): DoubleArray {
        val out = DoubleArray(3)
        labToSrgb(lab.l, lab.a, lab.b, out)
        return out
    }

    /** Same as above without creating objects: writes r, g, b into [out]. */
    fun labToSrgb(
        l: Double,
        a: Double,
        b: Double,
        out: DoubleArray,
    ) {
        var y = (l + 16.0) / 116.0
        var x = a / 500.0 + y
        var z = y - b / 200.0
        y = inverseF(y)
        x = inverseF(x)
        z = inverseF(z)
        val xx = WHITE_X * x / 100.0
        val yy = WHITE_Y * y / 100.0
        val zz = WHITE_Z * z / 100.0
        val r = xx * 3.2406 + yy * -1.5372 + zz * -0.4986
        val g = xx * -0.9689 + yy * 1.8758 + zz * 0.0415
        val bl = xx * 0.0557 + yy * -0.2040 + zz * 1.0570
        out[0] = encode(r)
        out[1] = encode(g)
        out[2] = encode(bl)
    }

    private fun decode(v: Double) = if (v > 0.04045) ((v + 0.055) / 1.055).pow(2.4) else v / 12.92

    private fun encode(v: Double) = if (v > 0.0031308) 1.055 * v.pow(0.41666667) - 0.055 else 12.92 * v

    private fun f(t: Double) = if (t > EPSILON) cbrt(t) else 7.787 * t + OFFSET

    private fun inverseF(t: Double): Double {
        val cube = t * t * t
        return if (cube > EPSILON) cube else (t - OFFSET) / 7.787
    }
}
