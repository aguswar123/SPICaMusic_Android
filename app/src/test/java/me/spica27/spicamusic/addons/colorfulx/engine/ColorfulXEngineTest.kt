package me.spica27.spicamusic.addons.colorfulx.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.random.Random

class ColorfulXEngineTest {
    private class Clock(var now: Double = 100.0) {
        fun read() = now
    }

    private val a = LabColor(30.0, 10.0, -10.0)
    private val b = LabColor(70.0, -20.0, 40.0)
    private val c = LabColor(50.0, 0.0, 0.0)
    private val d = LabColor(90.0, 5.0, 5.0)

    private fun engine(clock: Clock = Clock()) = ColorfulXEngine(Random(42), clock::read)

    @Test
    fun repeatsFillAllEightPointsInOrder() {
        val e = engine()
        e.setLabColors(listOf(a, b, c, d), animated = false, repeats = true)
        assertTrue(e.speckles.all { it.enabled })
        val list = listOf(a, b, c, d)
        e.speckles.forEachIndexed { i, s -> assertEquals(list[i % 4], s.color) }
        assertEquals(8, e.buildFrame().pointCount)
    }

    @Test
    fun withoutRepeatsOnlyNeededPointsAreUsed() {
        val e = engine()
        e.setLabColors(listOf(a, b, c), animated = false, repeats = false)
        assertEquals(3, e.speckles.count { it.enabled })
        assertEquals(3, e.buildFrame().pointCount)
    }

    @Test
    fun emptyListUsesOneZeroColor() {
        val e = engine()
        e.setLabColors(emptyList(), animated = false)
        assertTrue(e.speckles.all { it.enabled && it.color == LabColor.Zero })
    }

    @Test
    fun animatedColorChangeFollowsTheTransitionSpring() {
        val clock = Clock()
        val e = engine(clock)
        e.transitionSpeed = 1.0
        e.setLabColors(listOf(a), animated = false)
        e.setLabColors(listOf(b), animated = true)
        // right after the change the old color is still shown
        assertEquals(a, e.speckles[0].color)
        assertFalse(e.speckles[0].isTransitionCompleted)
        repeat(120) {
            clock.now += 1.0 / 60.0
            e.update()
        }
        // 2 seconds, critically damped, omega 0.5: 1 - (1 + 1) * e^-1
        val expected = 1.0 - 2.0 * exp(-1.0)
        assertEquals(expected, e.speckles[0].transitionProgress.position, 1e-6)
        assertEquals(a.l + (b.l - a.l) * expected, e.speckles[0].color.l, 1e-5)
        repeat(60 * 40) {
            clock.now += 1.0 / 60.0
            e.update()
        }
        assertTrue(e.speckles.all { it.isTransitionCompleted })
        assertEquals(b.l, e.speckles[0].color.l, 1e-9)
    }

    @Test
    fun sameColorAgainDoesNotRestartTheFade() {
        val e = engine()
        e.setLabColors(listOf(a), animated = false)
        e.setLabColors(listOf(a), animated = true)
        assertTrue(e.speckles[0].isTransitionCompleted)
    }

    @Test
    fun updateTimeStepIsLimitedToOneFrame() {
        val clock = Clock()
        val e = engine(clock)
        e.setLabColors(listOf(a), animated = false)
        e.setLabColors(listOf(b), animated = true)
        clock.now += 5.0 // the app was paused for 5 seconds
        e.update()
        val t = 1.0 / 60.0
        val expected = 1.0 - (1.0 + 0.5 * t) * exp(-0.5 * t)
        assertEquals(expected, e.speckles[0].transitionProgress.position, 1e-12)
    }

    @Test
    fun pointsPickNewTargetsWhenMoving() {
        val clock = Clock()
        val e = engine(clock)
        e.speed = 1.0
        val before = e.speckles.map { it.position.x.target }
        clock.now += 1.0 / 60.0
        e.update()
        val after = e.speckles.map { it.position.x.target }
        assertNotEquals(before, after)
    }

    @Test
    fun speedZeroKeepsPointsStill() {
        val clock = Clock()
        val e = engine(clock)
        e.speed = 0.0
        val before = e.speckles.map { it.position.x.position to it.position.y.position }
        repeat(120) {
            clock.now += 1.0 / 60.0
            e.update()
        }
        assertEquals(before, e.speckles.map { it.position.x.position to it.position.y.position })
    }

    @Test
    fun noFrameNeededWhenNothingChanges() {
        val clock = Clock()
        val e = engine(clock)
        assertTrue(e.shouldRenderNextFrame()) // fresh engine
        e.speed = 0.0
        e.update()
        assertFalse(e.shouldRenderNextFrame())
        e.bias = 0.02
        assertTrue(e.shouldRenderNextFrame())
        e.update()
        assertFalse(e.shouldRenderNextFrame())
    }

    @Test
    fun runningTransitionKeepsFramesComing() {
        val e = engine()
        e.speed = 0.0
        e.setLabColors(listOf(a), animated = false)
        e.setLabColors(listOf(b), animated = true)
        e.update()
        assertTrue(e.shouldRenderNextFrame())
    }

    @Test
    fun frameLimiterWaitsForHalfTheNextTier() {
        val clock = Clock()
        val e = engine(clock)
        e.frameLimit = 30
        e.markRendered()
        clock.now += 0.010
        assertFalse(e.frameLimiterAllows())
        clock.now += 0.007 // 1/30 - 1/60 = 0.016667
        assertTrue(e.frameLimiterAllows())
        e.frameLimit = 0
        e.markRendered()
        assertTrue(e.frameLimiterAllows())
    }

    @Test
    fun frameHoldsLabColorsAndSettings() {
        val e = engine()
        e.bias = 0.05
        e.noise = 0.5
        e.power = 3.0
        e.setLabColors(listOf(a, b), animated = false)
        val f = e.buildFrame()
        assertEquals(8, f.pointCount)
        assertEquals(30f, f.colors[0], 0f)
        assertEquals(10f, f.colors[1], 0f)
        assertEquals(-10f, f.colors[2], 0f)
        assertEquals(1f, f.colors[3], 0f)
        assertEquals(70f, f.colors[4], 0f)
        assertEquals(0.05f, f.bias, 0f)
        assertEquals(0.5f, f.noise, 0f)
        assertEquals(3f, f.power, 0f)
        assertEquals(e.speckles[0].position.x.position.toFloat(), f.points[0], 0f)
    }
}
