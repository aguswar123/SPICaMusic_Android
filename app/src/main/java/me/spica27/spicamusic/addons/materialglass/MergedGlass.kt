package me.spica27.spicamusic.addons.materialglass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.runtimeShaderEffect

private const val MaxShapes = 8

// Cuts the finished glass to a set of rounded rects and lays the surface tint on top.
// Merging and lens refraction build on this distance field later.
private const val MergedMaskShader = """
uniform shader content;
uniform float2 offset;
uniform int count;
uniform float4 rects[8];
uniform float radii[8];
layout(color) uniform half4 tint;

float sdRoundedRect(float2 p, float4 r, float radius) {
    float2 halfSize = (r.zw - r.xy) * 0.5;
    float2 q = abs(p - (r.xy + halfSize)) - (halfSize - float2(radius));
    return length(max(q, 0.0)) - radius + min(max(q.x, q.y), 0.0);
}

half4 main(float2 coord) {
    float2 p = coord + offset;
    float sd = 100000.0;
    for (int i = 0; i < 8; i++) {
        if (i < count) sd = min(sd, sdRoundedRect(p, rects[i], radii[i]));
    }
    float mask = clamp(0.5 - sd, 0.0, 1.0);
    half4 c = content.eval(coord);
    half3 rgb = c.rgb * (1.0 - tint.a) + tint.rgb * tint.a;
    half alpha = c.a * (1.0 - tint.a) + tint.a;
    return half4(rgb, alpha) * mask;
}
"""

/** One glass shape, in the pixels of the effect scope (already scaled by render quality). */
internal class GlassShape(val rect: Rect, val radius: Float)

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

/** Call after the V2 effects. Needs Android 13 (the library skips it on older versions). */
internal fun BackdropEffectScope.mergedMask(shapes: List<GlassShape>, tint: Color) {
    val packed = PackedShapes(shapes)
    val shift = -padding
    runtimeShaderEffect("MaterialGlassMask", MergedMaskShader, "content") {
        setFloatUniform("offset", shift, shift)
        setIntUniform("count", packed.count)
        setFloatUniform("rects", packed.rects)
        setFloatUniform("radii", packed.radii)
        setColorUniform("tint", Color(tint.toArgb()))
    }
}
