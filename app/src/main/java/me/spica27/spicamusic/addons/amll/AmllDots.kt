// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin

private const val ENTER_HOLD_MS = 500f
private const val ENTER_FADE_MS = 180f
private const val DOT_FADE_MS = 750f
private const val DOT_STAGGER_MS = 80f
private const val EXIT_GROW_MS = 750f
private const val EXIT_MS = 1000f
private const val EXIT_FADE_MS = 250f
private const val DISMISS_MS = 150f
private const val TRAILING_MS = 750f
private val Lighting = CubicBezierEasing(0.56f, 0.01f, 0.45f, 1f)
private val EnterFade = CubicBezierEasing(0.59f, 0.02f, 0.07f, 1f)
private val Grow = CubicBezierEasing(0.14f, 0.06f, 0.25f, 1f)
private val Shrink = CubicBezierEasing(0.29f, 0.03f, 1f, 0.38f)
private val ExitFade = CubicBezierEasing(0.43f, 0.08f, 0.83f, 0.31f)

/** AMLL's three interlude dots: fade in one after another, breathe while lighting up, swell and leave. */
internal class AmllDots {
    private var current: LongRange? = null
    private var anchor = 0L
    private var jumps = 0

    private val shownScale = mutableFloatStateOf(1f)
    private val shownAlpha = mutableFloatStateOf(0f)
    private val lights = Array(3) { mutableFloatStateOf(0f) }

    val scale: Float get() = shownScale.floatValue
    val alpha: Float get() = shownAlpha.floatValue

    fun light(index: Int): Float = lights[index].floatValue

    fun frame(
        frame: AmllFrame,
        time: Long,
        seconds: Float,
    ) {
        val range = frame.interlude
        val jumped = frame.jumps != jumps
        jumps = frame.jumps
        if (range == null) {
            current = null
            // Leaving: a short fade, or at once after a seek.
            val step = if (jumped) 1f else seconds * 1000f / DISMISS_MS
            shownAlpha.floatValue = (shownAlpha.floatValue - step).coerceAtLeast(0f)
            return
        }
        if (range != current || jumped) {
            current = range
            anchor = if (jumped) time else range.first
        }
        // Before the first line there is nothing to wait for.
        val delay = if (!jumped && range.first == 0L) 0f else ENTER_HOLD_MS
        val body = (range.last + 1 - anchor) - delay - EXIT_MS
        val inside = (time - anchor) - delay
        if (body < DOT_FADE_MS + 2 * DOT_STAGGER_MS || inside < 0f || inside >= body + EXIT_MS) {
            shownAlpha.floatValue = 0f
            return
        }

        val breathes = body >= 3000f
        val segment = ((body + TRAILING_MS) / 3f).roundToLong().toFloat()
        val third = body - segment * 2f
        val thirdTarget = if (breathes) third / segment else 1f

        fun lit(
            from: Float,
            length: Float,
            target: Float,
        ): Float = if (inside <= from) 0f else Lighting.transform(((inside - from) / length).coerceIn(0f, 1f)) * target

        var opacity = EnterFade.transform((inside / ENTER_FADE_MS).coerceIn(0f, 1f))
        var size = 1f
        val fractions: FloatArray
        if (inside >= body) {
            val leaving = inside - body
            opacity *= 1f - ExitFade.transform(((leaving - (EXIT_MS - EXIT_FADE_MS)) / EXIT_FADE_MS).coerceIn(0f, 1f))
            size =
                if (leaving < EXIT_GROW_MS) {
                    1f + Grow.transform(leaving / EXIT_GROW_MS) * 0.25f
                } else {
                    1.25f - Shrink.transform(((leaving - EXIT_GROW_MS) / (EXIT_MS - EXIT_GROW_MS)).coerceIn(0f, 1f)) * 0.85f
                }
            val trailing = (leaving / TRAILING_MS).coerceIn(0f, 1f)
            fractions = floatArrayOf(1f, 1f, thirdTarget + (1f - thirdTarget) * trailing)
        } else if (breathes) {
            val period = body / maxOf(1f, floor(body / 4000f))
            val t = (inside % period) / period
            val angle = 4f * PI.toFloat() * t
            val s = sin(angle)
            val c = cos(angle)
            val progress = t - 0.084f * s + 0.008f * (1f - c) + 0.0046f * s * (c - s)
            size = if (progress <= 0.5f) 1f + progress / 0.5f * 0.25f else 1.25f - (progress - 0.5f) / 0.5f * 0.25f
            fractions =
                floatArrayOf(lit(0f, segment, 1f), lit(segment, segment, 1f), lit(segment * 2f, third, thirdTarget))
        } else {
            fractions = floatArrayOf(1f, 1f, 1f)
        }
        shownScale.floatValue = size
        shownAlpha.floatValue = opacity
        for (i in 0 until 3) {
            val entered = ((inside - i * DOT_STAGGER_MS) / DOT_FADE_MS).coerceIn(0f, 1f)
            lights[i].floatValue = (0.2f + 0.7f * fractions[i].coerceIn(0f, 1f)) * entered * entered
        }
    }
}
