// SPDX-License-Identifier: AGPL-3.0-or-later
// Band analysis and onset detection ported from Coda (AudioSpectrum.swift) and modified in 2026.
package me.spica27.spicamusic.addons.artworkflow

import androidx.media3.common.C
import me.spica27.spicamusic.dsp.PcmTap
import me.spica27.spicamusic.dsp.PcmTaps
import java.io.Closeable
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val SIZE = 1024
private const val HOP = SIZE / 2
private const val BINS = SIZE / 2
private const val BARS = 4
private const val BANDS = 6
private const val TOTAL = BARS + BANDS

/** Low Hz, high Hz, floor dB, ceiling dB. Four bar bands (for onsets), then six background bands. */
private val EDGES =
    arrayOf(
        floatArrayOf(60f, 250f, -44f, -20f),
        floatArrayOf(250f, 800f, -46f, -26f),
        floatArrayOf(800f, 2500f, -62f, -36f),
        floatArrayOf(2500f, 8000f, -72f, -50f),
        floatArrayOf(40f, 120f, -44f, -18f),
        floatArrayOf(120f, 300f, -44f, -20f),
        floatArrayOf(300f, 800f, -46f, -26f),
        floatArrayOf(800f, 2000f, -60f, -34f),
        floatArrayOf(2000f, 5000f, -68f, -44f),
        floatArrayOf(5000f, 12000f, -76f, -54f),
    )

private class SpectrumFrame(
    val timeUs: Long,
    val levels: FloatArray,
    val bass: Float,
    val melody: Float,
)

private class Onset {
    private var average = 0f
    private var deviation = 0f
    private var cooldown = 0f
    private var primed = false

    fun advance(
        flux: Float,
        audible: Boolean,
        delta: Float,
    ): Float {
        cooldown = max(0f, cooldown - delta)
        if (!primed) {
            primed = true
            average = flux
            return 0f
        }
        val threshold = max(0.012f, average + deviation * 1.5f)
        val onset =
            if (audible && cooldown == 0f && flux > threshold) {
                min(1f, (flux - threshold) / max(0.05f, threshold * 2))
            } else {
                0f
            }
        val coefficient = 1 - exp(-delta / 0.45f)
        deviation += (abs(flux - average) - deviation) * coefficient
        average += (flux - average) * coefficient
        if (onset > 0) cooldown = 0.08f
        return onset
    }
}

/** The analyzer. Audio comes in on the playback thread; screens read through [open]. */
internal object ArtworkFlowSpectrum : PcmTap {
    private const val KEEP = 600

    private val frames = ArrayDeque<SpectrumFrame>()
    private var readers = 0

    @Volatile private var positionUs = Long.MIN_VALUE

    @Volatile private var positionNanos = 0L

    @Volatile private var resetPending = true

    /** Goes up each time the player's clock starts again, so readers forget old times. */
    @Volatile private var generation = 0

    // Playback thread only.
    private val ring = FloatArray(SIZE)
    private var fill = 0
    private var hops = 0
    private var rate = 0
    private val window = FloatArray(SIZE) { (0.8165 * (1 - cos(2 * PI * it / SIZE))).toFloat() }
    private val real = FloatArray(SIZE)
    private val imaginary = FloatArray(SIZE)
    private val magnitudes = FloatArray(BINS)
    private val compressed = FloatArray(BINS)
    private val previous = FloatArray(BINS)
    private val levels = FloatArray(TOTAL)
    private val high = FloatArray(TOTAL)
    private val low = FloatArray(TOTAL)
    private val detectors = Array(BARS) { Onset() }

    /** One screen's view of the music. Close it when the screen stops drawing. */
    class Reader : Closeable {
        private var lastUs = Long.MIN_VALUE
        private var heardNanos = 0L
        private var seenGeneration = generation
        private val current = FloatArray(BANDS)
        val levels = DoubleArray(BANDS)
        var bass = 0.0
            private set
        var melody = 0.0
            private set

