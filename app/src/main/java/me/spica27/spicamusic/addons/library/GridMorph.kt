package me.spica27.spicamusic.addons.library

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
