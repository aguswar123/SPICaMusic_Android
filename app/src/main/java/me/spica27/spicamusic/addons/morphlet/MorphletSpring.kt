/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import android.os.Handler
import android.os.Looper
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

internal data class MorphletSpringConfig(
    val mass: Float,
    val stiffness: Float,
    val damping: Float,
) {
    private val criticalDamping: Float
        get() = 2f * sqrt(stiffness * mass)

    fun withoutBounce(): MorphletSpringConfig = copy(damping = max(damping, criticalDamping))

    fun toSpringForce(): SpringForce =
        SpringForce()
            .setStiffness(stiffness / mass)
            .setDampingRatio(max(damping / criticalDamping, MINIMUM_DAMPING_RATIO))

    companion object {
        private const val MINIMUM_DAMPING_RATIO = 0.01f

        fun fromResponse(
            response: Float,
            dampingFraction: Float,
        ): MorphletSpringConfig {
            val period = max(response, 0.01f)
            return MorphletSpringConfig(
                mass = 1f,
                stiffness = (2f * PI.toFloat() / period).pow(2),
                damping = 4f * PI.toFloat() * dampingFraction / period,
            )
        }
    }
}

/** A spring that reports progress from 0 to 1 (it may overshoot 1). Main thread only. */
internal class MorphletSpring private constructor(
    private val animation: SpringAnimation,
) {
    private var pendingStart: Runnable? = null

    val isRunning: Boolean
        get() = animation.isRunning || pendingStart != null

    fun cancel() {
        pendingStart?.let { handler.removeCallbacks(it) }
        pendingStart = null
        if (animation.isRunning) {
            animation.cancel()
        }
    }

    private fun begin(delayMillis: Long) {
        if (delayMillis <= 0) {
            animation.start()
            return
        }
        val start =
            Runnable {
                pendingStart = null
                animation.start()
            }
        pendingStart = start
        handler.postDelayed(start, delayMillis)
    }

    companion object {
        private const val SCALE = 1000f
        private val handler = Handler(Looper.getMainLooper())

        fun start(
            config: MorphletSpringConfig,
            velocity: Float = 0f,
            delayMillis: Long = 0,
            onUpdate: (Float) -> Unit,
            onEnd: ((Boolean) -> Unit)? = null,
        ): MorphletSpring {
            val animation = SpringAnimation(FloatValueHolder(0f))
            animation.setSpring(config.toSpringForce().setFinalPosition(SCALE))
            animation.setStartVelocity(velocity * SCALE)
            animation.addUpdateListener { _, value, _ -> onUpdate(value / SCALE) }
            animation.addEndListener { _, canceled, _, _ ->
                if (!canceled) onUpdate(1f)
                onEnd?.invoke(!canceled)
            }
            return MorphletSpring(animation).also { it.begin(delayMillis) }
        }

        fun lerp(
            from: Float,
            to: Float,
            progress: Float,
        ): Float = from + (to - from) * progress
    }
}
