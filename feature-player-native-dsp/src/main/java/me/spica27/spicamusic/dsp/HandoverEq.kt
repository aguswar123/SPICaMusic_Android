// SPDX-License-Identifier: GPL-3.0-only
// The three bands of Coda's hand-over EQ (adapted from MeloX), as RBJ peaking filters.
package me.spica27.spicamusic.dsp

import androidx.media3.common.C
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

/**
 * Low, mid and high gains for one player, used only while AutoMix mixes. With all gains at 0 the
 * audio is not touched. [setGains] is called from the main thread, the rest from the audio thread.
 */
class HandoverEq {
    @Volatile private var gains = FLAT

    /** Frames filtered so far, so a test can tell whether the filter really ran. */
    @Volatile var filteredFrames = 0L
        private set

    private var designed: FloatArray? = null
    private var designedRate = 0

    // b0, b1, b2, a1, a2 for each band.
    private val k = DoubleArray(BANDS * 5)
    private var state = DoubleArray(0)

    fun setGains(
        low: Float,
        mid: Float,
        high: Float,
    ) {
        gains = if (low == 0f && mid == 0f && high == 0f) FLAT else floatArrayOf(low, mid, high)
    }

    fun reset() {
        state.fill(0.0)
    }

    /** Filters [size] bytes of interleaved little-endian PCM from the start of [buffer], in place. */
    fun process(
        buffer: ByteBuffer,
        size: Int,
        encoding: Int,
        channels: Int,
        sampleRate: Int,
    ) {
        val now = gains
        if (now === FLAT) {
            if (designed != null) {
                designed = null
                reset()
            }
            return
        }
        val width =
            when (encoding) {
                C.ENCODING_PCM_16BIT -> 2
                C.ENCODING_PCM_24BIT -> 3
                C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
                else -> return
            }
        if (channels <= 0 || sampleRate <= 0) return
        if (state.size != channels * BANDS * 2) state = DoubleArray(channels * BANDS * 2)
        if (designed !== now || designedRate != sampleRate) design(now, sampleRate)
        val frames = size / (width * channels)
        var at = 0
        repeat(frames) {
            for (channel in 0 until channels) {
                var x =
                    when (encoding) {
                        C.ENCODING_PCM_16BIT -> buffer.getShort(at) / 32768.0
                        C.ENCODING_PCM_24BIT ->
                            (
                                (buffer.get(at).toInt() and 0xFF) or
                                    ((buffer.get(at + 1).toInt() and 0xFF) shl 8) or
                                    (buffer.get(at + 2).toInt() shl 16)
                            ) / 8388608.0
                        C.ENCODING_PCM_32BIT -> buffer.getInt(at) / 2147483648.0
                        else -> buffer.getFloat(at).toDouble()
                    }
                for (band in 0 until BANDS) {
                    val c = band * 5
                    val z = (channel * BANDS + band) * 2
                    val y = k[c] * x + state[z]
                    state[z] = k[c + 1] * x - k[c + 3] * y + state[z + 1]
                    state[z + 1] = k[c + 2] * x - k[c + 4] * y
                    x = y
                }
                when (encoding) {
                    C.ENCODING_PCM_16BIT ->
                        buffer.putShort(at, (x * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
                    C.ENCODING_PCM_24BIT -> {
                        val v = (x * 8388608.0).coerceIn(-8388608.0, 8388607.0).toInt()
                        buffer.put(at, v.toByte())
                        buffer.put(at + 1, (v shr 8).toByte())
                        buffer.put(at + 2, (v shr 16).toByte())
                    }
                    C.ENCODING_PCM_32BIT ->
                        buffer.putInt(at, (x * 2147483648.0).coerceIn(-2147483648.0, 2147483647.0).toInt())
                    else -> buffer.putFloat(at, x.toFloat())
                }
                at += width
            }
        }
        filteredFrames += frames
    }

    private fun design(
        values: FloatArray,
        sampleRate: Int,
    ) {
        for (band in 0 until BANDS) {
            val a = 10.0.pow(values[band] / 40.0)
            val w = 2.0 * PI * minOf(FREQUENCIES[band], sampleRate * 0.45) / sampleRate
            val alpha = sin(w) * sinh(ln(2.0) / 2.0 * BANDWIDTH_OCTAVES * w / sin(w))
            val a0 = 1.0 + alpha / a
            val c = band * 5
            k[c] = (1.0 + alpha * a) / a0
            k[c + 1] = -2.0 * cos(w) / a0
            k[c + 2] = (1.0 - alpha * a) / a0
            k[c + 3] = -2.0 * cos(w) / a0
            k[c + 4] = (1.0 - alpha / a) / a0
        }
        designed = values
        designedRate = sampleRate
    }

    private companion object {
        const val BANDS = 3
        const val BANDWIDTH_OCTAVES = 1.4
        val FREQUENCIES = doubleArrayOf(120.0, 1_500.0, 7_000.0)
        val FLAT = FloatArray(BANDS)
    }
}
