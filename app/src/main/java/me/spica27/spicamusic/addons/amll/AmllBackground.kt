// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.abs

private const val HIDDEN_SLIDE = -80f

/** AMLL's background vocal: slides out from behind its main line, grows and fades in, and back. */
internal class AmllBackground(
    private val count: Int,
) {
    // Slide is in percent of the vocal's own height, size in percent.
    private val slides = Array(count) { AmllSpring(HIDDEN_SLIDE) }
    private val sizes = Array(count) { AmllSpring(75f, SpringParams(1f, 10f, 100f)) }
    private val wantedSlide = FloatArray(count) { HIDDEN_SLIDE }
    private val wantedSize = FloatArray(count) { 75f }
    private val fades = Array(count) { AmllFade(0f) }
    private val shownSlide = Array(count) { mutableFloatStateOf(HIDDEN_SLIDE / 100f) }
    private val shownScale = Array(count) { mutableFloatStateOf(0.6f) }
    private val shownAlpha = Array(count) { mutableFloatStateOf(0f) }

    /** Vertical offset from the resting place, as a fraction of the vocal's height. */
    fun slide(index: Int): Float = shownSlide[index].floatValue

    fun scale(index: Int): Float = shownScale[index].floatValue

    /** To be multiplied with the line's own alpha. */
    fun alpha(index: Int): Float = shownAlpha[index].floatValue

    fun frame(
        frame: AmllFrame,
        seconds: Float,
        settings: AmllSettings,
        playing: Boolean,
        slideParams: SpringParams,
        above: (Int) -> Boolean,
        delay: (Int) -> Float,
    ) {
        val scaleParams =
            if (settings.customSpring) {
                SpringParams(settings.scaleMass, settings.scaleDamping, settings.scaleStiffness)
            } else {
                SpringParams(2f, 25f, 100f)
            }
        for (i in 0 until count) {
            val active = frame.isActive(i)
            val visible = active || !playing
            // Above the line it hides downwards, below the line it hides upwards.
            val hidden = if (above(i)) -HIDDEN_SLIDE else HIDDEN_SLIDE
            val slide = if (visible) 0f else hidden
            val size = if (visible) 100f else settings.bgStartSize
            if (settings.spring) {
                slides[i].setParams(slideParams)
                sizes[i].setParams(scaleParams)
                if (slide != wantedSlide[i]) slides[i].setTarget(slide, delay(i))
                if (size != wantedSize[i]) sizes[i].setTarget(size, delay(i))
                slides[i].update(seconds)
                sizes[i].update(seconds)
            } else {
                slides[i].snapTo(slide)
                sizes[i].snapTo(size)
            }
            wantedSlide[i] = slide
            wantedSize[i] = size

            fades[i].to(if (visible) 1f else 0f, 0.3f, AmllEase)
            fades[i].update(seconds)

            val position = slides[i].position
            val progress = (1f - abs(position) / abs(HIDDEN_SLIDE)).coerceIn(0f, 1f)
            val gone = !visible && abs(position - hidden) < 0.1f
            shownSlide[i].floatValue = position / 100f
            shownScale[i].floatValue = (0.8f + 0.2f * progress) * sizes[i].position / 100f
            shownAlpha[i].floatValue = if (gone) 0f else fades[i].value * settings.bgOpacity
        }
    }
}
