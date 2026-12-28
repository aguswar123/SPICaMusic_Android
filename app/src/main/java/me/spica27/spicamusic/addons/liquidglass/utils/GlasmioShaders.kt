package me.spica27.spicamusic.addons.liquidglass.utils

// Copied without changes from Glasmio (https://github.com/neoruaa/Glasmio, Apache License 2.0):
// GlassSdf.kt, NativeGlassEdges.kt, HighlightStyle.kt, GlassColorSpace.kt, NativeVibrantColorMatrix.kt.

private const val Sdf = """
float2 nativeGlassSafeNormal(float2 v) {
    return v / max(length(v), 0.000001);
}

float3 nativeGlassRoundedField(float2 point, float2 halfExtent, float2 radii, float normalMix) {
    if (min(abs(radii.x), abs(radii.y)) <= 0.000001) {
        float2 edge = abs(point) - halfExtent;
        float2 signs = float2(point.x < 0.0 ? -1.0 : 1.0, point.y < 0.0 ? -1.0 : 1.0);
        float2 normal = signs * (edge.x > edge.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
        float2 oval = nativeGlassSafeNormal(float2(point.x, point.y * halfExtent.x / max(halfExtent.y, 0.000001)));
        return float3(max(edge.x, edge.y), nativeGlassSafeNormal(mix(normal, oval, normalMix)));
    }
    float2 r = max(abs(radii), float2(0.001));
    float radius = min(r.x, r.y);
    float2 inverseAxis = radius / r;
    float2 local = point * inverseAxis;
    float2 extent = halfExtent * inverseAxis;
    float2 circle;

    float expandedRadius = radius * 1.5286649465560913;
    float2 curvature = clamp(2.8915570351735034 -
        1.4457785175867517 * (extent * 2.0) / expandedRadius, 0.0, 1.0);
    float baseRadius = mix(expandedRadius, radius, max(curvature.x, curvature.y));
    float2 edge = abs(local) - extent;
    circle = edge + baseRadius;
    float interior = min(max(circle.x, circle.y), 0.0);
    float2 z = max((edge + expandedRadius) / expandedRadius, 0.0);
    float largest = max(z.x, z.y);
    float t = largest > 0.0 ? clamp(min(z.x, z.y) / largest, 0.0, 1.0) : 0.0;
    float d = length(z);
    float polynomial = ((((-0.926054 * t + 3.15601) * t - 3.64122) * t +
        1.26803) * t + 0.268531) * t * t;
    float raw = d + 1.0 - 1.0 / (1.0 - polynomial * clamp(d, 0.0, 1.0));
    float alternate = 0.3458344340324402 +
        0.6541655659675598 * length(max(1.5286649465560913 * z - 0.528665, 0.0));
    float weight = clamp((z.y > z.x ? 1.0 : -1.0) * (t - 1.0) + 0.5, 0.0, 1.0);
    float corrected = mix(mix(raw, alternate, curvature.x), mix(raw, alternate, curvature.y), weight);
    float distance = interior + expandedRadius * float(half(corrected - 1.0));

    float2 positiveNormal = nativeGlassSafeNormal(max(circle, 0.0));
    if (positiveNormal.x + positiveNormal.y <= 0.0)
        positiveNormal = circle.x > circle.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    float2 normal = positiveNormal * float2(local.x < 0.0 ? -1.0 : 1.0, local.y < 0.0 ? -1.0 : 1.0);
    float2 oval = nativeGlassSafeNormal(float2(local.x, local.y * extent.x / max(extent.y, 0.000001)));
    normal = nativeGlassSafeNormal(mix(normal, oval, normalMix));
    // The native field transforms this normalized gradient without a second normalization.
    return float3(distance, normal * inverseAxis);
}
"""

