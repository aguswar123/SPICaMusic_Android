// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.animation.core.CubicBezierEasing
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val SETTLE_MS = 250f
private val RiseEase = CubicBezierEasing(0.2f, 0.4f, 0.58f, 1f)
private val FallEase = CubicBezierEasing(0.3f, 0f, 0.58f, 1f)

private fun Char.isCjk(): Boolean =
    code in 0x1100..0x11FF || code in 0x2000..0x2BFF || code in 0x2E00..0x4DBF || code in 0x4E00..0x9FFF ||
        code in 0xF900..0xFAFF || code in 0xFE30..0xFE4F || code in 0xFF00..0xFFEF

internal fun String.isCjk(): Boolean = isNotEmpty() && all { it.isCjk() }

/** A held word: syllables written together, which grow letter by letter. */
internal class AmllHeld(
    val start: Long,
    val duration: Long,
    private val letters: Int,
    isLast: Boolean,
    finishBy: Long?,
) {
    private val length: Float
    private val amount: Float
    private val glow: Float

    /** Glow radius in ems (a CSS blur length). It stays the same while the glow fades in and out. */
    val glowRadius: Float

    init {
        var time = maxOf(1000L, duration).toFloat()
        var shine = time / 3000f
        shine = if (shine > 1f) sqrt(shine) else shine * shine * shine
        shine *= 0.5f
        if (isLast) shine *= 1.5f
        glow = min(0.8f, shine)
        glowRadius = min(0.3f, glow * 0.3f)
        var strength = time / 2000f
        strength = if (strength > 1f) sqrt(strength) else strength * strength * strength
        strength *= 0.6f
        // AMLL makes the last word of a line stronger and slower.
        if (isLast) {
            strength *= 1.6f
            time *= 1.2f
        }
        if (finishBy != null) {
            // The last letter starts 0.4 of a swell after the first one.
            val room = maxOf(300L, finishBy - start).toFloat()
            time = min(time, room / (1f + 0.4f * (letters - 1) / maxOf(1, letters)))
        }
        length = time
        amount = min(1.2f, strength)
    }

    /** Position of one letter. Scale is a factor, the offsets are in ems, positive is right and up. */
    class Pose(
        val scale: Float,
        val x: Float,
        val y: Float,
        /** Opacity of the glow. */
        val glow: Float,
    )

    /**
     * [time] is the playback time, or the time the line ended at, with [sinceEndMs] counted from there.
     * [rise] is the height in ems the letter keeps afterwards.
     */
    fun pose(
        letter: Int,
        time: Long,
        sinceEndMs: Float,
        rise: Float,
        strength: Float,
        background: Boolean,
    ): Pose {
        // Letters start one after another.
        val own = (time - start).toFloat() - length / 2.5f / letters * letter

        var grown = own.coerceIn(0f, length)
        if (sinceEndMs > 0f && grown > 0f && grown < length) {
            // After the line ends the swell goes the shorter way back to rest, without peaking again.
            val forward = grown > length / 2f
            val remaining = if (forward) length - grown else grown
            val speed = maxOf(1f, remaining / SETTLE_MS)
            grown = (grown + (if (forward) 1f else -1f) * sinceEndMs * speed).coerceIn(0f, length)
        }
        val at = grown / length
        val swell =
            if (at < 0.5f) {
                RiseEase.transform((at * 2f).coerceIn(0f, 1f))
            } else {
                1f - FallEase.transform((at * 2f - 1f).coerceIn(0f, 1f))
            }
        val amountNow = amount * strength * swell

        // The lift runs 1.4 times longer and plays backwards once the line ends.
        val floatLength = length * 1.4f
        val lifted = ((own.coerceIn(0f, floatLength) - sinceEndMs) / floatLength).coerceIn(0f, 1f)
        val twice = if (background) 2f else 1f
        val bump = sin(lifted * PI.toFloat()) * 0.05f * twice * min(1f, strength)

        return Pose(
            scale = 1f + 0.1f * amountNow,
            x = -0.03f * amountNow * (letters / 2f - letter),
            y = 0.025f * amountNow + bump + lifted * rise,
            glow = swell * glow,
        )
    }
}
