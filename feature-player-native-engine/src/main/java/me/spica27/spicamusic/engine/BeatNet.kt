package me.spica27.spicamusic.engine

/** Beat analysis for AutoMix, see `cpp/automix/BeatNet.h`. */
object BeatNet {
    init {
        System.loadLibrary("spica_engine")
    }

    /**
     * Analyzes up to 32 seconds of mono audio (the first [count] samples). Returns BPM,
     * confidence (0..1), number of beats and of downbeats, or null if it failed.
     */
    fun analyze(
        weights: ByteArray,
        samples: FloatArray,
        count: Int,
        sampleRate: Int,
    ): FloatArray? = nativeAnalyze(weights, samples, count, sampleRate)

    /** At most 32 seconds of mono audio converted to 22,050 Hz, or null if it failed. */
    fun resample(
        samples: FloatArray,
        count: Int,
        sampleRate: Int,
    ): FloatArray? = nativeResample(samples, count, sampleRate)

    /** The input of the Beat This! model for 22,050 Hz audio: 128 values per 20 ms frame. */
    fun melSpectrogram(
        samples: FloatArray,
        count: Int,
    ): FloatArray? = nativeMel(samples, count)

    private external fun nativeResample(
        samples: FloatArray,
        count: Int,
        sampleRate: Int,
    ): FloatArray?

    private external fun nativeMel(
        samples: FloatArray,
        count: Int,
    ): FloatArray?

    private external fun nativeAnalyze(
        weights: ByteArray,
        samples: FloatArray,
        count: Int,
        sampleRate: Int,
    ): FloatArray?
}
