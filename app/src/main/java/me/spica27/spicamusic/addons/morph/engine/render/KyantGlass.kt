package me.spica27.spicamusic.addons.morph.engine.render

import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import me.spica27.spicamusic.addons.morph.engine.records.GlassKyantRecord

/*
 * Kyant glass material for the Morph engine.
 * The refraction, dispersion, vibrancy and color controls follow the Backdrop library
 * (com.kyant.backdrop, Apache License 2.0). The shape, the morph and the press light still come
 * from the Morph field, so the motion is the same as the original glass.
 * Everything else in this shader (edge key light, ring, press pool, rim) is the original look and
 * is replaced by the Kyant highlight and shadow in a later step.
 */
internal const val KyantMaterialShader = """
uniform shader content;
uniform float2 nodeOrigin;
uniform float2 sampleExtent;
uniform float density;
uniform float lensHeight;
uniform float lensAmount;
uniform float depthEffect;
uniform float chromatic;
uniform float4 tint;
uniform float keyThreshold;
uniform float highlightAlpha;
uniform float rimAlpha;
uniform float surfaceOpacity;
uniform float4 press;
uniform float pressLift;
uniform float rimLift;
""" + FieldFunctions + EdgeFunctions + """
float kyantCircleMap(float x) {
    return 1.0 - sqrt(max(1.0 - x * x, 0.0));
}
float3 kyantSample(float2 coord) {
    half4 color = content.eval(clamp(coord, float2(0.5), sampleExtent - float2(0.5)));
    return float3(color.rgb) / max(float(color.a), 0.000001);
}
float3 kyantFace(float3 color) {
    return mix(color, tint.rgb, tint.a);
}
float3 kyantVibrant(float3 c) {
    return float3(
        dot(float3(1.1201999187, -.1894000024, -.0189999994), c),
        dot(float3(-.0562999994, .9870999455, -.0190999992), c),
        dot(float3(-.0562999994, -.1893000007, 1.1574000120), c)) + .1471000016;
}
half4 main(float2 coord) {
    float2 p = coord + nodeOrigin;
    float3 field = liquidFieldGradient(p);
    float depth = -field.x;
    float coverage = nativeGlassShapeCoverage(field);
    float key = depth < 2.0 ? nativeGlassStrokeKeyFill(field, density, keyThreshold) : 0.0;
    float ring = 0.0;
    if (depth < 22.0 * density) {
        float shifted = liquidFieldGradient(p - float2(0.0, 8.0 * density)).x;
        ring = nativeGlassRingCoverage(shifted, coverage, density);
    }
    if (coverage <= 0.0 && key <= .000001) return half4(0.0);

    float3 original = kyantSample(coord);
    float3 filtered = original;
    if (coverage > 0.0 && lensHeight > 0.0 && lensAmount > 0.0 && depth < lensHeight) {
        float2 grad = field.yz;
        float2 centered = p - center;
        if (depthEffect > 0.0 && length(centered) > 0.0001) {
            float2 bent = grad + depthEffect * normalize(centered);
            if (length(bent) > 0.0001) grad = normalize(bent);
        }
        float pull = kyantCircleMap(1.0 - clamp(depth, 0.0, lensHeight) / lensHeight) * lensAmount;
        float2 shift = -pull * grad;
        if (chromatic > 0.0) {
            float2 halfExtent = max(halfSize, float2(1.0));
            float intensity = chromatic * ((centered.x * centered.y) / (halfExtent.x * halfExtent.y));
            float2 spread = shift * intensity;
            float3 red = kyantSample(coord + shift + spread);
            float3 orange = kyantSample(coord + shift + spread * (2.0 / 3.0));
            float3 yellow = kyantSample(coord + shift + spread * (1.0 / 3.0));
            float3 green = kyantSample(coord + shift);
            float3 cyan = kyantSample(coord + shift - spread * (1.0 / 3.0));
            float3 blue = kyantSample(coord + shift - spread * (2.0 / 3.0));
            float3 purple = kyantSample(coord + shift - spread);
            filtered = float3(
                red.r / 3.5 + orange.r / 3.5 + yellow.r / 3.5 + purple.r / 7.0,
                orange.g / 7.0 + yellow.g / 3.5 + green.g / 3.5 + cyan.g / 3.5,
                cyan.b / 3.0 + blue.b / 3.0 + purple.b / 3.0);
        } else {
            filtered = kyantSample(coord + shift);
        }
    }

    float4 covered = float4(kyantFace(filtered), 1.0) * coverage;
    covered.rgb *= 1.0 - ring;
    covered.a = covered.a * (1.0 - ring) + ring;

    if (key > .000001 && covered.a < 1.0) {
        float3 corrected = min(kyantFace(original), original);
        covered.rgb += (1.0 - covered.a) * mix(original, corrected, key);
        covered.a = mix(covered.a, 1.0, key);
    }

    float pool = 0.0;
    if (coverage > 0.0 && (press.w > 0.0 || pressLift > 0.0)) {
        float2 v = p - press.xy;
        pool = exp(-dot(v, v) / (2.0 * press.z * press.z));
        covered.rgb += (pressLift + pool * press.w) * coverage * covered.a;
    }

    float mask = 0.0;
    float aa = max(abs(field.y) + abs(field.z), .0001);
    float strip = 0.0;
    if (depth < 9.0 * density) {
        strip = nativeHighlightStrip(depth, density, .75, aa);
        float directional = nativeCasdfHighlightCoverage(field.x, field.yz, density, 0.0, .75) * highlightAlpha;
        mask = clamp(max(directional, strip * rimAlpha), 0.0, 1.0);
    }
    if (mask > 0.0) {
        float3 actual = covered.rgb + (1.0 - covered.a) * original;
        float3 light = clamp(kyantVibrant(actual), float3(-.75), float3(1.2));
        covered = float4(light * mask + covered.rgb * (1.0 - mask), mask + covered.a * (1.0 - mask));
        covered.rgb += (rimLift * (.45 + .55 * pool)) * strip;
    }
    return half4(covered * surfaceOpacity);
}
"""

/** Kyant color effects in the order of the Backdrop library: vibrancy first, then color controls. */
internal fun kyantColorFilters(kyant: GlassKyantRecord): List<ColorFilter> {
  val filters = ArrayList<ColorFilter>(2)
  if (kyant.vibrancy) filters.add(kyantColorControls(0f, 1f, 1.5f))
  if (kyant.brightness != 0f || kyant.contrast != 1f || kyant.saturation != 1f) {
    filters.add(kyantColorControls(kyant.brightness, kyant.contrast, kyant.saturation))
  }
  return filters
}

private fun kyantColorControls(brightness: Float, contrast: Float, saturation: Float): ColorFilter {
  val invSat = 1f - saturation
  val r = 0.213f * invSat
  val g = 0.715f * invSat
  val b = 0.072f * invSat
  val c = contrast
  val t = (0.5f - c * 0.5f + brightness) * 255f
  val s = saturation
  val cr = c * r
  val cg = c * g
  val cb = c * b
  val cs = c * s
  return ColorMatrixColorFilter(
    ColorMatrix(
      floatArrayOf(
        cr + cs, cg, cb, 0f, t,
        cr, cg + cs, cb, 0f, t,
        cr, cg, cb + cs, 0f, t,
        0f, 0f, 0f, 1f, 0f,
      ),
    ),
  )
}
