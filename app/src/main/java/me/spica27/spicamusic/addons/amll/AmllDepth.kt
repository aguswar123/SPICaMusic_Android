// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private val Ease = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/** A value that fades to each new target, like a CSS transition. */
private class Fade(
    var value: Float,
) {
    private var from = value
    private var target = value
    private var elapsed = 0f
    private var duration = 0f
    private var easing: Easing = Ease

    fun to(
        newTarget: Float,
        seconds: Float,
        curve: Easing,
    ) {
        if (newTarget == target) return
        from = value
        target = newTarget
        elapsed = 0f
        duration = seconds
        easing = curve
    }

    fun update(seconds: Float) {
        if (value == target) return
        elapsed += seconds
        val part = if (duration <= 0f) 1f else (elapsed / duration).coerceIn(0f, 1f)
        value = if (part >= 1f) target else from + (target - from) * easing.transform(part)
    }
}

/** AMLL's depth look: size, blur and brightness of every line. */
internal class AmllDepth(
    private val count: Int,
    private val wordTimed: Boolean,
) {
    // Scales are in percent, as in AMLL.
    private val scales = Array(count) { AmllSpring(97f, SpringParams(2f, 25f, 100f)) }
    private val wanted = FloatArray(count) { 97f }
    private val opacity = Array(count) { Fade(1f) }
    private val brightness = Array(count) { Fade(0.2f) }
    private val blur = Array(count) { Fade(0f) }
    private val shownScale = Array(count) { mutableFloatStateOf(0.97f) }
    private val shownAlpha = Array(count) { mutableFloatStateOf(0.2f) }
    private val shownBlur = Array(count) { mutableFloatStateOf(0f) }
    private val effects = HashMap<Int, RenderEffect>()

    fun scale(index: Int): Float = shownScale[index].floatValue

    fun alpha(index: Int): Float = shownAlpha[index].floatValue

    /** Blur needs Android 12. Radii are rounded to quarter steps so the effects can be reused. */
    fun blurEffect(
        index: Int,
        density: Float,
    ): RenderEffect? {
        val step = (shownBlur[index].floatValue * 4f).roundToInt()
        if (step <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return effects.getOrPut(step) {
            val radius = step / 4f * density
            BlurEffect(radius, radius, TileMode.Decal)
        }
    }

    fun frame(
        frame: AmllFrame,
        seconds: Float,
        settings: AmllSettings,
        playing: Boolean,
        touching: Boolean,
        delay: (Int) -> Float,
    ) {
        if (count == 0) return
        val latest = frame.highlighted.maxOrNull() ?: frame.scrollTo
        val passed = frame.interludeNext ?: frame.scrollTo
        for (i in 0 until count) {
            val lit = i in frame.highlighted
            val active = lit || (i >= frame.scrollTo && i < latest)

            val size = if (settings.scale && !active && playing) 97f else 100f
            if (settings.spring) {
                if (settings.customSpring) {
                    scales[i].setParams(SpringParams(settings.scaleMass, settings.scaleDamping, settings.scaleStiffness))
                } else {
                    scales[i].setParams(SpringParams(2f, 25f, 100f))
                }
                // Only a new size is queued: asking again every frame would restart its delay forever.
                if (size != wanted[i]) scales[i].setTarget(size, delay(i))
                scales[i].update(seconds)
            } else {
                scales[i].snapTo(size)
            }
            wanted[i] = size

            val hidden = settings.hidePassed && playing && i < passed
            val level =
                when {
                    hidden -> 0.0001f
                    lit -> 0.85f
                    wordTimed -> 1f
                    else -> 0.2f
                }
            opacity[i].to(level, 0.4f, Ease)
            opacity[i].update(seconds)

            // Word-timed lines are dimmed by brightness. Others are already dimmed by their opacity.
            val light = if (active || !wordTimed) 1f else 0.2f
            brightness[i].to(light, if (active) 0.3f else 0.45f, if (active) Ease else EaseOut)
            brightness[i].update(seconds)

            val distance = if (i < frame.scrollTo) frame.scrollTo - i + 1 else abs(i - latest)
            // 0.8: AMLL's factor for narrow screens. The cap is 5.
            val radius = if (!settings.blur || touching || active) 0f else min(5f, (1 + distance) * 0.8f)
            blur[i].to(radius, 0.4f, Ease)
            blur[i].update(seconds)

            shownScale[i].floatValue = scales[i].position / 100f
            shownAlpha[i].floatValue = opacity[i].value * brightness[i].value
            shownBlur[i].floatValue = blur[i].value
        }
    }
}
