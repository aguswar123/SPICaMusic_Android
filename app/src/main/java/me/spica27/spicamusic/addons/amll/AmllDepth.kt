// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

internal val AmllEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private const val LIVE = -1L
private const val REST = -2L
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/** A value that fades to each new target, like a CSS transition. */
internal class AmllFade(
    var value: Float,
) {
    private var from = value
    private var target = value
    private var elapsed = 0f
    private var duration = 0f
    private var easing: Easing = AmllEase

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
    private val opacity = Array(count) { AmllFade(1f) }
    private val brightness = Array(count) { AmllFade(0.2f) }
    private val blur = Array(count) { AmllFade(0f) }
    private val shownScale = Array(count) { mutableFloatStateOf(0.97f) }
    private val shownAlpha = Array(count) { mutableFloatStateOf(0.2f) }
    private val shownBlur = Array(count) { mutableFloatStateOf(0f) }

    // Word state of each line: lit ones follow the clock, ended ones keep the time they ended at
    // while their words settle, all others are at rest.
    private val wasActive = BooleanArray(count)
    private val endedAt = Array(count) { mutableLongStateOf(REST) }
    private val since = Array(count) { mutableFloatStateOf(0f) }
    private var jumps = 0

    fun isLive(index: Int): Boolean = endedAt[index].longValue == LIVE

    /** The playback time at which the line ended, or null if it is not settling. */
    fun endedAt(index: Int): Long? = endedAt[index].longValue.takeIf { it >= 0L }

    /** Milliseconds since the line ended. */
    fun sinceEnd(index: Int): Float = since[index].floatValue
    private val shownSweep = Array(count) { mutableFloatStateOf(0f) }

    /** How strongly the word highlight applies: 0 on unlit lines, fading with them. */
    fun sweep(index: Int): Float = shownSweep[index].floatValue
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
        position: Long,
        settleMs: (Int) -> Float,
    ) {
        if (count == 0) return
        val jumped = frame.jumps != jumps
        jumps = frame.jumps
        val latest = frame.highlighted.maxOrNull() ?: frame.scrollTo
        val passed = frame.interludeNext ?: frame.scrollTo
        for (i in 0 until count) {
            val lit = i in frame.highlighted
            val active = frame.isActive(i)

            val size = if (settings.scale && !active && playing) settings.scaleSize else 100f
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
                    lit -> settings.currentOpacity
                    wordTimed -> 1f
                    else -> settings.dimLevel
                }
            opacity[i].to(level, settings.fadeSeconds, AmllEase)
            opacity[i].update(seconds)

            // Word-timed lines are dimmed by brightness. Others are already dimmed by their opacity.
            val light = if (active || !wordTimed) 1f else settings.dimLevel
            brightness[i].to(light, if (active) 0.3f else 0.45f, if (active) AmllEase else EaseOut)
            brightness[i].update(seconds)

            val distance = if (i < frame.scrollTo) frame.scrollTo - i + 1 else abs(i - latest)
            // AMLL: (1 + distance), times 0.8 on narrow screens, capped at 5.
            val radius = if (!settings.blur || touching || active) 0f else min(settings.blurMax, (1 + distance) * settings.blurStep)
            blur[i].to(radius, settings.fadeSeconds, AmllEase)
            blur[i].update(seconds)

            shownScale[i].floatValue = scales[i].position / 100f
            shownAlpha[i].floatValue = opacity[i].value * brightness[i].value
            shownBlur[i].floatValue = blur[i].value
            if (active) {
                endedAt[i].longValue = LIVE
                since[i].floatValue = 0f
            } else if (jumped) {
                // After a seek the line shows its resting state at once.
                endedAt[i].longValue = REST
            } else if (wasActive[i]) {
                endedAt[i].longValue = position
                since[i].floatValue = 0f
            } else if (endedAt[i].longValue >= 0L) {
                since[i].floatValue += seconds * 1000f
                if (since[i].floatValue >= settleMs(i)) endedAt[i].longValue = REST
            }
            wasActive[i] = active
            val dim = settings.dimLevel
            shownSweep[i].floatValue =
                if (settings.sweep && wordTimed && dim < 1f) {
                    ((brightness[i].value - dim) / (1f - dim)).coerceIn(0f, 1f)
                } else {
                    0f
                }
        }
    }
}
