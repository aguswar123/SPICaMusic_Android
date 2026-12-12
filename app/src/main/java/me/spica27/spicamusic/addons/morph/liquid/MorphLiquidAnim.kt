package me.spica27.spicamusic.addons.morph.liquid

import android.graphics.RectF
import androidx.compose.runtime.mutableIntStateOf
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMorphFrame
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMorphTuning
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMotion
import kotlin.math.min

/**
 * One open menu animation. This is the original engine motion ([GlassMotion]: the same springs,
 * timings and tuning), driven from Compose instead of the overlay window.
 * [tick] changes every frame, so layout and draw code that reads it updates by itself.
 */
internal class MorphLiquidAnim(
    density: Float,
    source: RectF,
    target: RectF,
    cornerRadius: Float,
    tuning: GlassMorphTuning,
) {
    private val motion = GlassMotion()
    private val sourceRect = RectF(source)

    val tick = mutableIntStateOf(0)
    val shown = RectF()
    val frame: GlassMorphFrame get() = motion.frame

    /** True once the menu is fully out and not closing: rows can be tapped. */
    var interactive = false
    var closing = false
        private set

    init {
        motion.initialize(sourceRect, target, cornerRadius, density, sourceRect, false, tuning)
        motion.retarget(true)
        publish()
    }

    /** Returns true when the motion has settled (fully out, or fully back in the button). */
    fun advance(seconds: Float): Boolean {
        val settled = motion.advanceBy(seconds)
        publish()
        return settled
    }

    fun beginClose() {
        if (closing) return
        closing = true
        interactive = false
        motion.updateSource(sourceRect, sourceRect)
        motion.retarget(false)
        publish()
    }

    /** Corner radius of the shown shape. */
    fun radius(): Float {
        tick.intValue
        return min(frame.radiusX, frame.radiusY)
    }

    val sourceOpacity: Float get() = frame.sourceOpacity.coerceIn(0f, 1f)
    val materialProgress: Float get() = frame.contentProgress.coerceIn(0f, 1f)

    private fun publish() {
        shown.set(motion.frame.bounds)
        tick.intValue++
    }
}
