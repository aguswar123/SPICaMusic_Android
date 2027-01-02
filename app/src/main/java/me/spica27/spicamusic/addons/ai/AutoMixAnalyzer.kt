// SPDX-License-Identifier: GPL-3.0-only
// The window by window analysis and merging of Coda (adapted from MeloX).
package me.spica27.spicamusic.addons.ai

import android.content.ContentUris
import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.engine.BeatNet
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext

/** BeatNet's tempo of a whole song. */
internal data class SongBeat(
    val bpm: Double,
    val confidence: Double,
)

/** One model's answer and the time it needed. */
internal data class Timed<T>(
    val result: Result<T>,
    val tookMs: Long,
)

/** [beatThis] is null while its model is not downloaded. */
internal data class SongAnalysis(
    val decodeMs: Long,
    val beatNet: Timed<SongBeat>,
    val beatThis: Timed<BeatGrid>?,
)

/**
 * Decodes a song once and gives the audio to BeatNet (32 second windows, like Coda) and, when
 * downloaded, to Beat This!. One song at a time. Results are kept until the app closes.
 */
internal object AutoMixAnalyzer {
    private const val WINDOW_SECONDS = 32
    private const val WEIGHTS = "automix/beatnet_weights.bin"
    private const val STALL_MS = 10_000L
    private const val WAIT_US = 10_000L

    // Beat This! needs the whole song in memory.
    private const val MAX_SECONDS = 12 * 60

    private val cache = ConcurrentHashMap<Pair<Long, Boolean>, SongAnalysis>()
    private val mutex = Mutex()

    suspend fun analyze(
        context: Context,
        song: Song,
        onProgress: (Int) -> Unit,
    ): SongAnalysis =
        mutex.withLock {
            val key = song.mediaStoreId to AutoMixModel.isReady(context)
            cache[key] ?: withContext(Dispatchers.Default) {
                val job = coroutineContext
                run(context, song, key.second, job, onProgress).also {
                    // A failure is tried again next time.
                    if (it.beatNet.result.isSuccess && it.beatThis?.result?.isFailure != true) cache[key] = it
                }
            }
        }

    private fun run(
        context: Context,
        song: Song,
        useBeatThis: Boolean,
        job: CoroutineContext,
        onProgress: (Int) -> Unit,
    ): SongAnalysis {
        val startedAt = SystemClock.elapsedRealtime()
        val beatNet = Windows(context.assets.open(WEIGHTS).use { it.readBytes() })
        val audio = ArrayList<FloatArray>()
        var beatNetMs = 0L
        var beatThisMs = 0L
        var beatNetError: Throwable? = null
        var beatThisError: Throwable? = null

        decode(context, song, job, onProgress) { samples, count, rate ->
            var from = SystemClock.elapsedRealtime()
            if (beatNetError == null) {
                runCatching { beatNet.add(samples, count, rate) }.onFailure { beatNetError = it }
                beatNetMs += SystemClock.elapsedRealtime() - from
            }
            if (useBeatThis && beatThisError == null) {
                from = SystemClock.elapsedRealtime()
                runCatching {
                    check(audio.size * WINDOW_SECONDS < MAX_SECONDS) { "The song is too long." }
                    audio.add(BeatNet.resample(samples, count, rate) ?: error("Could not convert the audio."))
                }.onFailure { beatThisError = it }
                beatThisMs += SystemClock.elapsedRealtime() - from
            }
        }
        val decodeMs = SystemClock.elapsedRealtime() - startedAt - beatNetMs - beatThisMs

        val first = Timed(beatNetError?.let { Result.failure<SongBeat>(it) } ?: runCatching { beatNet.finish() }, beatNetMs)
        job.ensureActive()
        var second: Timed<BeatGrid>? = null
        if (useBeatThis) {
            val from = SystemClock.elapsedRealtime()
            val result =
                beatThisError?.let { Result.failure<BeatGrid>(it) }
                    ?: runCatching {
                        val whole = FloatArray(audio.sumOf { it.size })
                        var at = 0
                        for (piece in audio) {
                            piece.copyInto(whole, at)
                            at += piece.size
                        }
                        audio.clear()
                        BeatThis.track(AutoMixModel.file(context).absolutePath, whole) { job.ensureActive() }
                    }
            job.ensureActive()
            second = Timed(result, beatThisMs + SystemClock.elapsedRealtime() - from)
        }
        return SongAnalysis(decodeMs, first, second)
    }

