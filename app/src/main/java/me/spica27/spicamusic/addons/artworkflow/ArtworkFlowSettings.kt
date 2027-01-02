// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

/** The Artwork flow options. The defaults behave like Coda. */
internal data class ArtworkFlowSettings(
    val speed: Float = 1f,
    val fadeSeconds: Float = 0.6f,
    val followReducedMotion: Boolean = true,
    val maxSide: Int = 960,
    val frameRate: Int = 30,
    val batterySaver: Boolean = true,
    // The next four are multipliers of Coda's own values: 1 means unchanged.
    val warp: Float = 1f,
    val saturation: Float = 1f,
    val brightness: Float = 1f,
    val floatingCover: Float = 1f,
    val theme: Int = FOLLOW,
    val contrast: Int = FOLLOW,
    val applyPlayer: Boolean = false,
    val music: Boolean = true,
    val reactTo: Int = REACT_AUDIO,
    // Multipliers: 1 reacts like Coda.
    val musicStrength: Float = 1f,
    val kickStrength: Float = 1f,
    val melodyStrength: Float = 1f,
    // Frosted glass over the flow. Off by default.
    val frost: Boolean = false,
    val frostTexture: Float = 0.4f,
    val frostSize: Float = 1f,
    val frostStyle: Int = GLASS_FROSTED,
    // Milky veil of the misted style.
    val frostHaze: Float = 0.45f,
) {
    companion object {
        val SpeedRange = 0.25f..3f
        val MusicRange = 0f..2f
        val FadeRange = 0f..3f
        val MaxSideRange = 320..1440
        val FrameRateRange = 10..60
        val WarpRange = 0f..2f
        val SaturationRange = 0f..1.5f
        val BrightnessRange = 0.5f..1.5f
        val FloatingCoverRange = 0f..1.5f
        val FrostTextureRange = 0f..1f
        val FrostSizeRange = 0.5f..2f
        val FrostHazeRange = 0f..1f

        /** Theme and contrast choices. FOLLOW means "as the phone or app is set". */
        const val REACT_AUDIO = 0
        const val REACT_LYRICS = 1
        const val REACT_BOTH = 2

        const val GLASS_FROSTED = 0
        const val GLASS_MISTED = 1

        const val FOLLOW = 0
        const val ON = 1
        const val OFF = 2
    }
}
