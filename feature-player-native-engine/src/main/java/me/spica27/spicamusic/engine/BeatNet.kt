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

    private external fun nativeAnalyze(
        weights: ByteArray,
        samples: FloatArray,
        count: Int,
        sampleRate: Int,
    ): FloatArray?
}
