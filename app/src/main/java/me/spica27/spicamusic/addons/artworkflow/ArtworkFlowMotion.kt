// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from Coda's FluidBackgroundMotion and modified in 2026. Constants are unchanged.
package me.spica27.spicamusic.addons.artworkflow

import kotlin.math.exp
import kotlin.math.max

private const val BAND_COUNT = 6
private val RISE = doubleArrayOf(0.06, 0.06, 0.07, 0.07, 0.05, 0.05)
private val FALL = doubleArrayOf(0.32, 0.30, 0.34, 0.34, 0.26, 0.22)
private val SETTLE = doubleArrayOf(0.07, 0.07, 0.08, 0.08, 0.06, 0.06)
private const val FLOW_RATE = 1.47
private const val FLOW_BOOST = 0.55
private const val PULSE_BOOST = 0.16
private const val ACCENT_RISE = 0.05
private const val FLOOR = 0.12

/** How the flow moves over time. Music levels come from [ArtworkFlowSpectrum]. */
internal class ArtworkFlowMotion {
    var time = 0.0
        private set
    val bands = DoubleArray(BAND_COUNT)
    var energy = 0.0
        private set
    var pulse = 0.0
        private set
    var melodyPulse = 0.0
        private set
    var melody = 0.0
        private set
    var detail = 0.0
        private set
    private val envelopes = DoubleArray(BAND_COUNT)
    private var pulseTarget = 0.0
    private var melodyPulseTarget = 0.0

    /** True once every spot has come to rest, so a paused player can stop drawing. */
    val isAtRest: Boolean
        get() =
            energy < 0.001 && pulse < 0.001 && melodyPulse < 0.001 && melody < 0.001 && detail < 0.001 &&
                bands.all { it < 0.001 }

    fun advance(
        delta: Double,
        levels: DoubleArray,
        bassOnset: Double = 0.0,
        melodyOnset: Double = 0.0,
        flowing: Boolean = true,
        speed: Double = 1.0,
    ) {
        if (!delta.isFinite()) return
        val dt = delta.coerceIn(0.0, 0.1)
        if (dt <= 0.0) return

        fun unit(value: Double) = if (value.isFinite()) value.coerceIn(0.0, 1.0) else 0.0

        fun level(i: Int) = if (i < levels.size) unit(levels[i]) else 0.0

        pulseTarget = max(unit(bassOnset), pulseTarget * exp(-dt / 0.23))
        melodyPulseTarget = max(unit(melodyOnset), melodyPulseTarget * exp(-dt / 0.28))
        pulse += (pulseTarget - pulse) * (1 - exp(-dt / (if (pulseTarget > pulse) ACCENT_RISE else 0.08)))
        melodyPulse +=
            (melodyPulseTarget - melodyPulse) *
            (1 - exp(-dt / (if (melodyPulseTarget > melodyPulse) ACCENT_RISE else 0.08)))
        val melodic = level(2) * 0.35 + level(3) * 0.65
        melody += (melodic - melody) * (1 - exp(-dt / (if (melodic > melody) 0.22 else 0.65)))
        val treble = (level(4) + level(5)) * 0.5
        detail += (treble - detail) * (1 - exp(-dt / (if (treble > detail) 0.18 else 0.40)))
        if (flowing) time += dt * FLOW_RATE * speed * (1 + energy * FLOW_BOOST + pulse * PULSE_BOOST)

        var total = 0.0
        for (i in 0 until BAND_COUNT) {
            val target = max(0.0, level(i) - FLOOR) / (1 - FLOOR)
            val envelope = envelopes[i]
            val constant = if (target > envelope) RISE[i] else FALL[i]
            envelopes[i] = envelope + (target - envelope) * (1 - exp(-dt / constant))
            bands[i] += (envelopes[i] - bands[i]) * (1 - exp(-dt / SETTLE[i]))
            total += bands[i]
        }
        energy += (total / BAND_COUNT - energy) * (1 - exp(-dt / 0.8))
    }

    /** Drops every spot to rest at once (reduced motion). The flow keeps its place. */
    fun silence() {
        bands.fill(0.0)
        envelopes.fill(0.0)
        energy = 0.0
        pulse = 0.0
        melodyPulse = 0.0
        pulseTarget = 0.0
        melodyPulseTarget = 0.0
        melody = 0.0
        detail = 0.0
    }
}
