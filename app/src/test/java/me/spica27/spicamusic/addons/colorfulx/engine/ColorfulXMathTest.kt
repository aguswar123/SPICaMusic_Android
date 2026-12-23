package me.spica27.spicamusic.addons.colorfulx.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reference numbers come from an independent Python version of the same formulas. The spring
 * numbers were also checked against a numeric (RK4) solution of the spring equation.
 */
class ColorfulXMathTest {
    private fun lab(
        r: Double,
        g: Double,
        b: Double,
    ) = ColorfulXColorSpace.srgbToLab(r, g, b)

    private fun assertLab(
        expected: DoubleArray,
        actual: LabColor,
        delta: Double = 0.01,
    ) {
        assertEquals(expected[0], actual.l, delta)
        assertEquals(expected[1], actual.a, delta)
        assertEquals(expected[2], actual.b, delta)
    }

    @Test
    fun primariesInLab() {
        assertLab(doubleArrayOf(53.23288, 80.10931, 67.22007), lab(1.0, 0.0, 0.0))
        assertLab(doubleArrayOf(87.73703, -86.18464, 83.18116), lab(0.0, 1.0, 0.0))
        assertLab(doubleArrayOf(32.30259, 79.19666, -107.86368), lab(0.0, 0.0, 1.0))
        assertLab(doubleArrayOf(100.0, 0.00526, -0.01041), lab(1.0, 1.0, 1.0))
        assertLab(doubleArrayOf(0.0, 0.0, 0.0), lab(0.0, 0.0, 0.0))
        assertLab(doubleArrayOf(77.50307, 34.88146, -12.47943), lab(0.9586862922, 0.660125792, 0.8447988033))
    }

    @Test
    fun roundTripBackToSrgb() {
        val samples = listOf(0.0, 0.1, 0.25, 0.5, 0.75, 1.0)
        for (r in samples) for (g in samples) for (b in samples) {
            val back = ColorfulXColorSpace.labToSrgb(lab(r, g, b))
            assertEquals(r, back[0], 0.001)
            assertEquals(g, back[1], 0.001)
            assertEquals(b, back[2], 0.001)
        }
    }

    @Test
    fun lerpMixesAllComponents() {
        val from = LabColor(10.0, -20.0, 30.0, 0.0)
        val to = LabColor(50.0, 20.0, -10.0, 1.0)
        val mid = from.lerp(to, 0.5)
        assertEquals(30.0, mid.l, 1e-12)
        assertEquals(0.0, mid.a, 1e-12)
        assertEquals(10.0, mid.b, 1e-12)
        assertEquals(0.5, mid.alpha, 1e-12)
        assertEquals(from, from.lerp(to, 0.0))
        assertEquals(to, from.lerp(to, 1.0))
    }

    private fun spring(
        w: Double,
        z: Double,
        start: Double,
        velocity: Double,
        target: Double,
        seconds: Double,
    ): ColorfulXSpring {
        val s = ColorfulXSpring(ColorfulXSpringConfig(w, z), start, target)
        s.setVelocity(velocity)
        s.update(seconds)
        return s
    }

    @Test
    fun criticallyDamped() {
        val a = spring(0.5, 1.0, 0.0, 0.0, 1.0, 2.0)
        assertEquals(0.264241118, a.position, 1e-6)
        assertEquals(0.183939721, a.velocity, 1e-6)
        val b = spring(0.5, 1.0, 0.0, 0.0, 1.0, 4.0)
        assertEquals(0.593994150, b.position, 1e-6)
        assertEquals(0.135335283, b.velocity, 1e-6)
    }

    @Test
    fun underDamped() {
        val a = spring(1.5, 0.2, 0.0, 0.0, 1.0, 0.5)
        assertEquals(0.243615645, a.position, 1e-6)
        assertEquals(0.883472725, a.velocity, 1e-6)
        val b = spring(1.5, 0.2, 0.0, 0.0, 1.0, 1.0)
        assertEquals(0.774782287, b.position, 1e-6)
        assertEquals(1.128350147, b.velocity, 1e-6)
    }

    @Test
    fun overDampedWithStartSpeed() {
        val s = spring(2.0, 2.0, 0.0, 0.5, 1.0, 0.75)
        assertEquals(0.327520888, s.position, 1e-6)
        assertEquals(0.360247467, s.velocity, 1e-6)
    }

    @Test
    fun movingTowardsZeroWithStartSpeed() {
        val s = spring(1.0, 1.0, 0.3, -0.4, 0.0, 1.0)
        assertEquals(0.073575888, s.position, 1e-6)
        assertEquals(-0.110363832, s.velocity, 1e-6)
    }

    @Test
    fun stepSizeDoesNotMatter() {
        val one = spring(1.5, 0.2, 0.0, 0.0, 1.0, 1.0)
        val many = ColorfulXSpring(ColorfulXSpringConfig(1.5, 0.2), 0.0, 1.0)
        repeat(60) { many.update(1.0 / 60.0) }
        assertEquals(one.position, many.position, 1e-9)
        assertEquals(one.velocity, many.velocity, 1e-9)
    }

    @Test
    fun positionSpringStopsOnTarget() {
        val s = ColorfulXSpring(ColorfulXSprings.position, 0.0, 1.0)
        repeat(120) { s.update(1.0 / 60.0) } // 2.0 s, first hit is at about 2.14 s
        assertTrue(s.position < 1.0)
        repeat(60) { s.update(1.0 / 60.0) }
        assertEquals(1.0, s.position, 0.0)
        assertEquals(0.0, s.velocity, 0.0)
    }

    @Test
    fun transitionSpringFinishesAtOne() {
        val s = ColorfulXSpring(ColorfulXSprings.transition, 0.0, 1.0)
        repeat(60 * 40) { s.update(1.0 / 60.0) }
        assertEquals(1.0, s.position, 0.0)
    }
}
