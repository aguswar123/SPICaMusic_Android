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
 * The highlight, shadow and inner shadow follow the Backdrop library too. Only the press light is
 * kept from the original glass, because it belongs to the motion. The original outline is gone.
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
uniform float2 lensCenter;
uniform float2 lensHalf;
uniform float4 tint;
uniform float4 highlightParams;
uniform float4 highlightShape;
uniform float4 innerParams;
uniform float3 innerColor;
uniform float backdropOpacity;
uniform float surfaceOpacity;
uniform float4 press;
uniform float pressLift;
uniform float rimLift;
""" + FieldFunctions + EdgeFunctions + """
float kyantCircleMap(float x) {
    return 1.0 - sqrt(max(1.0 - x * x, 0.0));
}
float kyantTail(float distance, float sigma) {
    return nativeGaussianTail(distance / (max(sigma, 0.0001) * 1.4142135));
}
float3 kyantSample(float2 coord) {
    half4 color = content.eval(clamp(coord, float2(0.5), sampleExtent - float2(0.5)));
    return float3(color.rgb) / max(float(color.a), 0.000001);
}
half4 main(float2 coord) {
    float2 p = coord + nodeOrigin;
    float3 field = liquidFieldGradient(p);
    float depth = -field.x;
    float coverage = nativeGlassShapeCoverage(field);
    if (coverage <= 0.0) return half4(0.0);

    float3 original = kyantSample(coord);
    float3 filtered = original;
    if (coverage > 0.0 && lensHeight > 0.0 && lensAmount > 0.0 && depth < lensHeight) {
        float2 grad = field.yz;
        // Measured against the whole shape (button and morph together), so the effect cannot jump
        // while the morph shape is much smaller than the button.
        float2 centered = p - lensCenter;
        if (depthEffect > 0.0 && length(centered) > 0.0001) {
            float2 bent = grad + depthEffect * normalize(centered);
            if (length(bent) > 0.0001) grad = normalize(bent);
        }
        float pull = kyantCircleMap(1.0 - clamp(depth, 0.0, lensHeight) / lensHeight) * lensAmount;
        float2 shift = -pull * grad;
        if (chromatic > 0.0) {
            float2 halfExtent = max(lensHalf, float2(1.0));
            float intensity = chromatic * clamp((centered.x * centered.y) / (halfExtent.x * halfExtent.y), -1.0, 1.0);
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

    // Backdrop opacity, then the surface tint over it (as the library draws them).
    float3 backdrop = filtered * backdropOpacity;
    float faceAlpha = tint.a + backdropOpacity * (1.0 - tint.a);
    float4 covered = float4(tint.rgb * tint.a + backdrop * (1.0 - tint.a), faceAlpha) * coverage;

    // Kyant inner shadow: the shape minus the shifted shape, blurred, clipped to the shape.
    if (innerParams.y > 0.0 && coverage > 0.0) {
        float shifted = liquidFieldGradient(p - innerParams.zw).x;
        float inner = kyantTail(-shifted, innerParams.x) * kyantTail(field.x, innerParams.x)
            * innerParams.y * coverage;
        covered = float4(innerColor * inner, inner) + covered * (1.0 - inner);
    }

    float pool = 0.0;
    if (coverage > 0.0 && (press.w > 0.0 || pressLift > 0.0)) {
        float2 v = p - press.xy;
        pool = exp(-dot(v, v) / (2.0 * press.z * press.z));
        covered.rgb += (pressLift + pool * press.w) * coverage * covered.a;
    }

    // Kyant highlight: a blurred stroke along the edge, clipped to the shape.
    float width = highlightParams.x;
    if (width > 0.0 && coverage > 0.0 && depth < width + 3.0 * highlightParams.y + 2.0) {
        float sigma = highlightParams.y;
        float band = clamp(kyantTail(-(field.x + width), sigma) - kyantTail(width - field.x, sigma), 0.0, 1.0);
        float amount = band * coverage * highlightParams.z;
        float2 normal = field.yz;
        float normalLength = length(normal);
        normal = normalLength > 0.0001 ? normal / normalLength : float2(0.0);
        float facing = dot(normal, float2(cos(highlightShape.x), sin(highlightShape.x)));
        float intensity = highlightParams.w > 0.5 && highlightParams.w < 1.5
            ? 1.0 : pow(max(abs(facing), 0.0001), highlightShape.y);
        float strength = amount * highlightShape.z * intensity;
        if (highlightParams.w < 1.5) {
            covered = min(covered + float4(strength), float4(1.0));
        } else {
            float4 src = float4(float3(step(0.0, facing) * strength), strength);
            covered = src + covered * (1.0 - src.a);
        }
        covered.rgb += (rimLift * (.45 + .55 * pool)) * band * coverage;
    }
    return half4(covered * surfaceOpacity);
}
"""

/** Kyant shadow: the shape shifted by the offset and blurred, drawn only outside the shape. */
internal const val KyantShadowShader = """
uniform float4 shadowParams;
uniform float3 shadowColor;
uniform float surfaceOpacity;
""" + FieldFunctions + EdgeFunctions + """
half4 main(float2 p) {
    float distance = liquidFieldGradient(p - shadowParams.zw).x;
    float spread = nativeGaussianTail(distance / (max(shadowParams.x, 0.0001) * 1.4142135));
    if (spread <= 0.0005) return half4(0.0);
    float outside = 1.0 - nativeGlassShapeCoverage(liquidFieldGradient(p));
    float shade = spread * outside * shadowParams.y * surfaceOpacity;
    return half4(float4(shadowColor * shade, shade));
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

/** Gaussian sigma (px) of the library's blur mask for a radius in dp (Skia's radius to sigma rule). */
internal fun kyantSigma(radiusDp: Float, density: Float): Float =
  if (radiusDp > 0f) 0.57735f * radiusDp * density + 0.5f else 0.5f
