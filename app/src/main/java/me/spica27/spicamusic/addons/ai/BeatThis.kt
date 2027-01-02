package me.spica27.spicamusic.addons.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import me.spica27.spicamusic.engine.BeatNet
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Beats of a whole song. [regularPercent] is the share of beat gaps close to the usual one. */
internal data class BeatGrid(
    val bpm: Double,
    val beats: List<Double>,
    val downbeats: List<Double>,
    val regularPercent: Int,
)

/** Runs Beat This! and reads beats from its output, as its own minimal postprocessor does. */
internal object BeatThis {
    private const val MELS = 128
    private const val FRAMES_PER_SECOND = 50.0

    // The model reads 30 s chunks and is unsure at their edges.
    private const val CHUNK = 1500
    private const val BORDER = 6
    private const val MIN_BEATS = 8

    /** [audio] is mono at 22,050 Hz. [checkCancelled] is called between chunks. */
    fun track(
        modelPath: String,
        audio: FloatArray,
        checkCancelled: () -> Unit,
    ): BeatGrid {
        val mel = BeatNet.melSpectrogram(audio, audio.size) ?: error("Could not prepare the audio.")
        val frames = mel.size / MELS
        val beat = FloatArray(frames)
        val downbeat = FloatArray(frames)
        val environment = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(min(4, Runtime.getRuntime().availableProcessors()))
            // Give memory back after each run instead of keeping tens of megabytes.
            options.setCPUArenaAllocator(false)
            options.setMemoryPatternOptimization(false)
            environment.createSession(modelPath, options).use { session ->
                val input = session.inputNames.first()
                var start = 0
                while (start < frames) {
                    checkCancelled()
                    val length = min(CHUNK, frames - start)
                    if (length <= 2 * BORDER && start > 0) break
                    val chunk = mel.copyOfRange(start * MELS, (start + length) * MELS)
                    val shape = longArrayOf(1, length.toLong(), MELS.toLong())
                    OnnxTensor.createTensor(environment, FloatBuffer.wrap(chunk), shape).use { tensor ->
                        session.run(mapOf(input to tensor)).use { outputs ->
                            val beats = logits(outputs.get(0).value)
                            val downbeats = logits(outputs.get(1).value)
                            val from = if (start == 0) 0 else BORDER
                            val to = if (start + length >= frames) length else length - BORDER
                            for (i in from until to) {
                                beat[start + i] = beats[i]
                                downbeat[start + i] = downbeats[i]
                            }
                        }
                    }
                    if (start + length >= frames) break
                    start += CHUNK - 2 * BORDER
                }
            }
        }
        return grid(peaks(beat), peaks(downbeat))
    }

    private fun logits(value: Any): FloatArray = (value as Array<*>)[0] as FloatArray

    /** Seconds of every frame that is positive and the largest within 3 frames; neighbours merge. */
    private fun peaks(logits: FloatArray): List<Double> {
        val found = ArrayList<Double>()
        var previous = -10
        for (i in logits.indices) {
            if (logits[i] <= 0f) continue
            if ((-3..3).any { i + it in logits.indices && logits[i + it] > logits[i] }) continue
            if (i - previous <= 1 && found.isNotEmpty()) {
                found[found.lastIndex] = (found.last() + i / FRAMES_PER_SECOND) / 2
            } else {
                found.add(i / FRAMES_PER_SECOND)
            }
            previous = i
        }
        return found
    }

    private fun grid(
        beats: List<Double>,
        downbeats: List<Double>,
    ): BeatGrid {
        check(beats.size >= MIN_BEATS) { "No steady beat found." }
        val gaps = beats.zipWithNext { a, b -> b - a }
        val median = gaps.sorted()[gaps.size / 2]
        // Average the gaps near the median: finer than the 20 ms frames, and holes do not count.
        val near = gaps.filter { abs(it - median) <= median * 0.2 }
        val interval = if (near.isEmpty()) median else near.average()
        check(interval > 0) { "No steady beat found." }
        val regular = gaps.count { abs(it - median) <= median * 0.1 } * 100.0 / gaps.size
        return BeatGrid(
            bpm = 60 / interval,
            beats = beats,
            // Each downbeat is moved onto the nearest beat.
            downbeats = downbeats.map { time -> beats.minBy { abs(it - time) } }.distinct(),
            regularPercent = regular.roundToInt(),
        )
    }
}
