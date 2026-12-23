package me.spica27.spicamusic.addons.colorfulx.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorfulXCpuBlendTest {
    private fun frame(vararg points: Triple<Double, Double, LabColor>): ColorfulXFrame {
        val f = ColorfulXFrame()
        f.pointCount = points.size
        points.forEachIndexed { i, (x, y, c) ->
            f.points[i * 2] = x.toFloat()
            f.points[i * 2 + 1] = y.toFloat()
            f.colors[i * 4] = c.l.toFloat()
            f.colors[i * 4 + 1] = c.a.toFloat()
            f.colors[i * 4 + 2] = c.b.toFloat()
            f.colors[i * 4 + 3] = c.alpha.toFloat()
        }
        return f
    }

    private fun pixel(
        f: ColorfulXFrame,
        u: Double,
        v: Double,
    ) = ColorfulXCpuBlend.pixel(f, f.pointCount, u, v, 2.0, f.bias.toDouble(), 4.0, true, DoubleArray(3))

    private fun ch(
        argb: Int,
        shift: Int,
    ) = (argb ushr shift) and 0xFF

    private fun near(
        expected: Double,
        argb: Int,
        shift: Int,
    ) = assertEquals(expected, ch(argb, shift).toDouble(), 1.0)

    @Test
    fun oneColorFillsEverywhere() {
        val red = ColorfulXColorSpace.srgbToLab(1.0, 0.0, 0.0)
        val f = frame(Triple(0.3, 0.4, red))
        for ((u, v) in listOf(0.0 to 0.0, 0.3 to 0.8, 0.9 to 1.9)) {
            val p = pixel(f, u, v)
            near(255.0, p, 24)
            near(255.0, p, 16)
            near(0.0, p, 8)
            near(0.0, p, 0)
        }
    }

    @Test
    fun middleOfTwoEqualPointsIsTheLabAverage() {
        val c1 = ColorfulXColorSpace.srgbToLab(1.0, 0.0, 0.0)
        val c2 = ColorfulXColorSpace.srgbToLab(0.0, 0.0, 1.0)
        val f = frame(Triple(0.2, 0.2, c1), Triple(0.8, 0.2, c2))
        val p = pixel(f, 0.5, 0.2 * 2.0)
        val mid = c1.lerp(c2, 0.5)
        val expected = ColorfulXColorSpace.labToSrgb(mid)
        near(expected[0] * 255, p, 16)
        near(expected[1] * 255, p, 8)
        near(expected[2] * 255, p, 0)
    }

    @Test
    fun opacityIsKeptAndColorStaysStraight() {
        val half = ColorfulXColorSpace.srgbToLab(0.0, 1.0, 0.0, 0.5)
        val f = frame(Triple(0.5, 0.5, half))
        val p = pixel(f, 0.1, 0.1)
        near(128.0, p, 24)
        near(255.0, p, 8)
    }

    @Test
    fun noPointsGivesTransparent() {
        val f = ColorfulXFrame()
        assertEquals(0, pixel(f, 0.5, 0.5))
    }

    @Test
    fun renderFillsEveryPixel() {
        val white = ColorfulXColorSpace.srgbToLab(1.0, 1.0, 1.0)
        val f = frame(Triple(0.5, 0.5, white))
        val out = IntArray(8 * 16) { 7 }
        ColorfulXCpuBlend.render(f, 8, 16, out)
        assertTrue(out.all { ch(it, 24) == 255 && ch(it, 16) >= 254 })
    }
}
