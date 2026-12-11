// SPDX-License-Identifier: GPL-3.0-only
package me.spica27.spicamusic.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    private val gains = FloatArray(10)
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
            nativeSetSound(handle, cppEq && state.eqEnabled, state.eqGains.toFloatArray(), active && state.clarity, state.clarityPreset)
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

    private external fun nativeSetSound(handle: Long, eq: Boolean, gains: FloatArray, clarity: Boolean, preset: Int)
}