private const val EdgeFns = """
float nativeGaussianTail(float value) {
    float x = clamp(value, -2.0, 2.0);
    float q = x * x;
    return (((0.00295448 * q - 0.03445430) * q + 0.168213) * q - 0.560546) * x + 0.5;
}
float nativeHighlightStrip(float depth, float height, float curvature, float aa) {
    float u = clamp(depth / max(height, 0.000001), 0.0, 1.0);
    float profile = mix(u < 1.0 ? 1.0 : 0.0, 1.0 - u, curvature);
    return profile * clamp(depth / aa + 0.5, 0.0, 1.0)
        * clamp((height - depth) / aa + 0.5, 0.0, 1.0);
}
float nativeHighlightAngular(float alignment, float threshold) {
    return clamp((alignment - threshold) / max(1.0 - threshold, 0.000001), 0.0, 1.0);
}
float nativeHighlightBias(float coverage, float bias) {
    return coverage / max(1.0 + bias * (1.0 - coverage), 0.000001);
}
float nativeGlassShapeCoverage(float3 field, float shapeAlpha) {
    float aa = max(abs(field.y) + abs(field.z), 0.0001);
    return clamp(.5 - field.x / aa, 0.0, 1.0) * shapeAlpha;
}
float nativeGlassStrokeKeyFill(float3 field, float density, float shapeAlpha, float threshold) {
    float aa = max(abs(field.y) + abs(field.z), .0001);
    float coverage = nativeGlassShapeCoverage(field, shapeAlpha);
    float height = .5333333333333333 * density;
    // Captured height + offset == 0 and offset < 0 selects stroke_mode in the CPU builder.
    float strip = (1.0 - coverage) * clamp((height - field.x) / aa + .5, 0.0, 1.0) * shapeAlpha;
    float key = strip * nativeHighlightAngular(field.y, threshold);
    float fill = strip * nativeHighlightAngular(-field.y, threshold);
    return nativeHighlightBias(key, .5) + nativeHighlightBias(fill, .5);
}
float nativeGlassRingCoverage(float shiftedDistance, float coverage, float density, float clear) {
    float a = shiftedDistance / (5.0 * density) * .7071067811865476;
    float b = (shiftedDistance + 4.0 * density) / (5.0 * density) * .7071067811865476;
    return clamp(nativeGaussianTail(a) - nativeGaussianTail(b), 0.0, 1.0)
        * .06 * (1.0 - clear) * coverage;
}
float4 nativeGlassBackgroundCompletion(float4 coveredFace, float3 original, float3 originalFace,
    float keyFill, float faceOpacity, float colorBias) {
    if (keyFill <= .000001) return coveredFace;
    float alpha = coveredFace.a;
    float3 color = coveredFace.rgb;
    if (alpha < 1.0) {
        float3 corrected = colorBias < 0.0 ? min(originalFace, original) : max(originalFace, original);
        float3 completion = mix(original, corrected, faceOpacity * keyFill);
        color += (1.0 - alpha) * completion;
    }
    color *= 1.0 + colorBias * keyFill * (3.0 - 2.0 * color);
    float extendedAlpha = alpha + (1.0 - alpha) * keyFill;
    if (alpha < 1.0) color -= (1.0 - extendedAlpha) * original;
    // Backdrop-relative RGB may be signed. Coverage and completion must not clamp it.
    return float4(color, extendedAlpha);
}
"""

private const val MaskFn = """
float nativeCasdfHighlightCoverage(float signedDistance, float2 gradient,
    float height, float angle, float curvature, float normalStrength) {
    float depth = -signedDistance;
    if (depth < -5.0 || normalStrength <= 0.0) return 0.0;
    float2 normal = normalize(gradient);
    float aa = max(abs(normal.x) + abs(normal.y), 0.0001);
    float alignment = dot(normal, float2(sin(angle), -cos(angle))) * normalStrength;
    float direct = nativeHighlightStrip(depth, height, curvature, aa);
    float diffuse = nativeHighlightStrip(depth, height * 8.0, 1.0, aa);
    float spread = cos(1.3962634015954636);
    float diffuseSpread = cos(1.3962634015954636 * 0.65);
    float key = direct * nativeHighlightAngular(alignment, spread);
    float fill = direct * nativeHighlightAngular(-alignment, spread);
    float diffuseKey = diffuse * nativeHighlightAngular(alignment, diffuseSpread);
    float diffuseFill = diffuse * nativeHighlightAngular(-alignment, diffuseSpread);
    return key + fill + nativeHighlightBias(diffuseKey, 11.333333333333334)
        + nativeHighlightBias(diffuseFill, 11.333333333333334);
}
"""

