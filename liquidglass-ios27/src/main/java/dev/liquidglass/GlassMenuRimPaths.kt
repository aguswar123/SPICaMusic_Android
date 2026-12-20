package dev.liquidglass

import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import kotlin.math.min

internal val menuShineBands = floatArrayOf(
    0f, 1f / 3f, 1f,
    1f / 3f, 1f / 3f, .70f,
    2f / 3f, 1f / 3f, .47f,
    1f, 2f / 3f, .18f,
    5f / 3f, 2f / 3f, .12f,
    7f / 3f, 2f / 3f, .085f,
    3f, 2f / 3f, .065f,
    11f / 3f, 2f / 3f, .045f,
    13f / 3f, 2f / 3f, .035f,
)

/** Per-corner radii in px for authored RoundedCornerShape modals (e.g. asymmetric bottom sheets). */
internal data class GlassCornerRadii(
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float,
)

internal fun roundRectContourPath(rect: Rect, radii: GlassCornerRadii, delta: Float): Path {
    val maxRadius = min(rect.width, rect.height) * .5f
    fun corner(base: Float): Float =
        if (base <= 0f && delta > 0f) 0f else (base + delta).coerceIn(0f, maxRadius)
    val tl = corner(radii.topLeft)
    val tr = corner(radii.topRight)
    val br = corner(radii.bottomRight)
    val bl = corner(radii.bottomLeft)
    return Path().apply {
        addRoundRect(
            RectF(rect.left, rect.top, rect.right, rect.bottom),
            floatArrayOf(tl, tl, tr, tr, br, br, bl, bl),
            Path.Direction.CW,
        )
    }
}

/** Geometry outlives a light/opacity change, just like FlClash's retained pane. */
internal class GlassMenuRimPaths(
    private val platter: Rect,
    radius: Float,
    density: Float,
    private val cornerPower: Float,
    outlinePath: Path?,
    private val roundRectRadii: GlassCornerRadii? = null,
) {
    private val limit = min(platter.width, platter.height) * .5f
    private val rounded = radius.coerceIn(0f, limit)
    private val boundaries = HashMap<Float, Path>()
    private fun boundary(depth: Float): Path = boundaries.getOrPut(depth) {
        val inset = platter.deflate(depth)
        if (roundRectRadii != null) roundRectContourPath(inset, roundRectRadii, -depth)
        else gooPlatterOutline(inset, (rounded - depth).coerceAtLeast(0f), cornerPower)
    }

    val outer: Path = outlinePath ?: boundary(0f)
    val line: Path = run {
        val expand = .335f * density
        val expanded = platter.inflate(expand)
        if (roundRectRadii != null) roundRectContourPath(expanded, roundRectRadii, expand)
        else gooPlatterOutline(expanded, rounded + expand, cornerPower)
    }
    // Adjacent bands reuse a boundary instead of fitting it twice. Depths
    // retain the original float arithmetic, including subpixel bands.
    val rings: List<Path?> = (menuShineBands.indices step 3).map { i ->
        val start = menuShineBands[i] * density
        val end = start + menuShineBands[i + 1] * density
        if (start >= limit) null else Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addPath(boundary(start))
            if (end < limit) addPath(boundary(end))
        }
    }

    init { boundaries.clear() }
}
