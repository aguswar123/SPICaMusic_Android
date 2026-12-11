package me.spica27.spicamusic.dsp

import androidx.media3.common.Format
import java.nio.ByteBuffer

/** 原生引擎与 Media3 音频输出层共用的交错 PCM 处理接口。 */
interface PcmDspProcessor {
    val isAvailable: Boolean

    fun configure(
        sampleRate: Int,
        channelCount: Int,
        encoding: Int,
        maxFrames: Int = 32 * 1024,
        channelMask: Int = -1,
    ): Boolean

    fun process(input: ByteBuffer, output: ByteBuffer, byteCount: Int): Int

    fun reset()

    /** Called with the decoded format when the sink is set up for a track. */
    fun beginTrack(format: Format) {}

    /** Asked after [configure]: should the output be 32-bit float instead of the input format? */
    fun preferFloatOutput(): Boolean = false

    /** Whether the sink accepted float output. [process] then writes float samples. */
    fun useFloatOutput(enabled: Boolean) {}
}
