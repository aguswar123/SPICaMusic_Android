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

/** The tempo of a whole song, and how long it took to find it. */
internal data class SongBeat(
    val bpm: Double,
    val confidence: Double,
    val tookMs: Long,
)

/**
 * Decodes a song and runs BeatNet on each 32 second window, like Coda. One song at a time.
 * Results are kept until the app closes; saving them on the phone comes later.
 */
internal object AutoMixAnalyzer {
    private const val WINDOW_SECONDS = 32
    private const val WEIGHTS = "automix/beatnet_weights.bin"
    private const val STALL_MS = 10_000L
    private const val WAIT_US = 10_000L

    private val cache = ConcurrentHashMap<Long, SongBeat>()
    private val mutex = Mutex()

    suspend fun analyze(
        context: Context,
        song: Song,
        onProgress: (Int) -> Unit,
    ): SongBeat =
        cache[song.mediaStoreId] ?: mutex.withLock {
            cache[song.mediaStoreId] ?: withContext(Dispatchers.Default) {
                decode(context, song, coroutineContext, onProgress).also { cache[song.mediaStoreId] = it }
            }
        }

    private fun decode(
        context: Context,
        song: Song,
        job: CoroutineContext,
        onProgress: (Int) -> Unit,
    ): SongBeat {
        val startedAt = SystemClock.elapsedRealtime()
        val windows = Windows(context.assets.open(WEIGHTS).use { it.readBytes() })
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
                if (!inputDone) {
                    val index = decoder.dequeueInputBuffer(WAIT_US)
                    if (index >= 0) {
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
                        windows.add(buffer.slice().order(ByteOrder.nativeOrder()), encoding, channels, rate)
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
            val (bpm, confidence) = windows.finish()
            return SongBeat(bpm, confidence, SystemClock.elapsedRealtime() - startedAt)
        } finally {
            runCatching { codec?.stop() }
            codec?.release()
            extractor.release()
        }
    }

    /** Collects mono samples and analyzes every full window. */
    private class Windows(
        private val weights: ByteArray,
    ) {
        private var samples = FloatArray(0)
        private var filled = 0
        private var rate = 0
        private var bpmSum = 0.0
        private var bpmWeight = 0.0
        private var confidenceSum = 0.0
        private var seconds = 0.0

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
                if (filled > 0) run()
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
                if (filled == samples.size) run()
            }
        }

        private fun run() {
            val result =
                BeatNet.analyze(weights, samples, filled, rate)
                    ?: error("The beat model could not run.")
            val covered = filled.toDouble() / rate
            val confidence = result[1].toDouble().coerceIn(0.0, 1.0)
            val weight = covered * (0.25 + confidence * 0.75)
            bpmSum += result[0] * weight
            bpmWeight += weight
            confidenceSum += confidence * covered
            seconds += covered
            filled = 0
        }

        /** BPM and confidence of the whole song. */
        fun finish(): Pair<Double, Double> {
            if (filled > 0) run()
            check(seconds > 0) { "The song decoded to no audio." }
            return bpmSum / bpmWeight to confidenceSum / seconds
        }
    }
}
