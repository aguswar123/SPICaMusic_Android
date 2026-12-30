// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

internal data class SpringParams(
    val mass: Float,
    val damping: Float,
    val stiffness: Float,
)

/** AMLL's Spring: an exact solution of the damped spring that keeps its speed on every new target. */
internal class AmllSpring(
    start: Float,
    private var params: SpringParams = SpringParams(0.9f, 15f, 90f),
) {
    var position = start
        private set
    private var target = start
    private var time = 0f
    private var solver: ((Float) -> Float)? = null
    private var queuedTarget = 0f
    private var queuedDelay = -1f

    fun snapTo(value: Float) {
        target = value
        position = value
        solver = null
        queuedDelay = -1f
    }

    fun setTarget(
        value: Float,
        delaySeconds: Float = 0f,
    ) {
        if (delaySeconds > 0f) {
            queuedTarget = value
            queuedDelay = delaySeconds
            return
        }
        queuedDelay = -1f
        if (abs(target - value) < 0.001f) return
        target = value
        solve()
    }

    fun setParams(value: SpringParams) {
        if (value == params) return
        params = value
        if (solver != null) solve()
    }

    /** Returns true while the position changes. */
    fun update(seconds: Float): Boolean {
        if (solver == null && queuedDelay < 0f) return false
        time += seconds
        solver?.let { position = it(time) }
        if (queuedDelay >= 0f) {
            queuedDelay -= seconds
            if (queuedDelay <= 0f) setTarget(queuedTarget)
        }
        if (queuedDelay < 0f && abs(target - position) < 0.05f && abs(velocity()) < 0.05f) {
            position = target
            solver = null
        }
        return true
    }

    private fun velocity(): Float {
        val current = solver ?: return 0f
        return (current(time + 0.001f) - current(time - 0.001f)) / 0.002f
    }

    private fun solve() {
        val speed = velocity()
        val from = position
        val to = target
        val delta = to - from
        val mass = params.mass
        val damping = params.damping
        val stiffness = params.stiffness
        time = 0f
        solver =
            if (damping / (2f * sqrt(stiffness * mass)) >= 1f) {
                val frequency = -sqrt(stiffness / mass)
                val leftover = -frequency * delta - speed
                val critical: (Float) -> Float = { t ->
                    if (t < 0f) from else to - (delta + t * leftover) * exp(t * frequency)
                }
                critical
            } else {
                val damped = sqrt(4f * mass * stiffness - damping * damping)
                val leftover = (damping * delta - 2f * mass * speed) / damped
                val frequency = 0.5f * damped / mass
                val decay = -0.5f * damping / mass
                val bouncing: (Float) -> Float = { t ->
                    if (t < 0f) {
                        from
                    } else {
                        to - (cos(t * frequency) * delta + sin(t * frequency) * leftover) * exp(t * decay)
                    }
                }
                bouncing
            }
    }
}
