// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** The lyric area while the player's controls are shown: its height, and how far its top has moved since. */
internal data class AmllRest(
    val height: Float,
    val shift: Float,
)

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
    private var mainSizes = IntArray(0)
    private var bgSizes = IntArray(0)
    private var gap = 0
    private var above = BooleanArray(0)

    // How far a main line is pushed down to make room for the vocal above it.
    private val pushes = Array(count) { AmllSpring(0f) }
    private val wantedPush = FloatArray(count)
    private val shownPush = Array(count) { mutableFloatStateOf(0f) }

    /** The line springs' current values, shared with the background vocal slide. */
    var springParams = SpringParams(0.9f, 15f, 90f)
        private set
    private val delays = FloatArray(count)
    private val tops = FloatArray(count + 1)
    private var viewport = 0
    private var resized = false
    private var anchor = 0f
    private var scroll = 0f
    private var focus = 0
    private var kind = Focus.Line

    // The interlude dots sit above this line, or -1.
    private var dotsNext = -1
    private var dotsSize = 0
    private var bottomSize = 0
    private val dotsSpring = AmllSpring(startY)
    private val bottomSpring = AmllSpring(startY)
    private val shownDots = mutableFloatStateOf(startY)
    private val shownBottom = mutableFloatStateOf(startY)

    fun dotsY(): Float = shownDots.floatValue

    fun bottomY(): Float = shownBottom.floatValue

    private enum class Focus { Line, Dots, Bottom }
    private var seenTarget = -1
    private var jumps = 0
    private var following = true
    private var releasedAt = 0L
    private var refocus = false
    private var inInterlude = false
    private var seenSettings: AmllSettings? = null
    private var settings = AmllSettings()

    /** One value per line, so only the lines that really move are redrawn. */
    private val shown = Array(count) { mutableFloatStateOf(startY) }

    /** Lines whose height is animating; the springs then follow the sizes exactly. */
    var morphing = 0

    var dragging = false
        set(value) {
            if (field && !value) releasedAt = android.os.SystemClock.elapsedRealtime()
            field = value
        }

    fun y(index: Int): Float = shown[index].floatValue

    private fun publish() {
        for (i in 0 until count) shown[i].floatValue = springs[i].position + anchor
        shownDots.floatValue = dotsSpring.position + anchor
        shownBottom.floatValue = bottomSpring.position + anchor
    }

    fun height(index: Int): Int = heights[index]

    val viewportHeight: Int get() = viewport

    fun push(index: Int): Float = shownPush[index].floatValue

    private fun open(
        index: Int,
        frame: AmllFrame,
        playing: Boolean,
    ): Boolean =
        bgSizes[index] > 0 &&
            ((above[index] && settings.bgKeepSpace) || frame.isActive(index) || !playing)

    private fun movePushes(
        frame: AmllFrame,
        playing: Boolean,
        seconds: Float,
        snap: Boolean,
    ) {
        if (mainSizes.size != count) return
        for (i in 0 until count) {
            val target = if (above[i] && open(i, frame, playing)) bgSizes[i].toFloat() else 0f
            if (snap || !settings.spring) {
                pushes[i].snapTo(target)
            } else {
                pushes[i].setParams(springParams)
                if (target != wantedPush[i]) pushes[i].setTarget(target, delays[i])
                pushes[i].update(seconds)
            }
            wantedPush[i] = target
            shownPush[i].floatValue = pushes[i].position
        }
    }

    /** Cascade delay of the last movement, shared with the scale springs. */
    fun delay(index: Int): Float = delays[index]

    fun setSizes(
        main: IntArray,
        background: IntArray,
        bgAbove: BooleanArray,
        spacing: Int,
        height: Int,
        dots: Int,
        bottom: Int,
    ) {
        if (dots != dotsSize || bottom != bottomSize) {
            dotsSize = dots
            bottomSize = bottom
            resized = true
        }
        if (height == viewport && spacing == gap && main.contentEquals(mainSizes) && background.contentEquals(bgSizes) && bgAbove.contentEquals(above)) return
        mainSizes = main
        bgSizes = background
        above = bgAbove
        gap = spacing
        viewport = height
        resized = true
    }

    /** A background vocal only takes room while it shows. Returns true when a height changed. */
    private fun updateHeights(
        frame: AmllFrame,
        playing: Boolean,
    ): Boolean {
        if (mainSizes.size != count) return false
        var changed = false
        for (i in 0 until count) {
            val extra = if (open(i, frame, playing)) bgSizes[i] else 0
            val height = mainSizes[i] + gap + extra
            if (height != heights[i]) {
                heights[i] = height
                changed = true
            }
        }
        if (changed) for (i in 0 until count) tops[i + 1] = tops[i] + heights[i]
        return changed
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
        playing: Boolean,
    ) {
        if (viewport == 0 || count == 0) return
        settings = newSettings
        val reflow = updateHeights(frame, playing)
        val dots = if (settings.dots) frame.interludeNext ?: -1 else -1
        val dotsChanged = dots != dotsNext
        dotsNext = dots
        val wantedKind =
            when {
                dots >= 0 -> Focus.Dots
                frame.ended && bottomSize > 0 -> Focus.Bottom
                else -> Focus.Line
            }
        val target =
            (frame.interludeNext ?: if (frame.ended) count - 1 else frame.scrollTo).coerceIn(0, count - 1)
        val jumped = frame.jumps != jumps
        val lineChanged = target != seenTarget
        val interlude = frame.interludeNext != null
        val leftInterlude = inInterlude && !interlude
        inInterlude = interlude
        jumps = frame.jumps
        seenTarget = target
        var resumed = false
        if (jumped && !dragging) {
            follow()
        } else if (
            // AMLL's rule: only at a line change, after a short rest, and only if that line is in view.
            !following && (lineChanged || leftInterlude) && !interlude && !dragging &&
            now - releasedAt >= (settings.resumeSeconds * 1000f).toLong() && onScreen(target)
        ) {
            following = true
            scroll = 0f
            resumed = true
        } else if (
            // Not in AMLL: also come back after a pause when the current line was left off screen.
            !following && settings.returnFar && !dragging &&
            now - releasedAt >= (settings.returnDelay * 1000f).toLong() && !onScreen(target)
        ) {
            following = true
            scroll = 0f
            resumed = true
        }
        val focusChanged = following && (focus != target || kind != wantedKind)
        if (following) {
            focus = target
            kind = wantedKind
        } else if (kind == Focus.Dots && dots < 0) {
            // The gap ended while the list was held: stay with the line after it.
            kind = Focus.Line
        }

        anchor = (rest?.height ?: viewport.toFloat()) * settings.alignPosition - (rest?.shift ?: 0f)

        if (jumped || lineChanged || settings != seenSettings) updateParams(frame, jumped, target)
        val restyled = settings != seenSettings
        seenSettings = settings
        val relayout = dotsChanged || reflow || jumped || focusChanged || resumed || resized || restyled || refocus
        if (relayout) {
            layout(cascade = (focusChanged || resumed) && !jumped && !resized && !refocus, snap = resized && morphing > 0)
        }
        movePushes(frame, playing, seconds, snap = resized)
        resized = false
        refocus = false

        // New dots appear in place instead of flying there.
        if (dotsChanged && dots >= 0) dotsSpring.snapTo(-focalTop() - anchorOffset() - scroll + tops[dots])
        springs.forEach { it.update(seconds) }
        dotsSpring.update(seconds)
        bottomSpring.update(seconds)
        publish()
    }

    /** Finger movement in pixels, positive downwards. Returns the part that was used. */
    fun drag(delta: Float): Float {
        if (viewport == 0 || count == 0) return 0f
        following = false
        val focalTop = focalTop()
        val lowest = min(0f, -focalTop)
        val total = tops[count] + gapAt(count) + bottomSize
        val highest = max(0f, anchor - anchorOffset() - focalTop + total - viewport / 2f)
        val before = scroll
        scroll = (scroll - delta).coerceIn(min(lowest, before), max(highest, before))
        releasedAt = android.os.SystemClock.elapsedRealtime()
        layout(cascade = false, snap = true)
        publish()
        return before - scroll
    }

    private fun onScreen(index: Int): Boolean {
        val top = springs[index].position + anchor
        return top + heights[index] > 0 && top < viewport
    }

    /** Extra height above a line for the interlude dots. */
    private fun gapAt(index: Int): Int = if (dotsNext >= 0 && index >= dotsNext) dotsSize else 0

    private fun focalTop(): Float =
        when (kind) {
            Focus.Line -> tops[focus] + gapAt(focus)
            Focus.Dots -> tops[focus]
            Focus.Bottom -> tops[count] + gapAt(count)
        }

    private fun anchorOffset(): Float {
        val height =
            when (kind) {
                Focus.Line -> heights[focus]
                Focus.Dots -> dotsSize
                Focus.Bottom -> bottomSize
            }
        return when (settings.alignAnchor) {
            AmllAnchor.Top -> 0f
            AmllAnchor.Center -> height / 2f
            AmllAnchor.Bottom -> height.toFloat()
        }
    }

    private fun layout(
        cascade: Boolean,
        snap: Boolean,
    ) {
        val base = -focalTop() - anchorOffset() - scroll
        var delay = 0f
        var step = if (cascade) settings.cascadeMs / 1000f else 0f

        fun move(
            spring: AmllSpring,
            position: Float,
        ) {
            if (snap || !settings.spring) spring.snapTo(position) else spring.setTarget(position, delay)
        }

        for (i in 0 until count) {
            val position = base + tops[i] + gapAt(i)
            delays[i] = delay
            move(springs[i], position)
            if (i == dotsNext) move(dotsSpring, base + tops[i])
            if (position + anchor + heights[i] >= 0) {
                delay += step
                if (i >= focus) step /= 1.05f
            }
        }
        move(bottomSpring, base + tops[count] + gapAt(count))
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
        springParams = params
        springs.forEach { it.setParams(params) }
    }
}
