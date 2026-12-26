package me.spica27.spicamusic.addons.materialglass

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

private const val MaxShapes = 8

/** One rounded rect of glass, in node pixels. */
internal data class GlassShape(val rect: Rect, val radius: Float) {
    fun scaled(scale: Float) = GlassShape(
        Rect(rect.left * scale, rect.top * scale, rect.right * scale, rect.bottom * scale),
        radius * scale,
    )
}

/** [shapes] laid out as the shader uniforms expect them. */
internal class PackedShapes(shapes: List<GlassShape>) {
    val count = minOf(shapes.size, MaxShapes)
    val rects = FloatArray(MaxShapes * 4)
    val radii = FloatArray(MaxShapes)

    init {
        for (i in 0 until count) {
            val r = shapes[i].rect
            rects[i * 4] = r.left
            rects[i * 4 + 1] = r.top
            rects[i * 4 + 2] = r.right
            rects[i * 4 + 3] = r.bottom
            radii[i] = minOf(shapes[i].radius, r.width / 2f, r.height / 2f)
        }
    }
}

/** The union of [shapes] as one outline. */
internal data class MergedShape(val shapes: List<GlassShape>) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        var union = Path()
        for (shape in shapes) {
            val path = Path().apply { addRoundRect(RoundRect(shape.rect, CornerRadius(shape.radius))) }
            union = Path().apply { op(union, path, PathOperation.Union) }
        }
        return Outline.Generic(union)
    }
}
