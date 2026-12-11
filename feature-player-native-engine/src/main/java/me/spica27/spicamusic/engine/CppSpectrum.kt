package me.spica27.spicamusic.engine

import me.spica27.spicamusic.dsp.SpectrumSource

/** Spectrum bands from the C++ analyzer. Used while the C++ engine is on. */
object CppSpectrum : SpectrumSource {
    override fun awaitBands(
        after: Long,
        output: FloatArray,
        timeoutMs: Int,
    ): Long = nativeAwait(after, output, timeoutMs)

    private external fun nativeAwait(after: Long, output: FloatArray, timeoutMs: Int): Long
}
