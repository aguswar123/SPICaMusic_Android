package me.spica27.spicamusic.dsp

/** Another producer of spectrum bands, used instead of the Rust analyzer. */
fun interface SpectrumSource {
    /** Waits for a new result. Returns [after] unchanged if none arrived in time. */
    fun awaitBands(
        after: Long,
        output: FloatArray,
        timeoutMs: Int,
    ): Long
}
