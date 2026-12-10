// SPDX-License-Identifier: GPL-3.0-only
package me.spica27.spicamusic.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ln
import me.spica27.spicamusic.dsp.NativeDspEngine
import me.spica27.spicamusic.dsp.PcmDspProcessor

/**
 * Runs LastWave's C++ EQ and clarity in front of the Rust engine when switched on.
 * Rust still handles loudness and the spectrum until they are ported.
 */
class CppDsp(
    private val rust: NativeDspEngine,
) : PcmDspProcessor {
    private val loaded =
        try {
            System.loadLibrary("spica_engine")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    private var handle = if (loaded) nativeCreate() else 0L
    private var supported = false
    private var applied: EngineSwitch.State? = null
    private var eqEnabled = false
    private val gains = FloatArray(SOURCE_HZ.size)
    private var scratch = ByteBuffer.allocateDirect(0)

    override val isAvailable: Boolean
        get() = rust.isAvailable

    @Synchronized
    override fun configure(
        sampleRate: Int,
        channelCount: Int,
        encoding: Int,
        maxFrames: Int,
        channelMask: Int,
    ): Boolean {
        val ok = rust.configure(sampleRate, channelCount, encoding, maxFrames, channelMask)
        // Media3 PCM encodings: 2 = 16-bit, 21 = 24-bit, 22 = 32-bit, 4 = float.
        val format =
            when (encoding) {
                2 -> 0
                21 -> 1
                22 -> 2
                4 -> 3
                else -> -1
            }
        supported = ok && handle != 0L && format >= 0 && channelCount in 1..2
        if (supported) {
            nativeConfigure(handle, sampleRate, channelCount, format, maxFrames)
            val bytes = maxFrames * channelCount * 4
            if (scratch.capacity() < bytes) {
                scratch = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
            }
        }
        apply()
        return ok
    }

    @Synchronized
    override fun process(input: ByteBuffer, output: ByteBuffer, byteCount: Int): Int {
        if (applied != EngineSwitch.state) apply()
        if (!supported || handle == 0L || applied?.engine != true || byteCount > scratch.capacity()) {
            return rust.process(input, output, byteCount)
        }
        scratch.clear()
        if (!nativeProcess(handle, input, scratch, input.position(), 0, byteCount)) {
            return rust.process(input, output, byteCount)
        }
        scratch.limit(byteCount)
        if (rust.process(scratch, output, byteCount) != byteCount) {
            output.duplicate().put(scratch)
        }
        return byteCount
    }

    @Synchronized
    override fun reset() {
        rust.reset()
        if (supported && handle != 0L) nativeReset(handle)
    }

    @Synchronized
    fun setEqEnabled(enabled: Boolean) {
        eqEnabled = enabled
        apply()
    }

    @Synchronized
    fun setEqBandGain(band: Int, gainDb: Float) {
        if (band !in gains.indices) return
        gains[band] = gainDb.coerceIn(-12f, 12f)
        rust.setEqBandGain(band, gainDb)
        apply()
    }

    @Synchronized
    fun setAllEqBands(values: FloatArray) {
        if (values.size != gains.size) return
        for (i in gains.indices) gains[i] = values[i].coerceIn(-12f, 12f)
        rust.setAllEqBands(values)
        apply()
    }

    @Synchronized
    fun close() {
        if (handle != 0L) nativeDestroy(handle)
        handle = 0L
        supported = false
    }

    private fun apply() {
        val state = EngineSwitch.state
        applied = state
        val active = supported && handle != 0L && state.engine
        val cppEq = active && state.equalizer
        rust.setEqEnabled(eqEnabled && !cppEq)
        if (handle != 0L) {
            nativeSetSound(handle, eqEnabled && cppEq, toLastWaveBands(), active && state.clarity)
        }
    }

    /** Maps SPICa's 10 bands onto LastWave's 15 bands (linear on a log-frequency scale). */
    private fun toLastWaveBands(): FloatArray =
        FloatArray(TARGET_HZ.size) { i ->
            val hz = TARGET_HZ[i]
            val upper = SOURCE_HZ.indexOfFirst { it >= hz }
            when {
                upper == 0 -> gains.first()
                upper < 0 -> gains.last()
                else -> {
                    val t = ln(hz / SOURCE_HZ[upper - 1]) / ln(SOURCE_HZ[upper] / SOURCE_HZ[upper - 1])
                    gains[upper - 1] + (gains[upper] - gains[upper - 1]) * t
                }
            }
        }

    private external fun nativeCreate(): Long

    private external fun nativeDestroy(handle: Long)

    private external fun nativeConfigure(handle: Long, sampleRate: Int, channels: Int, format: Int, maxFrames: Int)

    private external fun nativeProcess(
        handle: Long,
        input: ByteBuffer,
        output: ByteBuffer,
        inputOffset: Int,
        outputOffset: Int,
        byteCount: Int,
    ): Boolean

    private external fun nativeReset(handle: Long)

    private external fun nativeSetSound(handle: Long, eq: Boolean, gains: FloatArray, clarity: Boolean)

    private companion object {
        val SOURCE_HZ = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val TARGET_HZ =
            floatArrayOf(25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f, 1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 16000f)
    }
}
