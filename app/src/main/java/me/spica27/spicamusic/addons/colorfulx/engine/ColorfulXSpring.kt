package me.spica27.spicamusic.addons.colorfulx.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Same fields as the original SpringInterpolation.Configuration. */
data class ColorfulXSpringConfig(
    val angularFrequency: Double,
    val dampingRatio: Double,
    val threshold: Double = 0.0001,
    val stopWhenHitTarget: Boolean = false,
)

/** The two spring setups ColorfulX uses (values copied from the original). */
object ColorfulXSprings {
    /** Moves a color point across the screen. Under-damped (it overshoots a little). */
    val position = ColorfulXSpringConfig(1.5, 0.2, 0.0001, stopWhenHitTarget = true)

    /** Fades from the old color to the new one: 0 -> 1, no overshoot. */
    val transition = ColorfulXSpringConfig(0.5, 1.0)
}

/**
 * A damped spring solved in closed form, so the result does not depend on the frame time.
 * The three cases (under, critically, over damped) are solved exactly.
 *
 * Assumptions about the original library (we could not read its source):
 *  - [setCurrent] resets the speed to 0.
 *  - With stopWhenHitTarget the spring snaps to the target the first time it reaches it.
 *  - The spring also snaps when both the distance and the speed are below the threshold.
 */
class ColorfulXSpring(
    val config: ColorfulXSpringConfig,
    var position: Double = 0.0,
    target: Double = position,
) {
    /** Read it freely; change it with [setTarget] (a public setter would clash with that name). */
    var target: Double = target
        private set

    var velocity: Double = 0.0
        private set

    fun setCurrent(value: Double) {
        position = value
        velocity = 0.0
    }

    fun setTarget(value: Double) {
        target = value
    }

    /** Only for tests: give the spring a start speed. */
    internal fun setVelocity(value: Double) {
        velocity = value
    }

    fun update(dt: Double) {
        if (dt <= 0.0) return
        val before = position - target
        if (before == 0.0 && velocity == 0.0) return
        val w = config.angularFrequency
        val z = config.dampingRatio.coerceAtLeast(0.0)
        if (w < EPSILON) return

        var x: Double
        var v: Double
        when {
            z > 1.0 + EPSILON -> {
                val zb = w * sqrt(z * z - 1.0)
                val za = -w * z
                val z1 = za - zb
                val z2 = za + zb
                val c1 = (velocity - z2 * before) / (z1 - z2)
                val c2 = before - c1
                val e1 = exp(z1 * dt)
                val e2 = exp(z2 * dt)
                x = c1 * e1 + c2 * e2
                v = c1 * z1 * e1 + c2 * z2 * e2
            }
            z < 1.0 - EPSILON -> {
                val alpha = z * w
                val wd = w * sqrt(1.0 - z * z)
                val a = before
                val b = (velocity + alpha * before) / wd
                val e = exp(-alpha * dt)
                val c = cos(wd * dt)
                val s = sin(wd * dt)
                x = e * (a * c + b * s)
                v = e * ((-alpha * a + b * wd) * c + (-alpha * b - a * wd) * s)
            }
            else -> {
                val e = exp(-w * dt)
                val k = velocity + w * before
                x = (before + k * dt) * e
                v = e * (velocity - w * k * dt)
            }
        }

        val hit = config.stopWhenHitTarget && before != 0.0 && (x == 0.0 || (before > 0.0) != (x > 0.0))
        val settled = abs(x) < config.threshold && abs(v) < config.threshold
        if (hit || settled) {
            x = 0.0
            v = 0.0
        }
        position = target + x
        velocity = v
    }

    private companion object {
        const val EPSILON = 0.0001
    }
}

/** Two springs with one setup: the position of a color point. */
class ColorfulXSpring2D(
    config: ColorfulXSpringConfig,
    x: Double = 0.0,
    y: Double = 0.0,
) {
    val x = ColorfulXSpring(config, x)
    val y = ColorfulXSpring(config, y)

    fun setCurrent(
        x: Double,
        y: Double,
    ) {
        this.x.setCurrent(x)
        this.y.setCurrent(y)
    }

    fun setTarget(
        x: Double,
        y: Double,
    ) {
        this.x.setTarget(x)
        this.y.setTarget(y)
    }

    fun update(dt: Double) {
        x.update(dt)
        y.update(dt)
    }
}