    /** Calls [onWindow] with mono samples, their count and rate, at most 32 seconds each time. */
    private fun decode(
        context: Context,
        song: Song,
        job: CoroutineContext,
        onProgress: (Int) -> Unit,
        onWindow: (FloatArray, Int, Int) -> Unit,
    ) {
        val startedAt = SystemClock.elapsedRealtime()
        val collector = Collector(onWindow)
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.mediaStoreId)
            extractor.setDataSource(context, uri, null)
            val track =
                (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                } ?: error("No audio track found.")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val decoder =
                runCatching { MediaCodec.createDecoderByType(mime) }
                    .getOrElse { error("This phone cannot decode $mime for analysis.") }
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var movedAt = startedAt
            var percent = 0
            while (true) {
                job.ensureActive()
                // Give the decoder everything it can take before waiting for its output.
                while (!inputDone) {
                    val index = decoder.dequeueInputBuffer(0)
                    if (index < 0) break
                    val buffer = checkNotNull(decoder.getInputBuffer(index))
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        decoder.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                    movedAt = SystemClock.elapsedRealtime()
                }
                val index = decoder.dequeueOutputBuffer(info, WAIT_US)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val output = decoder.outputFormat
                    rate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    encoding =
                        if (output.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            output.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        } else {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                } else if (index >= 0) {
                    if (info.size > 0) {
                        val buffer = checkNotNull(decoder.getOutputBuffer(index))
                        buffer.limit(info.offset + info.size).position(info.offset)
                        collector.add(buffer.slice().order(ByteOrder.nativeOrder()), encoding, channels, rate)
                    }
                    decoder.releaseOutputBuffer(index, false)
                    movedAt = SystemClock.elapsedRealtime()
                    if (song.duration > 0) {
                        val now = (info.presentationTimeUs / 10 / song.duration).toInt().coerceIn(0, 99)
                        if (now > percent) {
                            percent = now
                            onProgress(now)
                        }
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
                if (SystemClock.elapsedRealtime() - movedAt > STALL_MS) error("The decoder stopped responding.")
            }
            collector.finish()
        } finally {
            runCatching { codec?.stop() }
            codec?.release()
            extractor.release()
        }
    }

    /** Turns decoder output into mono windows. */
    private class Collector(
        private val onWindow: (FloatArray, Int, Int) -> Unit,
    ) {
        private var samples = FloatArray(0)
        private var filled = 0
        private var rate = 0
        private var total = 0L

        fun add(
            pcm: ByteBuffer,
            encoding: Int,
            channels: Int,
            sampleRate: Int,
        ) {
            val width =
                when (encoding) {
                    AudioFormat.ENCODING_PCM_16BIT -> 2
                    AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
                    AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 4
                    else -> error("Unsupported decoder output (encoding $encoding).")
                }
            check(channels > 0 && sampleRate > 0) { "The decoder gave no audio format." }
            if (sampleRate != rate) {
                if (filled > 0) flush()
                rate = sampleRate
                samples = FloatArray(sampleRate * WINDOW_SECONDS)
            }
            var at = 0
            repeat(pcm.limit() / (width * channels)) {
                var sum = 0f
                repeat(channels) {
                    sum +=
                        when (encoding) {
                            AudioFormat.ENCODING_PCM_16BIT -> pcm.getShort(at) / 32768f
                            AudioFormat.ENCODING_PCM_24BIT_PACKED ->
                                (
                                    (pcm.get(at).toInt() and 0xFF) or
                                        ((pcm.get(at + 1).toInt() and 0xFF) shl 8) or
                                        (pcm.get(at + 2).toInt() shl 16)
                                ) / 8388608f
                            AudioFormat.ENCODING_PCM_32BIT -> pcm.getInt(at) / 2147483648f
                            else -> pcm.getFloat(at)
                        }
                    at += width
                }
                samples[filled++] = sum / channels
                if (filled == samples.size) flush()
            }
        }

        private fun flush() {
            total += filled
            onWindow(samples, filled, rate)
            filled = 0
        }

        fun finish() {
            if (filled > 0) flush()
            check(total > 0) { "The song decoded to no audio." }
        }
    }

    /** BeatNet on each window, merged as Coda does. */
    private class Windows(
        private val weights: ByteArray,
    ) {
        private var bpmSum = 0.0
        private var bpmWeight = 0.0
        private var confidenceSum = 0.0
        private var seconds = 0.0

        fun add(
            samples: FloatArray,
            count: Int,
            rate: Int,
        ) {
            val result = BeatNet.analyze(weights, samples, count, rate) ?: error("The beat model could not run.")
            val covered = count.toDouble() / rate
            val confidence = result[1].toDouble().coerceIn(0.0, 1.0)
            val weight = covered * (0.25 + confidence * 0.75)
            bpmSum += result[0] * weight
            bpmWeight += weight
            confidenceSum += confidence * covered
            seconds += covered
        }

        fun finish(): SongBeat {
            check(seconds > 0) { "The song decoded to no audio." }
            return SongBeat(bpmSum / bpmWeight, confidenceSum / seconds)
        }
    }
}