        /** Takes everything that has become audible since the last call. */
        fun update() {
            bass = 0.0
            melody = 0.0
            val now = System.nanoTime()
            val position = positionUs
            if (seenGeneration != generation) {
                seenGeneration = generation
                lastUs = Long.MIN_VALUE
            }
            if (position != Long.MIN_VALUE) {
                val estimate = position + ((now - positionNanos) / 1000).coerceIn(0L, 100_000L)
                // The clock went back without a flush (next song, repeat): start over.
                if (lastUs != Long.MIN_VALUE && lastUs > estimate + 1_000_000L) lastUs = Long.MIN_VALUE
                synchronized(frames) {
                    for (frame in frames) {
                        if (frame.timeUs > estimate) break
                        if (frame.timeUs <= lastUs) continue
                        lastUs = frame.timeUs
                        heardNanos = now
                        frame.levels.copyInto(current)
                        // Old peaks are dropped, as Coda does after 150 ms.
                        if (estimate - frame.timeUs <= 150_000) {
                            bass = max(bass, frame.bass.toDouble())
                            melody = max(melody, frame.melody.toDouble())
                        }
                    }
                }
            }
            val live = now - heardNanos < 200_000_000L
            for (i in levels.indices) levels[i] = if (live) current[i].toDouble() else 0.0
        }

        override fun close() {
            synchronized(frames) {
                readers--
                if (readers <= 0) {
                    readers = 0
                    PcmTaps.tap = null
                    frames.clear()
                    positionUs = Long.MIN_VALUE
                }
            }
        }
    }

    fun open(): Reader {
        synchronized(frames) {
            if (readers++ == 0) {
                resetPending = true
                PcmTaps.tap = this
            }
        }
        return Reader()
    }

    override fun onPosition(positionUs: Long) {
        // The sink reports a huge negative number until it knows where it is.
        if (positionUs == Long.MIN_VALUE) return
        this.positionUs = positionUs
        positionNanos = System.nanoTime()
    }

    override fun onFlush() {
        synchronized(frames) {
            frames.clear()
            generation++
        }
        positionUs = Long.MIN_VALUE
        resetPending = true
    }

    override fun onPcm(
        data: ByteBuffer,
        encoding: Int,
        channels: Int,
        sampleRate: Int,
        timeUs: Long,
    ) {
        val width =
            when (encoding) {
                C.ENCODING_PCM_8BIT -> 1
                C.ENCODING_PCM_16BIT -> 2
                C.ENCODING_PCM_24BIT -> 3
                C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
                else -> return
            }
        if (channels <= 0 || sampleRate <= 0) return
        if (resetPending || sampleRate != rate) reset(sampleRate)
        val step = width * channels
        var at = data.position()
        var index = 0
        while (at + step <= data.limit()) {
            var sample = sampleAt(data, at, encoding)
            // Stereo (and the first two of more channels) are averaged.
            if (channels > 1) sample = (sample + sampleAt(data, at + width, encoding)) * 0.5f
            ring[fill++] = if (sample.isFinite()) sample else 0f
            at += step
            index++
            if (fill == SIZE) {
                val multiplier = if (rate > 60_000) max(1, (rate / 48_000f).roundToInt()) else 1
                if (++hops >= multiplier) {
                    analyze(HOP * hops, timeUs + index * 1_000_000L / rate)
                    hops = 0
                }
                ring.copyInto(ring, 0, HOP, SIZE)
                fill = HOP
            }
        }
    }

