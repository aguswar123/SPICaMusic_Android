package me.spica27.spicamusic.addons.liquidglass.utils

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.RuntimeXfermode
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import com.kyant.shapes.RoundedRectangularShape
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightGlasmio
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.materialglass.GlassShape
import me.spica27.spicamusic.addons.materialglass.MergedShape
import me.spica27.spicamusic.addons.materialglass.PackedShapes
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos

internal const val GlasmioTypeDefault = 0
internal const val GlasmioTypeClear = 1
internal const val GlasmioTypeAmbient = 2
internal const val GlasmioTypePlain = 3

/** Clear, with Default's dark outline. Not a Glasmio type. */
internal const val GlasmioTypeClearOutline = 4

internal data class GlasmioMode(
    val highlightOn: Boolean,
    val type: Int,
    val widthDp: Float,
    val opacity: Float,
    val angle: Float,
    val falloff: Float,
    val edges: Boolean,
    val outline: Float,
    val dark: Boolean,
    /** The surface tint drawn over the glass. */
    val tint: Color,
)

/** App wide switch, read while drawing by every glass highlight and inner shadow. */
internal object GlasmioGlass {
    var mode by mutableStateOf<GlasmioMode?>(null)

    val active: Boolean get() = mode != null
}

/** Keeps [GlasmioGlass] in step with the settings and the theme. Call once, inside the theme. */
@Composable
internal fun GlasmioGlassSync() {
    val v =
        rememberGlassValues(
            listOf(
                GlassOpt.HighlightOn,
                GlassOpt.GlasmioType,
                GlassOpt.GlasmioWidth,
                GlassOpt.GlasmioOpacity,
                GlassOpt.GlasmioAngle,
                GlassOpt.GlasmioFalloff,
                GlassOpt.GlasmioEdges,
                GlassOpt.GlasmioOutline,
                GlassOpt.SurfaceAlpha,
            ),
        )

    fun value(opt: GlassOpt) = v[opt] ?: opt.default
    val selected = rememberGlassHighlightStyle() == GlassHighlightGlasmio
    val surface = MaterialTheme.colorScheme.surface
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
    val mode =
        GlasmioMode(
            highlightOn = value(GlassOpt.HighlightOn) >= 0.5f,
            type = value(GlassOpt.GlasmioType).toInt(),
            widthDp = value(GlassOpt.GlasmioWidth),
            opacity = value(GlassOpt.GlasmioOpacity) / 100f,
            angle = value(GlassOpt.GlasmioAngle),
            falloff = value(GlassOpt.GlasmioFalloff) / 100f,
            edges = value(GlassOpt.GlasmioEdges) >= 0.5f,
            outline = value(GlassOpt.GlasmioOutline) / 100f,
            dark = surface.luminance() < 0.5f,
            tint = surface.copy(alpha = surface.alpha * value(GlassOpt.SurfaceAlpha) / 100f),
        )
    SideEffect { GlasmioGlass.mode = if (selected && supported) mode else null }
}

