// SPDX-License-Identifier: GPL-3.0-only
package me.spica27.spicamusic.engine

import androidx.media3.common.Format
import com.lastwave.app.playback.LoudnessMode
import com.lastwave.app.playback.LoudnessStage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.MutableStateFlow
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
    private var floats = ByteBuffer.allocateDirect(0)
    private var sampleRate = 0
    private var channels = 0
    private var sampleBytes = 2
    private var sourceFormat = -1
    private var floatOutput = false
    private var maxFrames = 0
    private var channelMask = -1
    private var spicaLoudness = false
    private var appliedLoudness = LoudnessMode.OFF
    private val albumKey = MutableStateFlow<String?>(null)
    private val loudness = LoudnessStage(EngineSwitch.loudness, albumKey)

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
        sourceFormat = format
        floatOutput = false
        this.maxFrames = maxFrames
        this.channelMask = channelMask
        if (supported) {
            nativeConfigure(handle, sampleRate, channelCount, format)
            this.sampleRate = sampleRate
            channels = channelCount
            sampleBytes = intArrayOf(2, 3, 4, 4)[format]
            val floatBytes = maxFrames * channelCount * 4
            if (floats.capacity() < floatBytes) {
                floats = ByteBuffer.allocateDirect(floatBytes).order(ByteOrder.nativeOrder())
            }
            val bytes = maxFrames * channelCount * 4
            if (scratch.capacity() < bytes) {
                scratch = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
            }
        }
        apply()
        return ok
    }

    /** LastWave keeps its output in float. Only needed when the source is not float already. */
    @Synchronized
    override fun preferFloatOutput(): Boolean {
        val state = EngineSwitch.state
        return supported && state.engine && state.hiRes && sourceFormat != FLOAT
    }

    @Synchronized
    override fun useFloatOutput(enabled: Boolean) {
        if (!enabled || !supported) return
        // The Rust stage runs last, so it has to read and write float too.
        rust.configure(sampleRate, channels, MEDIA3_FLOAT, maxFrames, channelMask)
        // The sink now expects float even if Rust refused; processFloat then skips it.
        floatOutput = true
        apply()
    }

    /** Float output keeps this path even if the engine is switched off mid-song. */
    private fun processFloat(input: ByteBuffer, output: ByteBuffer, byteCount: Int): Int {
        val active = applied?.engine == true
        floats.clear()
        if (!nativeProcess(handle, input, floats, input.position(), byteCount, active)) return -1
        floats.limit(byteCount / sampleBytes * 4)
        if (active) loudness.process(floats, channels, sampleRate)
        val bytes = floats.limit()
        if (rust.process(floats, output, bytes) != bytes) output.duplicate().put(floats.duplicate())
        if (rust.isFftEnabled.value) nativeSpectrumPush(handle, output, output.position(), bytes, true)
        return byteCount
    }

    @Synchronized
    override fun process(input: ByteBuffer, output: ByteBuffer, byteCount: Int): Int {
        if (applied != EngineSwitch.state || appliedLoudness != EngineSwitch.loudness.value.mode) apply()
        if (floatOutput && handle != 0L) return processFloat(input, output, byteCount)
        if (!supported || handle == 0L || applied?.engine != true || byteCount > scratch.capacity()) {
            return rust.process(input, output, byteCount)
        }
        floats.clear()
        if (!nativeProcess(handle, input, floats, input.position(), byteCount, true)) {
            return rust.process(input, output, byteCount)
        }
        // LastWave order: loudness runs on the float output of the DSP.
        floats.limit(byteCount / sampleBytes * 4)
        loudness.process(floats, channels, sampleRate)
        scratch.clear()
        nativePack(handle, floats, scratch, byteCount)
        scratch.limit(byteCount)
        if (rust.process(scratch, output, byteCount) != byteCount) {
            output.duplicate().put(scratch)
        }
        if (rust.isFftEnabled.value) nativeSpectrumPush(handle, output, output.position(), byteCount, false)
        return byteCount
    }

    @Synchronized
    override fun beginTrack(format: Format) {
        loudness.beginTrack(format)
    }

    /** SPICa's own loudness switch. Paused while LastWave loudness is in use. */
    @Synchronized
    fun setLoudnessEnabled(enabled: Boolean) {
        spicaLoudness = enabled
        apply()
    }

    fun setAlbum(album: String?) {
        albumKey.value = album?.trim()?.lowercase()?.takeIf(String::isNotEmpty)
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
        rust.setSpectrumSource(null)
        if (handle != 0L) nativeDestroy(handle)
        handle = 0L
        supported = false
    }

    private fun apply() {
        val state = EngineSwitch.state
        applied = state
        val active = supported && handle != 0L && state.engine
        val cppEq = active && state.equalizer
        rust.setSpectrumSource(if (active) CppSpectrum else null)
        rust.setEqEnabled(eqEnabled && !cppEq)
        appliedLoudness = EngineSwitch.loudness.value.mode
        rust.setLoudnessEnabled(spicaLoudness && !(active && appliedLoudness != LoudnessMode.OFF))
        if (handle != 0L) {
            nativeSetSound(handle, cppEq && state.eqEnabled, state.eqGains.toFloatArray(), active && state.clarity, state.clarityPreset)
        }
    }

    private external fun nativeCreate(): Long

    private external fun nativeDestroy(handle: Long)

    private external fun nativeConfigure(handle: Long, sampleRate: Int, channels: Int, format: Int)

    private external fun nativeProcess(
        handle: Long,
        input: ByteBuffer,
        floats: ByteBuffer,
        inputOffset: Int,
        byteCount: Int,
        runDsp: Boolean,
    ): Boolean

    private external fun nativePack(handle: Long, floats: ByteBuffer, output: ByteBuffer, byteCount: Int)

    private external fun nativeReset(handle: Long)

    private external fun nativeSpectrumPush(handle: Long, output: ByteBuffer, offset: Int, byteCount: Int, isFloat: Boolean)

    private external fun nativeSetSound(handle: Long, eq: Boolean, gains: FloatArray, clarity: Boolean, preset: Int)

    private companion object {
        const val FLOAT = 3
        const val MEDIA3_FLOAT = 4
    }
}