    private fun sampleAt(
        data: ByteBuffer,
        at: Int,
        encoding: Int,
    ): Float =
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> data.getFloat(at)
            C.ENCODING_PCM_16BIT -> data.getShort(at) / 32768f
            C.ENCODING_PCM_32BIT -> data.getInt(at) / 2147483648f
            C.ENCODING_PCM_24BIT ->
                (
                    (data.get(at).toInt() and 0xFF) or
                        ((data.get(at + 1).toInt() and 0xFF) shl 8) or
                        (data.get(at + 2).toInt() shl 16)
                ) / 8388608f
            else -> ((data.get(at).toInt() and 0xFF) - 128) / 128f
        }

    private fun reset(sampleRate: Int) {
        resetPending = false
        rate = sampleRate
        fill = 0
        hops = 0
        previous.fill(0f)
        levels.fill(0f)
        for (i in 0 until BARS) detectors[i] = Onset()
        for (i in 0 until TOTAL) {
            low[i] = EDGES[i][2]
            high[i] = EDGES[i][3]
        }
    }

    private fun analyze(
        blockFrames: Int,
        timeUs: Long,
    ) {
        for (i in 0 until SIZE) {
            real[i] = ring[i] * window[i]
            imaginary[i] = 0f
        }
        transform()
        for (i in 0 until BINS) {
            magnitudes[i] = sqrt(real[i] * real[i] + imaginary[i] * imaginary[i]) / SIZE
            compressed[i] = ln1p(magnitudes[i] * 1000f)
        }
        val dt = blockFrames.toFloat() / rate
        val attack = 1 - exp(-dt / 0.03f)
        val release = 1 - exp(-dt / 0.16f)
        val rise = 1 - exp(-dt / 0.15f)
        val fall = 1 - exp(-dt / 0.5f)
        val binWidth = rate.toFloat() / SIZE
        var bass = 0f
        var melody = 0f
        for (i in 0 until TOTAL) {
            val first = max(1, (EDGES[i][0] / binWidth).toInt())
            val last = min(BINS - 1, (EDGES[i][1] / binWidth).toInt())
            if (last < first) continue
            val count = last - first + 1
            var sum = 0f
            for (bin in first..last) sum += magnitudes[bin]
            val db = 20 * (ln(max(sum / count, 1e-9f)) / ln(10f))

            if (i < BARS) {
                var flux = 0f
                for (bin in first..last) flux += max(0f, compressed[bin] - previous[bin])
                val onset = detectors[i].advance(flux / count, db > -70f, dt)
                if (i == 0) bass = max(bass, onset)
                if (i == 1 || i == 2) melody = max(melody, onset)
            }

            // The dB window follows what this band is really doing.
            var top = high[i]
            var bottom = low[i]
            if (db > -95f) {
                if (db > top) top += (db - top) * rise else top -= dt
                if (db < bottom) bottom += (db - bottom) * fall else bottom += dt
                if (top - bottom > 42f) bottom = top - 42f
                if (top - bottom < 6f) {
                    val middle = (top + bottom) * 0.5f
                    top = middle + 3f
                    bottom = middle - 3f
                }
            }
            high[i] = top
            low[i] = bottom
            val target = if (top > -70f) ((db - bottom) / (top - bottom)).coerceIn(0f, 1f) else 0f
            levels[i] += (target - levels[i]) * (if (target > levels[i]) attack else release)
        }
        compressed.copyInto(previous)
        synchronized(frames) {
            // Times that go backwards belong to a new stream; older frames would block it.
            val newest = frames.lastOrNull()
            if (newest != null && timeUs < newest.timeUs) {
                frames.clear()
                generation++
            }
            frames.addLast(SpectrumFrame(timeUs, levels.copyOfRange(BARS, TOTAL), bass, melody))
            while (frames.size > KEEP) frames.removeFirst()
        }
    }

    /** In-place radix-2 FFT of [real] and [imaginary]. */
    private fun transform() {
        var j = 0
        for (i in 1 until SIZE) {
            var bit = SIZE shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                real[i] = real[j].also { real[j] = real[i] }
                imaginary[i] = imaginary[j].also { imaginary[j] = imaginary[i] }
            }
        }
        var length = 2
        while (length <= SIZE) {
            val angle = -2 * PI / length
            val stepReal = cos(angle).toFloat()
            val stepImaginary = sin(angle).toFloat()
            var start = 0
            while (start < SIZE) {
                var wr = 1f
                var wi = 0f
                for (k in 0 until length / 2) {
                    val a = start + k
                    val b = a + length / 2
                    val tr = real[b] * wr - imaginary[b] * wi
                    val ti = real[b] * wi + imaginary[b] * wr
                    real[b] = real[a] - tr
                    imaginary[b] = imaginary[a] - ti
                    real[a] += tr
                    imaginary[a] += ti
                    val next = wr * stepReal - wi * stepImaginary
                    wi = wr * stepImaginary + wi * stepReal
                    wr = next
                }
                start += length
            }
            length = length shl 1
        }
    }
}
