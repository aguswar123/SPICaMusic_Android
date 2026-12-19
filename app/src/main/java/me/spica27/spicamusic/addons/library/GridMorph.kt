package me.spica27.spicamusic.addons.library

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.addons.animation.RowsAnimation
import me.spica27.spicamusic.addons.animation.RowsStyleFade
import me.spica27.spicamusic.addons.animation.RowsStyleScale
import me.spica27.spicamusic.addons.animation.rowsFloatSpec
import kotlin.math.roundToInt

/**
 * Modifier of one cell of the styled Albums / Artists grid (one grid cell per item, keyed by the
 * item, so a new grid count keeps every card and only lays it out again).
 * [column] is the cell's column in a grid of [columns]; [bleed] is how far the style's side
 * padding differs from the grid padding (grid padding minus style padding). With the default
 * padding it is 0 and nothing is added.
 */
internal fun Modifier.gridCell(
    column: Int,
    columns: Int,
    bleed: Dp,
): Modifier = if (bleed == 0.dp) this else this.edgeBleed(column, columns.coerceAtLeast(1), bleed)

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

// ---- Rows animation: a light move of the cards when the grid count changes ----
//
// Nothing is measured again while the cards move. The grid puts every card at its new place at
// once. Its own item placement slides the card there (a GPU offset). The card is also drawn
// from its old size back to 1 (a GPU scale), with the corner moving from the old count's corner
// to the new one. Only cards on screen exist, so only cards on screen are animated.

/** The Albums corner setting is the corner at 2 per row, the Artists one at 3 per row. */
internal const val AlbumCornerRef = 2
internal const val ArtistCornerRef = 3

/** One per grid. [progress] is 0 right after a count change and 1 at rest; read only while drawing. */
@Stable
internal class RowsMotion {
    val progress = mutableFloatStateOf(1f)

    /** Changes with every count change, so a card knows when its size has to be compared. */
    var epoch = 0
}

/**
 * Starts the move when [columns] changes on the same [tab]. Returns null while the animation is
 * off (then the cards just jump). The progress is reset in a side effect, which runs before the
 * new layout of the same frame, so there is no frame with the cards already at their new place.
 */
@Composable
internal fun rememberRowsMotion(
    tab: Any,
    columns: Int?,
    anim: RowsAnimation,
    enabled: Boolean,
): RowsMotion? {
    val motion = remember { RowsMotion() }
    val last = remember { arrayOfNulls<Any>(2) }
    val changed = enabled && columns != null && last[0] == tab && last[1] != null && last[1] != columns
    SideEffect {
        if (changed) {
            motion.epoch++
            motion.progress.floatValue = 0f
        }
        last[0] = tab
        last[1] = columns
    }
    LaunchedEffect(tab, columns, enabled, anim) {
        if (!enabled) {
            motion.progress.floatValue = 1f
        } else if (motion.progress.floatValue < 1f) {
            animate(
                initialValue = motion.progress.floatValue,
                targetValue = 1f,
                animationSpec = rowsFloatSpec(anim),
            ) { value, _ -> motion.progress.floatValue = value }
        }
    }
    return if (enabled) motion else null
}

/** What one card remembers between two layouts. Plain fields: they are only read while drawing. */
@Stable
internal class CellMotion {
    private var width = 0
    private var epoch = -1
    private var fromScale = 1f
    private var columns = 0
    private var prevColumns = 0

    fun setColumns(n: Int) {
        if (n == columns) return
        prevColumns = if (columns == 0) n else columns
        columns = n
    }

    /** Called when the card is measured: after a count change, the old width gives the start scale. */
    fun onMeasured(
        w: Int,
        motion: RowsMotion,
    ) {
        if (epoch != motion.epoch) {
            epoch = motion.epoch
            fromScale = if (width > 0 && w > 0) width.toFloat() / w else 1f
        }
        width = w
    }

    fun scale(p: Float): Float = fromScale + (1f - fromScale) * p

    fun alpha(p: Float): Float = if (fromScale == 1f) 1f else 0.5f + 0.5f * p.coerceIn(0f, 1f)

    /**
     * Corner radius (dp) to draw inside the scaled layer. The seen radius goes from the old
     * count's corner to the new one; dividing by the scale keeps it at its real size while the
     * card is stretched.
     */
    fun layerCornerDp(
        p: Float,
        corner: Float,
        ref: Int,
        style: Int,
    ): Float {
        val rest = corner * ref / columns.coerceAtLeast(1)
        val from = corner * ref / prevColumns.coerceAtLeast(1)
        val seen = from + (rest - from) * p
        val s = if (style == RowsStyleScale) scale(p) else 1f
        return if (s > 0.05f) seen / s else seen
    }
}

/** Draws the card from its old size (and faded, for the Fade style) to its place; see [CellMotion]. */
internal fun Modifier.rowsLayer(
    motion: RowsMotion,
    cell: CellMotion,
    style: Int,
): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        cell.onMeasured(placeable.width, motion)
        layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val p = motion.progress.floatValue
                if (p != 1f) {
                    when (style) {
                        RowsStyleScale -> {
                            val s = cell.scale(p)
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        RowsStyleFade -> alpha = cell.alpha(p)
                        else -> Unit
                    }
                }
            }
        }
    }

/** Clips a card: the fixed corner at rest, or the moving corner (in dp) while it animates. */
internal fun Modifier.cardClip(
    shape: Shape,
    cornerDp: (() -> Float)?,
): Modifier =
    if (cornerDp == null) {
        clip(shape)
    } else {
        graphicsLayer {
            this.shape = RoundedRectangle(cornerDp().dp, RoundedCornerStyle.Continuous)
            clip = true
        }
    }