private const val ColorSpace = """
float3 glassLinearToNativeGamma(float3 value) {
    half3 v = half3(value);
    half3 magnitude = abs(v);
    half3 encoded = mix(
        half(1.055) * pow(max(magnitude, half3(0.0031308)), half3(0.41666666)) - half(0.055),
        half(12.92) * magnitude,
        step(magnitude, half3(0.0031308)));
    return float3(sign(v) * encoded);
}
float3 glassNativeGammaToLinear(float3 value) {
    half3 v = half3(value);
    half3 magnitude = abs(v);
    half3 decoded = mix(
        pow((max(magnitude, half3(0.04045)) + half(0.055)) * half(0.9478673), half3(2.4)),
        magnitude * half(0.07739938),
        step(magnitude, half3(0.04045)));
    return float3(sign(v) * decoded);
}
float3 glassWorkingToNativeGamma(float3 straightWorkingRgb) {
    return glassLinearToNativeGamma(toLinearSrgb(straightWorkingRgb));
}
float3 glassNativeGammaToWorking(float3 straightNativeRgb) {
    return fromLinearSrgb(glassNativeGammaToLinear(straightNativeRgb));
}
float4 glassWorkingToNativeGammaPremul(float4 value) {
    return float4(glassWorkingToNativeGamma(value.rgb / max(value.a, .000001)) * value.a, value.a);
}
float4 glassNativeGammaToWorkingPremul(float4 value) {
    return float4(glassNativeGammaToWorking(value.rgb / max(value.a, .000001)) * value.a, value.a);
}
"""

private const val Vibrant = """
float4 nativeVibrantColorMatrixApply(float4 mask, float4 sampledBackdrop,
    float4 row0, float4 row1, float4 row2, float4 row3, float4 bias, float2 clampParameters) {
    float4 inputColor = float4(sampledBackdrop.rgb / max(sampledBackdrop.a, 0.000001), sampledBackdrop.a);
    float4 transformed = float4(dot(row0, inputColor), dot(row1, inputColor),
        dot(row2, inputColor), dot(row3, inputColor)) + bias;
    float matrixAlpha = clamp(transformed.a, 0.0, 1.0);
    float4 result = float4(transformed.rgb * matrixAlpha, matrixAlpha) * mask.a;
    if (clampParameters.x > 0.0) {
        float3 straight = result.rgb / max(result.a, 0.000001);
        if (clampParameters.y > 0.0) {
            float maximum = max(max(straight.r, straight.g), straight.b);
            if (maximum > clampParameters.x) straight *= clampParameters.x / maximum;
        } else {
            straight = clamp(straight, float3(-0.75), float3(clampParameters.x));
        }
        result.rgb = straight * result.a;
    }
    return result;
}
float4 nativeVibrantColorMatrixApplyOver(float4 mask, float4 sampledBackdrop, float4 destination,
    float4 row0, float4 row1, float4 row2, float4 row3, float4 bias, float2 clampParameters) {
    float4 source = nativeVibrantColorMatrixApply(mask, sampledBackdrop,
        row0, row1, row2, row3, bias, clampParameters);
    return source + destination * (1.0 - source.a);
}

uniform float4 nativeVibrantRow0;
uniform float4 nativeVibrantRow1;
uniform float4 nativeVibrantRow2;
uniform float4 nativeVibrantRow3;
uniform float4 nativeVibrantBias;
uniform float2 nativeVibrantClamp;
float4 nativeVibrantColorMatrix(float4 mask, float4 sampledBackdrop) {
    return nativeVibrantColorMatrixApply(mask, sampledBackdrop,
        nativeVibrantRow0, nativeVibrantRow1, nativeVibrantRow2, nativeVibrantRow3,
        nativeVibrantBias, nativeVibrantClamp);
}
float4 nativeVibrantColorMatrixOver(float4 mask, float4 sampledBackdrop, float4 destination) {
    return nativeVibrantColorMatrixApplyOver(mask, sampledBackdrop, destination,
        nativeVibrantRow0, nativeVibrantRow1, nativeVibrantRow2, nativeVibrantRow3,
        nativeVibrantBias, nativeVibrantClamp);
}
"""

private const val VibrantMain = """
half4 main(half4 source, half4 destination) {
    if (source.a <= 0.0) return destination;
    float4 target = float4(destination);
    float3 nativeRgb = glassWorkingToNativeGamma(target.rgb / max(target.a, 0.000001));
    float4 sampled = float4(nativeRgb * target.a, target.a);
    float4 vibrant = nativeVibrantColorMatrixOver(float4(source), sampled, sampled);
    float3 working = glassNativeGammaToWorking(vibrant.rgb / max(vibrant.a, 0.000001));
    return half4(working * vibrant.a, vibrant.a);
}
"""

