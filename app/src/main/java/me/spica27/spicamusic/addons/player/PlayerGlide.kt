package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * How the player opens and closes: a timed soft ease that ends exactly on time, with no spring
 * tail, and the shape of the card on the way.
 */

/** Over this first part of the way the card fades in over the real mini player. */
internal const val PLAYER_HANDOVER = 0.02f

/** 0 to 1 with no kink at either end. */
internal fun playerSmooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Glides to [target]. A whole trip takes [durationMs]. It starts at the speed the card already
 * has ([speed], in trips per second), so turning round or letting go gives no jolt.
 */
internal suspend fun Animatable<Float, AnimationVector1D>.glideTo(
    target: Float,
    durationMs: Int,
    speed: Float = velocity,
) {
    val distance = target - value
    if (distance == 0f) {
        snapTo(target)
        return
    }
    // A short trip takes less time, but never so little that it jumps.
    var time = durationMs * sqrt(abs(distance)).coerceAtLeast(0.5f)
    val toward = speed / distance
    // A fling gets there sooner.
    if (toward > 0f) time = time.coerceAtMost((2500f / toward).coerceAtLeast(120f))
    val slope = (toward * time / 1000f).coerceIn(0f, 2.5f)
    animateTo(target, tween(time.roundToInt(), easing = CubicBezierEasing(0.35f, 0.35f * slope, 0.25f, 1f)))
}

/**
 * The mini player's corner turns into the chosen one early on and then stays. [keep] takes it away
 * once the card has filled the screen.
 */
internal fun playerCardCorner(
    pill: Float,
    pillHeight: Float,
    chosen: Float,
    progress: Float,
    keep: Float,
): Float {
    val start = pill.coerceAtMost(pillHeight / 2f).coerceAtLeast(0f)
    return (start + (chosen - start) * playerSmooth(progress / 0.3f)) * keep
}

/** The visible part of the moving sheet. */
internal class PlayerSheetShape(
    private val pill: Rect,
    private val progress: Float,
    private val corner: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val rect = playerCardRect(pill, size.width, size.height, progress)
        // The bar's smooth corner while it still is the bar. After that a plain round one, which is
        // much cheaper to cut out on every frame.
        if (progress < PLAYER_HANDOVER) return playerCardOutline(rect, corner, layoutDirection, density)
        return Outline.Rounded(RoundRect(rect, CornerRadius(corner.coerceAtMost(rect.height / 2f))))
    }
}
