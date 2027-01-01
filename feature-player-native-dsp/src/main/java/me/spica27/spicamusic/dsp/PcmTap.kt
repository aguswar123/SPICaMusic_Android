package me.spica27.spicamusic.dsp

import java.nio.ByteBuffer

/**
 * A read-only listener on the PCM that [SpicaDspAudioSink] is about to play.
 * All calls come from the playback thread. Nothing is called while no tap is set.
 */
interface PcmTap {
    /** [data] holds one processed chunk that starts at [timeUs] on the player's clock. */
    fun onPcm(
        data: ByteBuffer,
        encoding: Int,
        channels: Int,
        sampleRate: Int,
        timeUs: Long,
    )

    /** Where playback is now, on the same clock as [onPcm]. */
    fun onPosition(positionUs: Long)

    /** Buffered audio was thrown away (seek, stop). */
    fun onFlush()
}

object PcmTaps {
    @Volatile
    var tap: PcmTap? = null
}
