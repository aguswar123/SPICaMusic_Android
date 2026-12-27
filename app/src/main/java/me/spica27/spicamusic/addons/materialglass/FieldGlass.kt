package me.spica27.spicamusic.addons.materialglass

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.RuntimeShaderCache
import com.kyant.backdrop.asAndroidRuntimeShader
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.highlight.HighlightStyle
import me.spica27.spicamusic.addons.liquidglass.utils.EdgeHighlightStyle
import me.spica27.spicamusic.addons.liquidglass.utils.GlassLook
import me.spica27.spicamusic.addons.liquidglass.utils.grain
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.materialglass.morph.GlassMorphFrame
import me.spica27.spicamusic.addons.materialglass.morph.MorphSurface
import kotlin.math.PI

private class FieldShape(val path: Path, val revision: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(path)

    override fun equals(other: Any?) = other is FieldShape && other.path === path && other.revision == revision

    override fun hashCode() = revision
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FieldHighlightStyle(
    private val base: HighlightStyle,
    private val surface: MorphSurface,
) : HighlightStyle by base {

    override fun DrawScope.createShader(shape: Shape, runtimeShaderCache: RuntimeShaderCache): RuntimeShader? {
        val light = { ambient: Float, angle: Float, falloff: Float, color: androidx.compose.ui.graphics.Color ->
            runtimeShaderCache.obtainRuntimeShader("MaterialGlassFieldLight", FieldLightShader).apply {
                surface.texture.bind(asAndroidRuntimeShader())
                setFloatUniform("ambient", ambient)
                setColorUniform("color", color.copy(alpha = 1f))
                setFloatUniform("angle", angle * (PI / 180f).toFloat())
                setFloatUniform("falloff", falloff)
            }
        }
        return when (base) {
            is HighlightStyle.Default -> light(0f, base.angle, base.falloff, base.color)
            is HighlightStyle.Ambient -> light(1f, 45f, 1f, base.color)
            is EdgeHighlightStyle ->
                runtimeShaderCache.obtainRuntimeShader("MaterialGlassFieldEdge", FieldEdgeShader).apply {
                    surface.texture.bind(asAndroidRuntimeShader())
                    setFloatUniform("angle", base.angle * (PI / 180f).toFloat())
                    setFloatUniform("curvature", 0.75f * base.falloff)
                    setFloatUniform("height", base.heightDp * density)
                    setFloatUniform("strength", base.strength)
                    setFloatUniform("bottom", base.bottom)
                    setFloatUniform("upper", base.upper)
                    setFloatUniform("shade", base.shade * 0.3f)
                    setFloatUniform("shadeOffset", 8f * density)
                    setFloatUniform("shadeSigma", 5f * density)
                    setFloatUniform("shadeWidth", 4f * density)
                }

            else -> null
        }
    }
}

/** V2 glass on the menu's morphing shape. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun Modifier.fieldGlass(backdrop: Backdrop, surface: MorphSurface, frame: GlassMorphFrame): Modifier {
    val color = MaterialTheme.colorScheme.surface
    val values = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val style = rememberGlassHighlightStyle()
    val look = GlassLook(values, style)
    val portLook = GlassLook(values + (GlassOpt.RefractionHeight to 0f) + (GlassOpt.Grain to 0f), style)
    fun value(opt: GlassOpt) = values[opt] ?: opt.default
    val tint = color.copy(alpha = color.alpha * look.surfaceAlpha)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { FieldShape(surface.path, surface.revision) },
        effects = {
            surface.revision
            portLook.applyEffects(this)
            val height = value(GlassOpt.RefractionHeight).dp.toPx()
            val amount = value(GlassOpt.RefractionAmount).dp.toPx()
            if (height > 0f && amount > 0f) {
                val bounds = frame.bounds
                val pad = padding
                val scale = renderScale
                runtimeShaderEffect("MaterialGlassFieldLens", FieldLensShader, "content") {
                    surface.texture.bind(asAndroidRuntimeShader())
                    setFloatUniform("padding", pad)
                    setFloatUniform("renderScale", scale)
                    setFloatUniform("refractionHeight", height)
                    setFloatUniform("refractionAmount", -amount)
                    setFloatUniform("depthEffect", if (value(GlassOpt.DepthEffect) >= 0.5f) 1f else 0f)
                    setFloatUniform("chromaticAberration", if (value(GlassOpt.Chromatic) >= 0.5f) 1f else 0f)
                    setFloatUniform("center", bounds.centerX(), bounds.centerY())
                    setFloatUniform("halfSize", bounds.width() / 2f, bounds.height() / 2f)
                }
            }
            grain(value(GlassOpt.Grain) / 100f)
        },
        highlight = {
            surface.revision
            look.highlight()?.let { it.copy(style = FieldHighlightStyle(it.style, surface)) }
        },
        shadow = { look.shadow() },
        innerShadow = { look.innerShadow() },
        onDrawSurface = { drawRect(tint, Offset.Zero) },
    )
}
