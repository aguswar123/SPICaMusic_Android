// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** The lyric area while the player's controls are shown: its height, and how far its top has moved since. */
internal data class AmllRest(
    val height: Float,
    val shift: Float,
)

private const val CASCADE_SECONDS = 0.05f
private const val RESUME_DELAY_MS = 500L

/**
 * AMLL's layout: every line has its own spring. The springs work relative to the alignment point,
 * so the point can move with the player's controls without disturbing them.
 */
internal class AmllScroller(
    private val count: Int,
    startY: Float,
) {
    private val springs = Array(count) { AmllSpring(startY) }
    private var heights = IntArray(count)
    private val tops = FloatArray(count + 1)
    private var viewport = 0
    private var resized = false
    private var anchor = 0f
    private var scroll = 0f
    private var focus = 0
    private var seenTarget = -1
    private var jumps = 0
    private var following = true
    private var releasedAt = 0L
    private var refocus = false
    private var seenSettings: AmllSettings? = null
    private var settings = AmllSettings()

    /** Bumped on every movement so the layers redraw. */
    private var version by mutableIntStateOf(0)

    var dragging = false
        set(value) {
            if (field && !value) releasedAt = android.os.SystemClock.elapsedRealtime()
            field = value
        }

    fun y(index: Int): Float {
        version
        return springs[index].position + anchor
    }

    fun height(index: Int): Int = heights[index]

    fun setSizes(
        measured: IntArray,
        height: Int,
    ) {
        if (height == viewport && measured.contentEquals(heights)) return
        heights = measured
        viewport = height
        for (i in 0 until count) tops[i + 1] = tops[i] + measured[i]
        resized = true
    }

    /** A tapped line: follow playback again. */
    fun follow() {
        following = true
        scroll = 0f
        refocus = true
    }

    fun frame(
        frame: AmllFrame,
        seconds: Float,
        rest: AmllRest?,
        newSettings: AmllSettings,
        now: Long,
    ) {
        if (viewport == 0 || count == 0) return
        settings = newSettings
        val target =
            (frame.interludeNext ?: if (frame.ended) count - 1 else frame.scrollTo).coerceIn(0, count - 1)
        val jumped = frame.jumps != jumps
        val lineChanged = target != seenTarget
        jumps = frame.jumps
        seenTarget = target
        if (jumped && !dragging) {
            follow()
        } else if (!following && lineChanged && !dragging && now - releasedAt >= RESUME_DELAY_MS && onScreen(target)) {
            follow()
        }
        val focusChanged = following && focus != target
        if (following) focus = target

        val oldAnchor = anchor
        anchor = (rest?.height ?: viewport.toFloat()) * settings.alignPosition - (rest?.shift ?: 0f)

        if (jumped || lineChanged || settings != seenSettings) updateParams(frame, jumped, target)
        val restyled = settings != seenSettings
        seenSettings = settings
        val relayout = jumped || focusChanged || resized || restyled || refocus
        if (relayout) layout(cascade = focusChanged && !jumped && !resized && !refocus, snap = false)
        resized = false
        refocus = false

        var moved = relayout || abs(anchor - oldAnchor) > 0.01f
        springs.forEach { if (it.update(seconds)) moved = true }
        if (moved) version++
    }

    /** Finger movement in pixels, positive downwards. Returns the part that was used. */
    fun drag(delta: Float): Float {
        if (viewport == 0 || count == 0) return 0f
        following = false
        val focalTop = tops[focus]
        val lowest = min(0f, -focalTop)
        val highest = max(0f, anchor - anchorOffset() - focalTop + tops[count] - viewport / 2f)
        val before = scroll
        scroll = (scroll - delta).coerceIn(min(lowest, before), max(highest, before))
        layout(cascade = false, snap = true)
        version++
        return before - scroll
    }

    private fun onScreen(index: Int): Boolean {
        val top = springs[index].position + anchor
        return top + heights[index] > 0 && top < viewport
    }

    private fun anchorOffset(): Float =
        when (settings.alignAnchor) {
            AmllAnchor.Top -> 0f
            AmllAnchor.Center -> heights[focus] / 2f
            AmllAnchor.Bottom -> heights[focus].toFloat()
        }

    private fun layout(
        cascade: Boolean,
        snap: Boolean,
    ) {
        val base = -tops[focus] - anchorOffset() - scroll
        var delay = 0f
        var step = if (cascade) CASCADE_SECONDS else 0f
        for (i in 0 until count) {
            val position = base + tops[i]
            if (snap || !settings.spring) springs[i].snapTo(position) else springs[i].setTarget(position, delay)
            if (position + anchor + heights[i] >= 0) {
                delay += step
                if (i >= focus) step /= 1.05f
            }
        }
    }

    /** AMLL's getPosYSpringPolicy, or the fixed values from the settings. */
    private fun updateParams(
        frame: AmllFrame,
        jumped: Boolean,
        target: Int,
    ) {
        val interval = if (target > 0) frame.starts[target] - frame.starts[target - 1] else null
        val params =
            when {
                settings.customSpring -> SpringParams(settings.mass, settings.damping, settings.stiffness)
                jumped || frame.interludeNext != null -> SpringParams(0.9f, 15f, 90f)
                frame.ended -> SpringParams(0.9f, 22f, 140f)
                interval == null -> SpringParams(0.9f, 15f, 90f)
                else -> {
                    val ratio = (1f - (interval.coerceIn(100L, 800L) - 100L) / 700f).pow(0.2f)
                    val stiffness = 170f + ratio * 50f
                    SpringParams(0.9f, sqrt(stiffness) * 2.2f, stiffness)
                }
            }
        springs.forEach { it.setParams(params) }
    }
}
