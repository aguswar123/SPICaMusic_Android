package me.spica27.spicamusic.addons.liquidglass.utils

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.RuntimeShaderCache
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.PI

// Edge light: a white key + fill highlight along the edge, plus an optional thin dark outline
// just outside the edge. The highlight and soft shade come from one shader (one thin band per glass piece).
// The edge math follows the Glasmio highlight (key light from the angle, fill from the opposite
// side, and a soft wide glow). Needs Android 13+ (runtime shaders); GlassLook falls back below.
private const val EdgeShader = """
uniform float2 size;
uniform float4 cornerRadii;
uniform float angle;
uniform float curvature;
uniform float height;
uniform float strength;
uniform float shade;
uniform float shadeOffset;
uniform float shadeSigma;
uniform float shadeWidth;
uniform float bottom;
uniform float upper;

float radiusAt(float2 c, float4 r) {
    if (c.x >= 0.0) {
        if (c.y <= 0.0) return r.y;
        else return r.z;
    } else {
        if (c.y <= 0.0) return r.x;
        else return r.w;
    }
}

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - (hs - float2(r));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float strip(float depth, float h, float curv, float aa) {
    float u = clamp(depth / max(h, 0.000001), 0.0, 1.0);
    float profile = mix(u < 1.0 ? 1.0 : 0.0, 1.0 - u, curv);
    return profile * clamp(depth / aa + 0.5, 0.0, 1.0) * clamp((h - depth) / aa + 0.5, 0.0, 1.0);
}

float angular(float a, float t) {
    return clamp((a - t) / max(1.0 - t, 0.000001), 0.0, 1.0);
}

float tailFn(float v) {
    float x = clamp(v, -2.0, 2.0);
    float q = x * x;
    return (((0.00295448 * q - 0.0344543) * q + 0.168213) * q - 0.560546) * x + 0.5;
}

float biasC(float c, float b) {
    return c / max(1.0 + b * (1.0 - c), 0.000001);
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 cc = coord - hs;
    float r = min(radiusAt(cc, cornerRadii), min(hs.x, hs.y));
    float depth = -sdRR(cc, hs, r);
    float reach = max(height * 8.0, shade > 0.0 ? shadeOffset + shadeSigma * 2.03 : 0.0) + 2.0;
    if (depth < -1.0 || depth > reach) return half4(0.0);

    float e = 0.5;
    float2 g = float2(
        sdRR(cc + float2(e, 0.0), hs, r) - sdRR(cc - float2(e, 0.0), hs, r),
        sdRR(cc + float2(0.0, e), hs, r) - sdRR(cc - float2(0.0, e), hs, r)
    );
    float2 n = g / max(length(g), 0.0001);
    float aa = max(abs(n.x) + abs(n.y), 0.0001);
    float al = dot(n, float2(sin(angle), -cos(angle)));

    float direct = strip(depth, height, curvature, aa);
    float diffuse = strip(depth, height * 8.0, 1.0, aa);
    float spread = cos(1.3962634);
    float dSpread = cos(1.3962634 * 0.65);
    float m = direct * angular(al, spread) + direct * angular(-al, spread)
        + biasC(diffuse * angular(al, dSpread), 11.333333)
        + biasC(diffuse * angular(-al, dSpread), 11.333333);
    float w = clamp(m * strength * mix(1.0, bottom, smoothstep(0.0, 1.0, n.y))
        * mix(1.0, upper, smoothstep(0.0, 1.0, -n.y)), 0.0, 1.0);

    float dsh = sdRR(cc - float2(0.0, shadeOffset), hs, r);
    float sa = -dsh / shadeSigma * 0.7071068;
    float sb = (-dsh + shadeWidth) / shadeSigma * 0.7071068;
    float ring = clamp(tailFn(sa) - tailFn(sb), 0.0, 1.0) * shade;

    float a = w + ring * (1.0 - w);
    return half4(half3(w), half(a));
}
"""

@Immutable
internal data class EdgeHighlightStyle(
    /** Key light direction in degrees. 0 = from the top, turning clockwise. */
    val angle: Float,
    /** 0..3, how fast the highlight fades from the edge. 1 = default (same as the demo). */
    val falloff: Float,
    /** Width of the sharp highlight band in dp. */
    val heightDp: Float,
    /** 0..1 */
    val strength: Float,
    val outlineWidthDp: Float,
    /** 0..1, 0 = no outline. */
    val outlineStrength: Float,
    /** 0..1, soft dark shade inside the edge. 0 = off. */
    val shade: Float,
    /** Extra white on the bottom edge. 1 = same as the top. */
    val bottom: Float = 1f,
    /** Extra white on the top edge. */
    val upper: Float = 1f,
) : HighlightStyle {

    override val color: Color = Color.White

    override val blendMode: BlendMode = BlendMode.SrcOver

    // The dark outline is drawn by the library just outside the edge, like in the demo.
    override val outlineWidth: Dp get() = outlineWidthDp.dp

    override val outlineColor: Color get() = Color.Black.copy(alpha = outlineStrength)

    override fun DrawScope.createShader(
        shape: Shape,
        runtimeShaderCache: RuntimeShaderCache,
    ): RuntimeShader? {
        if (!isRuntimeShaderSupported()) return null
        return runtimeShaderCache.obtainRuntimeShader("GlassEdgeHighlight", EdgeShader).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("cornerRadii", edgeCornerRadii(shape))
            setFloatUniform("angle", angle * (PI / 180f).toFloat())
            setFloatUniform("curvature", 0.75f * falloff)
            setFloatUniform("height", heightDp * density)
            setFloatUniform("strength", strength)
            setFloatUniform("bottom", bottom)
            setFloatUniform("upper", upper)
            // Same as the demo: 0.06 * 5 at full strength, 8 dp down, 5 dp soft, 4 dp wide.
            setFloatUniform("shade", shade * 0.3f)
            setFloatUniform("shadeOffset", 8f * density)
            setFloatUniform("shadeSigma", 5f * density)
            setFloatUniform("shadeWidth", 4f * density)
        }
    }
}

private fun DrawScope.edgeCornerRadii(shape: Shape): FloatArray {
    val maxRadius = size.minDimension / 2f
    val corner = shape as? CornerBasedShape ?: return FloatArray(4) { maxRadius }
    val isLtr = layoutDirection == LayoutDirection.Ltr
    val topLeft = if (isLtr) corner.topStart.toPx(size, this) else corner.topEnd.toPx(size, this)
    val topRight = if (isLtr) corner.topEnd.toPx(size, this) else corner.topStart.toPx(size, this)
    val bottomRight = if (isLtr) corner.bottomEnd.toPx(size, this) else corner.bottomStart.toPx(size, this)
    val bottomLeft = if (isLtr) corner.bottomStart.toPx(size, this) else corner.bottomEnd.toPx(size, this)
    return floatArrayOf(
        topLeft.coerceAtMost(maxRadius),
        topRight.coerceAtMost(maxRadius),
        bottomRight.coerceAtMost(maxRadius),
        bottomLeft.coerceAtMost(maxRadius),
    )
}