/** Draws the Glasmio outline for one glass piece. Android 16+. */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
internal class GlasmioRenderer {
    private val mask by lazy { RuntimeShader(GlasmioMaskShader) }
    private val edgeMask by lazy { RuntimeShader(GlasmioEdgeMaskShader) }
    private val edgeBlender by lazy { RuntimeXfermode(GlasmioEdgeBlender) }
    private val highlightBlender by lazy { RuntimeXfermode(GlasmioHighlightBlender) }
    private val edgePaint = Paint()
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun draw(
        scope: DrawScope,
        shape: Shape,
        outlineShape: Shape,
        alpha: Float,
        mode: GlasmioMode,
    ) = with(scope) {
        if (!mode.highlightOn || alpha <= 0f || size.minDimension <= 0f) return@with
        val canvas = drawContext.canvas.nativeCanvas
        if (!canvas.isHardwareAccelerated) return@with
        val packed = PackedShapes(shapesOf(shape))
        val clearOutline = mode.type == GlasmioTypeClearOutline
        val clear = if (mode.type == GlasmioTypeClear || clearOutline) 1f else 0f
        val pad = 2f * density

        if (mode.edges) {
            edgeMask.setShapes(packed, density, clear)
            // Glasmio's key and fill limits on a normal (SDR) screen. Clear + outline keeps
            // Default's limit, so light theme also gets the top and bottom outline.
            val regular = if (mode.dark) 1.3089969f else 1.8500490f
            edgeMask.setFloatUniform(
                "threshold",
                cos(if (clearOutline) regular else regular + (1.3089969f - regular) * clear),
            )
            edgeMask.setFloatUniform("strength", mode.outline * alpha)
            val t = mode.tint
            edgeBlender.setFloatUniform("tint", t.red, t.green, t.blue, t.alpha)
            edgePaint.shader = edgeMask
            edgePaint.xfermode = edgeBlender
            canvas.drawRect(-pad, -pad, size.width + pad, size.height + pad, edgePaint)
        }

        val width = mode.widthDp * density
        val strength = alpha * mode.opacity
        if (width <= 0f || strength <= 0f) return@with
        path.rewind()
        path.addOutline(outlineShape.createOutline(size, layoutDirection, this))
        canvas.save()
        canvas.clipPath(path.asAndroidPath())
        if (mode.type == GlasmioTypePlain) {
            highlightPaint.shader = null
            highlightPaint.xfermode = null
            highlightPaint.blendMode = android.graphics.BlendMode.PLUS
            highlightPaint.color = android.graphics.Color.WHITE
            highlightPaint.alpha = (0.38f * strength * 255f).toInt().coerceIn(0, 255)
            highlightPaint.style = Paint.Style.STROKE
            highlightPaint.strokeWidth = ceil(width) * 2f
            canvas.drawPath(path.asAndroidPath(), highlightPaint)
        } else {
            val ambient = mode.type == GlasmioTypeAmbient
            mask.setShapes(packed, density, clear)
            mask.setFloatUniform("height", width)
            mask.setFloatUniform("angle", if (ambient) 0f else mode.angle * (PI / 180.0).toFloat())
            mask.setFloatUniform("curvature", 0.75f * if (ambient) 1f else mode.falloff.coerceAtLeast(0.01f))
            val matrix = if (clear > 0f) GlasmioClearMatrix else GlasmioRegularMatrix
            for (row in 0..3) {
                highlightBlender.setFloatUniform("nativeVibrantRow$row", matrix.copyOfRange(row * 5, row * 5 + 4))
            }
            highlightBlender.setFloatUniform("nativeVibrantBias", matrix[4], matrix[9], matrix[14], matrix[19])
            highlightBlender.setFloatUniform("nativeVibrantClamp", 1.2f, 0f)
            highlightPaint.blendMode = android.graphics.BlendMode.SRC_OVER
            highlightPaint.style = Paint.Style.FILL
            highlightPaint.shader = mask
            highlightPaint.xfermode = highlightBlender
            highlightPaint.alpha = ((if (ambient) 0.38f else 1f) * strength * 255f).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, size.width, size.height, highlightPaint)
        }
        canvas.restore()
    }

    private fun RuntimeShader.setShapes(
        packed: PackedShapes,
        density: Float,
        clear: Float,
    ) {
        setIntUniform("count", packed.count)
        setFloatUniform("rects", packed.rects)
        setFloatUniform("radii", packed.radii)
        setFloatUniform("merges", packed.merges)
        setFloatUniform("density", density)
        setFloatUniform("clearFraction", clear)
    }

    private fun DrawScope.shapesOf(shape: Shape): List<GlassShape> {
        if (shape is MergedShape) return shape.shapes
        val radius =
            when (shape) {
                is RoundedRectangularShape -> shape.corners(size, layoutDirection, this).topLeft
                is CornerBasedShape -> shape.topStart.toPx(size, this)
                else -> size.minDimension / 2f
            }
        return listOf(GlassShape(Rect(0f, 0f, size.width, size.height), radius))
    }
}
