package me.spica27.spicamusic.addons.materialglass

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Shape
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.RuntimeShaderCache
import com.kyant.backdrop.highlight.HighlightStyle
import me.spica27.spicamusic.addons.liquidglass.utils.EdgeHighlightStyle
import kotlin.math.PI

// Highlight math from the Backdrop library (Copyright 2025 Kyant, Apache License 2.0) and the
// V2 edge shader, changed to work on several shapes. V2 still does the stroke, blur and clip.

internal const val ShapesShader = """
uniform int count;
uniform float4 rects[8];
uniform float radii[8];
uniform float merges[8];

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - (hs - float2(r));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

// Smooth union of every shape. Negative inside.
float scene(float2 p) {
    float d = 100000.0;
    float surfaceMerge = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i < count) {
            float2 hs = (rects[i].zw - rects[i].xy) * 0.5;
            float di = sdRR(p - (rects[i].xy + hs), hs, radii[i]);
            float k = max(merges[i], surfaceMerge);
            float h = k <= 0.0 ? (d < di ? 1.0 : 0.0) : clamp(0.5 + 0.5 * (di - d) / k, 0.0, 1.0);
            d = mix(di, d, h) - k * h * (1.0 - h);
            surfaceMerge = mix(merges[i], surfaceMerge, h);
        }
    }
    return d;
}
"""

private const val LightShader = ShapesShader + """
uniform float ambient;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

float2 gradSd(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 v = max(cornerCoord, 0.0);
        return sign(coord) * v / max(length(v), 0.0001);
    }
    float gradX = step(cornerCoord.y, cornerCoord.x);
    return sign(coord) * float2(gradX, 1.0 - gradX);
}

half4 main(float2 coord) {
    float best = 100000.0;
    float surfaceMerge = 0.0;
    float2 grad = float2(0.0);
    for (int i = 0; i < 8; i++) {
        if (i < count) {
            float2 hs = (rects[i].zw - rects[i].xy) * 0.5;
            float2 c = coord - (rects[i].xy + hs);
            float di = sdRR(c, hs, radii[i]);
            float k = max(merges[i], surfaceMerge);
            float h = k <= 0.0 ? (best < di ? 1.0 : 0.0) : clamp(0.5 + 0.5 * (di - best) / k, 0.0, 1.0);
            grad = mix(gradSd(c, hs, min(radii[i] * 1.5, min(hs.x, hs.y))), grad, h);
            best = mix(di, best, h) - k * h * (1.0 - h);
            surfaceMerge = mix(merges[i], surfaceMerge, h);
        }
    }
    grad = grad / max(length(grad), 0.0001);
    float d = dot(grad, float2(cos(angle), sin(angle)));
    float intensity = pow(abs(d), falloff);
    if (ambient > 0.5) {
        float t = step(0.0, d);
        return half4(t, t, t, 1.0) * intensity;
    }
    return color * intensity;
}
"""

private const val MergedEdgeShader = ShapesShader + """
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
    float depth = -scene(coord);
    float reach = max(height * 8.0, shade > 0.0 ? shadeOffset + shadeSigma * 2.03 : 0.0) + 2.0;
    if (depth < -1.0 || depth > reach) return half4(0.0);

    float e = 0.5;
    float2 g = float2(
        scene(coord + float2(e, 0.0)) - scene(coord - float2(e, 0.0)),
        scene(coord + float2(0.0, e)) - scene(coord - float2(0.0, e))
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

    float dsh = scene(coord - float2(0.0, shadeOffset));
    float sa = -dsh / shadeSigma * 0.7071068;
    float sb = (-dsh + shadeWidth) / shadeSigma * 0.7071068;
    float ring = clamp(tailFn(sa) - tailFn(sb), 0.0, 1.0) * shade;

    float a = w + ring * (1.0 - w);
    return half4(half3(w), half(a));
}
"""

/** A V2 highlight style that follows the edges of [shapes]. */
internal class MergedHighlightStyle(
    private val base: HighlightStyle,
    private val shapes: List<GlassShape>,
) : HighlightStyle by base {

    override fun DrawScope.createShader(shape: Shape, runtimeShaderCache: RuntimeShaderCache): RuntimeShader? {
        val packed = PackedShapes(shapes)
        fun RuntimeShader.setShapes() {
            setIntUniform("count", packed.count)
            setFloatUniform("rects", packed.rects)
            setFloatUniform("radii", packed.radii)
            setFloatUniform("merges", packed.merges)
        }
        return when (base) {
            is HighlightStyle.Default -> runtimeShaderCache.obtainRuntimeShader("MaterialGlassLight", LightShader).apply {
                setShapes()
                setFloatUniform("ambient", 0f)
                setColorUniform("color", base.color.copy(alpha = 1f))
                setFloatUniform("angle", base.angle * (PI / 180f).toFloat())
                setFloatUniform("falloff", base.falloff)
            }

            is HighlightStyle.Ambient -> runtimeShaderCache.obtainRuntimeShader("MaterialGlassLight", LightShader).apply {
                setShapes()
                setFloatUniform("ambient", 1f)
                setColorUniform("color", base.color.copy(alpha = 1f))
                setFloatUniform("angle", 45f * (PI / 180f).toFloat())
                setFloatUniform("falloff", 1f)
            }

            is EdgeHighlightStyle -> runtimeShaderCache.obtainRuntimeShader("MaterialGlassEdge", MergedEdgeShader).apply {
                setShapes()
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

            // Plain has no shader.
            else -> null
        }
    }
}
