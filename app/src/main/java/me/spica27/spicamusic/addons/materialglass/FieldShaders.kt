package me.spica27.spicamusic.addons.materialglass

// V2's lens, highlight and edge math (Backdrop, Copyright 2025 Kyant, Apache License 2.0),
// reading the menu's distance field instead of a rounded rect.

internal const val FieldSampling = """
uniform shader smoothedField;
uniform float smoothedFieldEnabled;
uniform float2 fieldCoordinateScale;
uniform float2 fieldCoordinateOffset;
uniform float2 fieldExtent;

// x = distance (negative inside), yz = outward direction.
float3 fieldAt(float2 p) {
    float2 q = clamp(p * fieldCoordinateScale + fieldCoordinateOffset, float2(0.5), fieldExtent - 0.5);
    return float3(smoothedField.eval(q).xyz);
}
"""

internal const val FieldLightShader = FieldSampling + """
uniform float ambient;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

half4 main(float2 coord) {
    float2 grad = fieldAt(coord).yz;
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

internal const val FieldEdgeShader = FieldSampling + """
float scene(float2 p) {
    return fieldAt(p).x;
}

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

private const val FieldDispersion = """
    half4 color = half4(0.0);

    half4 red = content.eval(refracted + spread);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refracted + spread * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refracted + spread * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refracted);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refracted - spread * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refracted - spread * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refracted - spread);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

internal const val FieldLensShader = """
uniform shader content;
uniform float padding;
uniform float renderScale;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;
uniform float2 center;
uniform float2 halfSize;
""" + FieldSampling + """
float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 p = (coord - float2(padding)) / renderScale;
    float3 field = fieldAt(p);
    float sd = field.x * renderScale;
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float2 centered = p - center;
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float2 direction = field.yz + depthEffect * centered / max(length(centered), 0.0001);
    float2 grad = direction / max(length(direction), 0.0001);
    float2 refracted = coord + d * grad;
    if (chromaticAberration <= 0.0) {
        return content.eval(refracted);
    }
    float2 spread = d * grad * clamp((centered.x * centered.y) / (halfSize.x * halfSize.y), -1.0, 1.0);
""" + FieldDispersion
