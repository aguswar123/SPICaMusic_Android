package me.spica27.spicamusic.addons.liquidglass.utils

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.RuntimeShaderCache
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.shapes.RoundedRectangularShape
import me.spica27.spicamusic.addons.materialglass.GlassShape
import me.spica27.spicamusic.addons.materialglass.PackedShapes
import me.spica27.spicamusic.addons.materialglass.ShapesShader

// The Glasmio default edges (Apache-2.0, neoruaa/Glasmio), with its fixed values:
// key + fill light from the top (angle 0) and bottom, colored from the backdrop, a thin dark
// line on the left and right sides, and a very faint soft shade.
private const val EdgeCommon = """
float angular(float a, float t) {
    return clamp((a - t) / max(1.0 - t, 0.000001), 0.0, 1.0);
}

float biasC(float c, float b) {
    return c / max(1.0 + b * (1.0 - c), 0.000001);
}

float2 normalAt(float2 p) {
    float2 g = float2(
        scene(p + float2(0.5, 0.0)) - scene(p - float2(0.5, 0.0)),
        scene(p + float2(0.0, 0.5)) - scene(p - float2(0.0, 0.5))
    );
    return g / max(length(g), 0.0001);
}
"""

private const val FaceShader = ShapesShader + EdgeCommon + """
uniform shader content;
uniform float pad;
uniform float dp;
uniform float strength;
uniform float4 tint;

float strip(float depth, float h, float curv, float aa) {
    float u = clamp(depth / max(h, 0.000001), 0.0, 1.0);
    float profile = mix(u < 1.0 ? 1.0 : 0.0, 1.0 - u, curv);
    return profile * clamp(depth / aa + 0.5, 0.0, 1.0) * clamp((h - depth) / aa + 0.5, 0.0, 1.0);
}

float tailFn(float v) {
    float x = clamp(v, -2.0, 2.0);
    float q = x * x;
    return (((0.00295448 * q - 0.0344543) * q + 0.168213) * q - 0.560546) * x + 0.5;
}

half4 main(float2 coord) {
    float4 c = float4(content.eval(coord));
    float2 p = coord - float2(pad);
    float d = scene(p);
    float depth = -d;
    if (depth < -1.0 || depth > 24.0 * dp) return half4(c);

    float2 n = normalAt(p);
    float aa = max(abs(n.x) + abs(n.y), 0.0001);

    // The surface tint is drawn after this effect, so work on the tinted color and undo it below.
    float a = min(tint.a, 0.95);
    float3 base = c.rgb / max(c.a, 0.001);
    float3 face = mix(base, tint.rgb, a);
    float3 color = face;

    float inner = 0.5333333 * dp;
    float side = biasC(strip(inner - d, inner, 0.75, aa) * angular(abs(n.x), 0.258819), 0.5);
    color *= float3(1.0) - 0.3 * side * (float3(3.0) - 2.0 * color);

    float shifted = scene(p - float2(0.0, 8.0 * dp));
    float ringA = shifted / (5.0 * dp) * 0.7071068;
    float ringB = (shifted + 4.0 * dp) / (5.0 * dp) * 0.7071068;
    color *= 1.0 - clamp(tailFn(ringA) - tailFn(ringB), 0.0, 1.0) * 0.06;

    float al = -n.y;
    float direct = strip(depth, dp, 0.75, aa);
    float diffuse = strip(depth, 8.0 * dp, 1.0, aa);
    float light = direct * angular(al, 0.173648) + direct * angular(-al, 0.173648)
        + biasC(diffuse * angular(al, 0.615661), 11.333333)
        + biasC(diffuse * angular(-al, 0.615661), 11.333333);
    float3 vibrant = float3(
        dot(color, float3(1.1202, -0.1894, -0.0190)),
        dot(color, float3(-0.0563, 0.9871, -0.0191)),
        dot(color, float3(-0.0563, -0.1893, 1.1574))
    ) + float3(0.1471);
    color = mix(color, clamp(vibrant, 0.0, 1.2), clamp(light, 0.0, 1.0));

    base += (color - face) / (1.0 - a) * strength;
    return half4(float4(clamp(base, 0.0, 1.0) * c.a, c.a));
}
"""

// The dark line just outside the left and right sides.
private const val RimShader = ShapesShader + EdgeCommon + """
half4 main(float2 coord) {
    float2 n = normalAt(coord);
    float side = biasC(angular(abs(n.x), 0.258819), 0.5);
    return half4(0.0, 0.0, 0.0, 0.69 * side);
}
"""

private fun RuntimeShader.setShapes(shapes: List<GlassShape>) {
    val packed = PackedShapes(shapes)
    setIntUniform("count", packed.count)
    setFloatUniform("rects", packed.rects)
    setFloatUniform("radii", packed.radii)
    setFloatUniform("merges", packed.merges)
}

/** One rounded shape covering [width] x [height], or null for a shape that is not supported. */
private fun singleShape(
    shape: Shape,
    width: Float,
    height: Float,
    size: androidx.compose.ui.geometry.Size,
    layoutDirection: LayoutDirection,
    density: Density,
): List<GlassShape>? {
    val radius =
        when (shape) {
            is RoundedRectangularShape -> shape.corners(size, layoutDirection, density).topLeft
            is CornerBasedShape -> shape.topStart.toPx(size, density)
            else -> return null
        }
    return listOf(GlassShape(Rect(0f, 0f, width, height), radius))
}

/** Draws the edges on the backdrop. Add it after all other effects. [shapes] are in effect pixels. */
internal fun BackdropEffectScope.glasmioEdges(
    tint: Color,
    strength: Float,
    shapes: List<GlassShape>? = null,
) {
    if (strength <= 0f || !isRuntimeShaderSupported()) return
    val list = shapes ?: singleShape(shape, size.width, size.height, size, layoutDirection, this) ?: return
    val pad = padding
    val dp = density
    runtimeShaderEffect("GlasmioEdges", FaceShader, "content") {
        setShapes(list)
        setFloatUniform("pad", pad)
        setFloatUniform("dp", dp)
        setFloatUniform("strength", strength)
        if (tint == Color.Unspecified) {
            setFloatUniform("tint", 0f, 0f, 0f, 0f)
        } else {
            setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        }
    }
}

/** Highlight style of the Glasmio choice: only the outer side line, the rest is [glasmioEdges]. */
@Immutable
internal data class GlasmioRimStyle(
    /** Null = use the shape of the glass. */
    val shapes: List<GlassShape>? = null,
) : HighlightStyle {
    override val color: Color = Color.Transparent

    override val blendMode: BlendMode = BlendMode.SrcOver

    override val outlineWidth: Dp get() = 0.5333333f.dp

    override fun DrawScope.createShader(
        shape: Shape,
        runtimeShaderCache: RuntimeShaderCache,
    ): RuntimeShader? = null

    override fun DrawScope.outlineBrush(
        shape: Shape,
        runtimeShaderCache: RuntimeShaderCache,
    ): Brush? {
        if (!isRuntimeShaderSupported()) return null
        val list = shapes ?: singleShape(shape, size.width, size.height, size, layoutDirection, this) ?: return null
        val shader = runtimeShaderCache.obtainRuntimeShader("GlasmioRim", RimShader)
        shader.setShapes(list)
        return ShaderBrush(shader.asComposeShader())
    }
}
