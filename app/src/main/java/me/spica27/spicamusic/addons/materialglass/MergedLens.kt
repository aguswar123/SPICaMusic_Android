package me.spica27.spicamusic.addons.materialglass

import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.runtimeShaderEffect

// Lens math ported from the Backdrop library's RoundedRectRefraction shaders
// (Copyright 2025 Kyant, Apache License 2.0). Changed to work on several shapes: each
// pixel bends according to the shapes it is closest to, blended while they merge.
private const val MergedLensShader = """
uniform shader content;
uniform float2 offset;
uniform int count;
uniform float4 rects[8];
uniform float radii[8];
uniform float merges[8];
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 safeNormalize(float2 v) {
    return v / max(length(v), 0.0001);
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * safeNormalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 p = coord + offset;
    float sd = 100000.0;
    float surfaceMerge = 0.0;
    float2 direction = float2(0.0);
    float corner = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i < count) {
            float2 ext = (rects[i].zw - rects[i].xy) * 0.5;
            float2 c = p - (rects[i].xy + ext);
            float di = sdRoundedRect(c, ext, radii[i]);
            float k = max(merges[i], surfaceMerge);
            float h = k <= 0.0 ? (sd < di ? 1.0 : 0.0) : clamp(0.5 + 0.5 * (di - sd) / k, 0.0, 1.0);
            float gradRadius = min(radii[i] * 1.5, min(ext.x, ext.y));
            float2 g = gradSdRoundedRect(c, ext, gradRadius) + depthEffect * safeNormalize(c);
            direction = mix(g, direction, h);
            corner = mix((c.x * c.y) / (ext.x * ext.y), corner, h);
            sd = mix(di, sd, h) - k * h * (1.0 - h);
            surfaceMerge = mix(merges[i], surfaceMerge, h);
        }
    }
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float2 grad = safeNormalize(direction);

    float2 refractedCoord = coord + d * grad;
    if (chromaticAberration <= 0.0) {
        return content.eval(refractedCoord);
    }
    float dispersionIntensity = chromaticAberration * corner;
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

/** V2 lens over [shapes]. Lengths are in effect scope pixels. Call after blur, before grain. */
internal fun BackdropEffectScope.mergedLens(
    shapes: List<GlassShape>,
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean,
    chromaticAberration: Boolean,
) {
    if (refractionHeight <= 0f || refractionAmount <= 0f) return
    val packed = PackedShapes(shapes)
    val shift = -padding
    runtimeShaderEffect("MaterialGlassLens", MergedLensShader, "content") {
        setFloatUniform("offset", shift, shift)
        setIntUniform("count", packed.count)
        setFloatUniform("rects", packed.rects)
        setFloatUniform("radii", packed.radii)
        setFloatUniform("merges", packed.merges)
        setFloatUniform("refractionHeight", refractionHeight)
        setFloatUniform("refractionAmount", -refractionAmount)
        setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        setFloatUniform("chromaticAberration", if (chromaticAberration) 1f else 0f)
    }
}
