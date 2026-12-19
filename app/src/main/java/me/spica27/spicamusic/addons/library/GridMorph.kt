@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalComposeUiApi::class)

package me.spica27.spicamusic.addons.library

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.animation.rememberRowsAnimation
import me.spica27.spicamusic.addons.animation.rowsEasing
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import kotlin.math.roundToInt

/**
 * Grid morph for the Music page (Albums 2 <-> 3 per row, Artists 3 <-> 4).
 *
 * The styled Albums and Artists lists use one grid cell per item, keyed by the item. When the
 * grid count changes, the cells keep their composition and `Modifier.animateBounds` moves and
 * resizes them to the new place, instead of the page being rebuilt. Scrolling is not animated
 * (animateMotionFrameOfReference = false). The feel comes from Animation > Rows animation.
 */
internal class GridMorphSpec(
    val scope: LookaheadScope,
    val bounds: BoundsTransform,
)

internal val LocalGridMorph = compositionLocalOf<GridMorphSpec?> { null }

/**
 * Wraps the grid in a LookaheadScope while [enabled], the Rows animation is on and the system
 * has animations on. Otherwise the grid is left as it is: the cells jump to their new place and
 * no lookahead pass is done.
 */
@Composable
internal fun GridMorphHost(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val anim = rememberRowsAnimation()
    val reducedMotion = LocalReducedMotion.current
    if (enabled && anim.on && !reducedMotion) {
        val bounds =
            remember(anim) {
                BoundsTransform { _: Rect, _: Rect ->
                    val spec: FiniteAnimationSpec<Rect> =
                        if (anim.spring) {
                            spring<Rect>(dampingRatio = anim.damping, stiffness = anim.stiffness)
                        } else {
                            tween<Rect>(durationMillis = anim.time.toInt(), easing = rowsEasing(anim.easing))
                        }
                    spec
                }
            }
        LookaheadScope {
            val morph = remember(this, bounds) { GridMorphSpec(this, bounds) }
            CompositionLocalProvider(LocalGridMorph provides morph) { content() }
        }
    } else {
        content()
    }
}

/**
 * Morph modifier of one styled grid cell. [column] is the cell's column in a grid of [columns];
 * [bleed] is how far the style's side padding differs from the grid padding (grid padding minus
 * style padding). With the default padding it is 0 and no extra layout is added.
 */
@Composable
internal fun Modifier.gridMorph(
    column: Int,
    columns: Int,
    bleed: Dp,
): Modifier {
    val morph = LocalGridMorph.current
    val edge = if (bleed == 0.dp) this else this.edgeBleed(column, columns.coerceAtLeast(1), bleed)
    return if (morph == null) {
        edge
    } else {
        edge.animateBounds(
            lookaheadScope = morph.scope,
            boundsTransform = morph.bounds,
            animateMotionFrameOfReference = false,
        )
    }
}

/**
 * Lets a row of cells reach [bleed] further out on both sides (or less far, when negative) while
 * all cells keep the same width: every cell grows by 2 * bleed / columns and is moved so the gaps
 * between the cells stay the same.
 */
private fun Modifier.edgeBleed(
    column: Int,
    columns: Int,
    bleed: Dp,
): Modifier =
    layout { measurable, constraints ->
        val b = bleed.toPx()
        val grow = 2f * b / columns
        val extra = grow.roundToInt()
        val shift = (-b + column * grow).roundToInt()
        val placeable =
            measurable.measure(
                constraints.copy(
                    minWidth = (constraints.minWidth + extra).coerceAtLeast(0),
                    maxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth + extra).coerceAtLeast(0) else constraints.maxWidth,
                ),
            )
        val width = (placeable.width - extra).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, placeable.height) {
            placeable.place(shift, 0)
        }
    }
