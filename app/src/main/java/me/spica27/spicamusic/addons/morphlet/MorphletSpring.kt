/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

    val springStiffness: Float
        get() = stiffness / mass

    val dampingRatio: Float
        get() = max(damping / criticalDamping, MINIMUM_DAMPING_RATIO)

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

/**
 * A spring that reports progress from 0 to 1 (it may overshoot 1). It runs on Compose's frame
 * clock, so every value is drawn in the frame it was made for. Main thread only.
 */
internal class MorphletSpring private constructor(
    private val job: Job,
) {
    fun cancel() {
        job.cancel()
    }

    companion object {
        private const val VISIBILITY_THRESHOLD = 0.001f

        fun start(
            scope: CoroutineScope,
            config: MorphletSpringConfig,
            velocity: Float = 0f,
            delayMillis: Long = 0,
            onUpdate: (Float) -> Unit,
            onEnd: ((Boolean) -> Unit)? = null,
        ): MorphletSpring =
            MorphletSpring(
                scope.launch {
                    if (delayMillis > 0) delay(delayMillis)
                    animate(
                        initialValue = 0f,
                        targetValue = 1f,
                        initialVelocity = velocity,
                        animationSpec =
                            spring(
                                dampingRatio = config.dampingRatio,
                                stiffness = config.springStiffness,
                                visibilityThreshold = VISIBILITY_THRESHOLD,
                            ),
                    ) { value, _ -> onUpdate(value) }
                    onUpdate(1f)
                    onEnd?.invoke(true)
                },
            )

        fun lerp(
            from: Float,
            to: Float,
            progress: Float,
        ): Float = from + (to - from) * progress
    }
}
