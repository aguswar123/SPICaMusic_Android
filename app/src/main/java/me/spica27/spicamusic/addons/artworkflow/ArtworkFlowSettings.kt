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
) {
    companion object {
        val SpeedRange = 0.25f..3f
        val FadeRange = 0f..3f
        val MaxSides = listOf(640, 960, 1440)
        val FrameRates = listOf(30, 60)
    }
}