// Below: the glue for this app. One or several glass shapes, built from Glasmio's rounded field.
private const val Field = Sdf + EdgeFns + """
uniform int count;
uniform float4 rects[8];
uniform float radii[8];
uniform float merges[8];
uniform float density;
uniform float clearFraction;

float3 shapeField(float2 p) {
    float d = 100000.0;
    float2 n = float2(0.0, -1.0);
    float surfaceMerge = 0.0;
    for (int i = 0; i < 8; i++) {
        if (i < count) {
            float2 hs = (rects[i].zw - rects[i].xy) * 0.5;
            float3 f = nativeGlassRoundedField(p - (rects[i].xy + hs), hs, float2(radii[i]), 0.0);
            float k = max(merges[i], surfaceMerge);
            float h = k <= 0.0 ? (d < f.x ? 1.0 : 0.0) : clamp(0.5 + 0.5 * (f.x - d) / k, 0.0, 1.0);
            d = mix(f.x, d, h) - k * h * (1.0 - h);
            n = mix(f.yz, n, h);
            surfaceMerge = mix(merges[i], surfaceMerge, h);
        }
    }
    return float3(d, n / max(length(n), 0.000001));
}
"""

/** Highlight coverage as white. */
internal const val GlasmioMaskShader = Field + MaskFn + """
uniform float height;
uniform float angle;
uniform float curvature;

half4 main(float2 p) {
    float3 field = shapeField(p);
    float m = nativeCasdfHighlightCoverage(field.x, field.yz, height, angle, curvature, 1.0);
    return half4(half(clamp(m, 0.0, 1.0)));
}
"""

/** Where the outline and shade go: red = outline, green = shade, blue = inside the shape. */
internal const val GlasmioEdgeMaskShader = Field + """
uniform float threshold;
uniform float strength;

half4 main(float2 p) {
    float3 field = shapeField(p);
    float coverage = nativeGlassShapeCoverage(field, 1.0);
    float key = coverage < 1.0 ? nativeGlassStrokeKeyFill(field, density, 1.0, threshold) * strength : 0.0;
    float shifted = shapeField(p - float2(0.0, 8.0 * density)).x;
    float ring = nativeGlassRingCoverage(shifted, coverage, density, clearFraction);
    return half4(half(clamp(key, 0.0, 1.0)), half(ring), half(coverage), 1.0);
}
"""

/** Blends the outline and shade with the pixels already drawn, as in Glasmio's material. */
internal const val GlasmioEdgeBlender = EdgeFns + ColorSpace + """
uniform float4 tint;

half4 main(half4 source, half4 destination) {
    float key = source.r;
    float ring = source.g;
    float coverage = source.b;
    if ((key <= 0.001 && ring <= 0.001) || destination.a <= 0.0) return destination;
    float4 target = float4(destination);
    float3 original = glassWorkingToNativeGamma(target.rgb / target.a);
    float3 originalFace = mix(original, tint.rgb, tint.a);
    float4 covered = float4(original * coverage, coverage);
    covered.rgb *= 1.0 - ring;
    covered.a = covered.a * (1.0 - ring) + ring * coverage;
    float4 completed = nativeGlassBackgroundCompletion(covered, original, originalFace, key, 1.0, -.3);
    float3 color = completed.rgb + (1.0 - completed.a) * original;
    float3 working = glassNativeGammaToWorking(clamp(color, 0.0, 1.0));
    return half4(half3(working * target.a), half(target.a));
}
"""

/** Glasmio's vibrant highlight blend. */
internal const val GlasmioHighlightBlender = ColorSpace + Vibrant + VibrantMain

internal val GlasmioRegularMatrix =
    floatArrayOf(
        1.1201999187f, -.1894000024f, -.0189999994f, 0f, .1471000016f,
        -.0562999994f, .9870999455f, -.0190999992f, 0f, .1471000016f,
        -.0562999994f, -.1893000007f, 1.1574000120f, 0f, .1471000016f,
        0f, 0f, 0f, 1f, 0f,
    )

internal val GlasmioClearMatrix =
    floatArrayOf(
        1.3191999197f, -.0477999970f, -.0046999999f, 0f, .1999999881f,
        -.0142000001f, 1.2855999470f, -.0047999998f, 0f, .1999999881f,
        -.0142000001f, -.0475999974f, 1.3284999132f, 0f, .1999999881f,
        0f, 0f, 0f, 1f, 0f,
    )
