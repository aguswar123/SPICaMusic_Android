// SPDX-License-Identifier: GPL-3.0-only
// Ported from Coda (AutoMixFadeEnvelope and fixedPlan, adapted from MeloX) in 2027.
package me.spica27.spicamusic.addons.ai

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Where a mix starts in the outgoing song and how long it lasts, in milliseconds. */
internal data class AutoMixPlan(
    val startMs: Long,
    val lengthMs: Long,
)

/**
 * Coda's plan without analysis. Smart mix has no analysis yet, so it follows "If analysis fails".
 * [nextDurationMs] is 0 when unknown. Null means: change songs normally.
 */
internal fun autoMixPlan(
    s: AutoMixSettings,
    durationMs: Long,
    positionMs: Long,
    nextDurationMs: Long,
): AutoMixPlan? {
    val smart = s.mode == AutoMixSettings.SMART
    if (smart && s.fallback == AutoMixSettings.FALLBACK_NORMAL) return null
    var wanted =
        if (smart && s.fallback == AutoMixSettings.FALLBACK_SHORT) 3_000L else (s.fixedSeconds * 1000).toLong()
    if (nextDurationMs > 0) wanted = min(wanted, max(nextDurationMs - 1_000, 1_000))
    // "End early": Coda counts one bar as 2 seconds while the tempo is unknown.
    val endMs = max(durationMs - if (smart) s.tailCutBars * 2_000L else 0L, 1_000L)
    // After a seek past the planned start, begin shortly after the current position.
    val startMs = max(endMs - wanted, positionMs + 1_500)
    val lastMs = if (startMs < endMs) endMs else durationMs
    val lengthMs = min(wanted, lastMs - startMs)
    return if (lengthMs >= 1_000) AutoMixPlan(startMs, lengthMs) else null
}

/** Volume of the outgoing and the incoming song at [progress] 0..1. */
internal fun autoMixGains(
    progress: Float,
    curve: Int,
): Pair<Float, Float> {
    val p = progress.coerceIn(0f, 1f)
    if (curve == AutoMixSettings.LINEAR) return 1f - p to p
    val smooth = p * p * (3f - 2f * p)
    if (curve == AutoMixSettings.SMOOTH) return 1f - smooth to smooth
    val angle = smooth * (PI.toFloat() / 2f)
    return cos(angle) to sin(angle)
}

/** Low, mid and high gain in dB of one song during the bass swap. */
internal data class AutoMixBands(
    val low: Float,
    val mid: Float,
    val high: Float,
)

/** Coda's equalizer envelope: the gains of the outgoing and the incoming song at [progress] 0..1. */
internal fun autoMixBands(progress: Float): Pair<AutoMixBands, AutoMixBands> {
    fun smooth(v: Float): Float {
        val x = v.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
    val p = progress.coerceIn(0f, 1f)
    val bassSwap = smooth((p - 0.24f) / 0.52f)
    val exit = smooth((p - 0.5f) / 0.5f)
    val entry = smooth(p / 0.48f)
    return AutoMixBands(-12f * bassSwap, -3.5f * exit, -1.5f * exit) to
        AutoMixBands(-12f * (1f - bassSwap), -2.5f * (1f - entry), -1f * (1f - entry))
}
