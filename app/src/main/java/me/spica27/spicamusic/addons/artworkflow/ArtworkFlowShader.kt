// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from Coda (NowPlayingFluidBackground.swift, Metal) to AGSL and modified in 2026.
package me.spica27.spicamusic.addons.artworkflow

/** AGSL version of Coda's artwork flow fragment shader. Needs Android 13. */
internal const val ARTWORK_FLOW_SHADER = """
uniform shader cover;
uniform float2 coverSize;
uniform shader prevCover;
uniform float2 prevSize;
uniform float blend;
uniform float warp;
uniform float saturation;
uniform float brightness;
uniform float floatingCover;
uniform float2 size;
uniform float time;
uniform float darkness;
uniform float contrast;
uniform float energy;
uniform float pulse;
uniform float melodyPulse;
uniform float melody;
uniform float detail;
uniform float band[6];

float2 homeOf(int i) {
    if (i == 0) return float2(0.24, 0.82);
    if (i == 1) return float2(0.78, 0.76);
    if (i == 2) return float2(0.30, 0.48);
    if (i == 3) return float2(0.72, 0.42);
    if (i == 4) return float2(0.46, 0.20);
    return float2(0.82, 0.14);
}
float radiusOf(int i) {
    if (i == 0) return 0.60;
    if (i == 1) return 0.54;
    if (i == 2) return 0.46;
    if (i == 3) return 0.42;
    if (i == 4) return 0.37;
    return 0.32;
}
float lensOf(int i) {
    if (i == 0) return 0.413;
    if (i == 1) return 0.387;
    if (i == 2) return 0.333;
    if (i == 3) return 0.320;
    return 0.307;
}
float twistOf(int i) {
    if (i == 0) return 0.336;
    if (i == 1) return -0.304;
    if (i == 2) return 0.288;
    if (i == 3) return -0.288;
    if (i == 4) return 0.304;
    return -0.320;
}
float2 rotatePoint(float2 p, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * p.x + s * p.y, c * p.y - s * p.x);
}
float swell() {
    return band[0] * 0.6 + band[1] * 0.4;
}

// Six soft lenses, one per music band.
float2 lensUV(float2 uv) {
    float2 aspect = size / min(size.x, size.y);
    float2 shift = float2(0.0);
    float pull = 0.0;
    for (int i = 0; i < 6; i++) {
        float level = band[i];
        if (level >= 0.001) {
            float phase = float(i) * 1.7;
            float2 c = homeOf(i)
                + float2(sin(time * 0.07 + phase), cos(time * 0.06 + phase * 1.3)) * 0.07
                + normalize(homeOf(i) - 0.5) * level * 0.12;
            float2 d = (uv - c) * aspect;
            float2 oval = rotatePoint(d, time * 0.05 + float(i) * 1.1)
                * float2(1.0 / (1.0 + level * 0.6), 1.0 + level * 0.2);
            float r = radiusOf(i) * (0.9 + level * 0.15);
            float f = exp(-dot(oval, oval) / (r * r)) * level;
            float w = f * lensOf(i);
            shift += (rotatePoint(d, twistOf(i) * f) * (1.0 - w) - d) / aspect;
            pull += w;
        }
    }
    return uv + shift * min(1.0, 0.44 / max(pull, 0.001));
}

float3 art(float2 uv) {
    return float3(cover.eval(uv * coverSize).rgb);
}

// Three rotating copies of the cover.
float3 layers(float2 uv) {
    float2 pt = (uv - 0.5) * size;
    float side = max(size.x, size.y);
    float zoom = 1.0 + energy * 0.02 + swell() * 0.053 + pulse * 0.06 + melodyPulse * 0.03;
    float3 col = art(rotatePoint(pt, time * 0.065) / (length(size) * zoom) + 0.5);
    for (int i = 1; i < 3; i++) {
        float a = i == 1 ? -time * 0.085 + 1.7 : time * 0.055 + 3.8;
        float2 off = i == 1 ? float2(-0.36, -0.27) : float2(0.32, 0.30);
        off += float2(sin(time * 0.09 + float(i)), cos(time * 0.07 + float(i))) * (0.12 + melody * 0.045);
        float2 s = rotatePoint(pt / (side * zoom) - off, a) + 0.5;
        float e = min(min(s.x, s.y), min(1.0 - s.x, 1.0 - s.y));
        col = mix(col, art(s), smoothstep(0.0, 0.24, e) * 0.78);
    }
    return col;
}

// The flow with the soft floating copy of the cover on top.
float3 composition(float2 lensed, float2 folded) {
    float3 flow = layers(folded);
    float shortSide = min(size.x, size.y);
    float2 motifSize = coverSize / max(coverSize.x, coverSize.y) * shortSide * 1.42;
    float wide = smoothstep(1.0, 1.6, size.x / size.y);
    float2 drift = float2(sin(time * 0.27) * 0.085, sin(time * 0.21) * 0.055) * shortSide;
    float breathe = 1.0 + energy * 0.013 + swell() * 0.06 + pulse * 0.027;
    float2 pt = (lensed - float2(mix(0.5, 0.65, wide), 0.48)) * size - drift;
    float2 m = rotatePoint(pt, sin(time * 0.19) * 0.11) / (motifSize * breathe) + 0.5;
    float2 edge = smoothstep(float2(0.0), float2(0.18), min(m, 1.0 - m));
    return mix(flow, art(m), min(1.0, 0.54 * floatingCover) * edge.x * edge.y);
}

float3 artPrev(float2 uv) {
    return float3(prevCover.eval(uv * prevSize).rgb);
}

// Three rotating copies of the cover.
float3 layersPrev(float2 uv) {
    float2 pt = (uv - 0.5) * size;
    float side = max(size.x, size.y);
    float zoom = 1.0 + energy * 0.02 + swell() * 0.053 + pulse * 0.06 + melodyPulse * 0.03;
    float3 col = artPrev(rotatePoint(pt, time * 0.065) / (length(size) * zoom) + 0.5);
    for (int i = 1; i < 3; i++) {
        float a = i == 1 ? -time * 0.085 + 1.7 : time * 0.055 + 3.8;
        float2 off = i == 1 ? float2(-0.36, -0.27) : float2(0.32, 0.30);
        off += float2(sin(time * 0.09 + float(i)), cos(time * 0.07 + float(i))) * (0.12 + melody * 0.045);
        float2 s = rotatePoint(pt / (side * zoom) - off, a) + 0.5;
        float e = min(min(s.x, s.y), min(1.0 - s.x, 1.0 - s.y));
        col = mix(col, artPrev(s), smoothstep(0.0, 0.24, e) * 0.78);
    }
    return col;
}

// The flow with the soft floating copy of the cover on top.
float3 compositionPrev(float2 lensed, float2 folded) {
    float3 flow = layersPrev(folded);
    float shortSide = min(size.x, size.y);
    float2 motifSize = prevSize / max(prevSize.x, prevSize.y) * shortSide * 1.42;
    float wide = smoothstep(1.0, 1.6, size.x / size.y);
    float2 drift = float2(sin(time * 0.27) * 0.085, sin(time * 0.21) * 0.055) * shortSide;
    float breathe = 1.0 + energy * 0.013 + swell() * 0.06 + pulse * 0.027;
    float2 pt = (lensed - float2(mix(0.5, 0.65, wide), 0.48)) * size - drift;
    float2 m = rotatePoint(pt, sin(time * 0.19) * 0.11) / (motifSize * breathe) + 0.5;
    float2 edge = smoothstep(float2(0.0), float2(0.18), min(m, 1.0 - m));
    return mix(flow, artPrev(m), min(1.0, 0.54 * floatingCover) * edge.x * edge.y);
}

half4 main(float2 coord) {
    float2 screen = coord / size;
    float2 lensed = lensUV(screen);
    float2 uv = lensed;
    float2 p = uv - 0.5;
    float fold = 0.065 + energy * 0.02 + swell() * 0.08 + pulse * 0.06 + melody * 0.04 + melodyPulse * 0.028;
    uv += float2(sin(p.y * 7.0 + time * 0.31), cos(p.x * 6.0 - time * 0.27)) * (detail * 0.008 * warp);
    uv += float2(sin(p.y * 4.8 + time * 0.13), cos(p.x * 4.1 - time * 0.11)) * (fold * warp);
    uv = rotatePoint(uv - 0.5, sin(time * 0.10) * 0.13 + pulse * 0.04) * 0.84 + 0.5;

    float3 col;
    if (blend >= 0.999) {
        col = composition(lensed, uv);
    } else if (blend <= 0.001) {
        col = compositionPrev(lensed, uv);
    } else {
        col = mix(compositionPrev(lensed, uv), composition(lensed, uv), blend);
    }
    float3 weights = float3(0.299, 0.587, 0.114);
    float lum = dot(col, weights);
    col = clamp(float3(lum) + (col - float3(lum)) * (1.65 * saturation), 0.0, 1.0);
    col *= mix(0.98, 0.73, darkness);
    float peak = max(col.r, max(col.g, col.b));
    float bright = dot(col, weights);
    float high = mix(peak, bright, 0.65 * (1.0 - darkness) * (1.0 - contrast));
    col *= min(1.0, (mix(0.80, 0.68, darkness) - contrast * 0.10) / max(high, 0.001));
    col *= brightness;
    float shade = mix(smoothstep(0.55, 1.0, screen.y) * 0.05, smoothstep(0.15, 1.0, screen.y) * 0.14, darkness);
    col *= 1.0 - shade - smoothstep(0.28, 0.75, length(screen - 0.5)) * (0.10 * darkness) - contrast * 0.10;
    float noise = fract(52.9829189 * fract(dot(coord, float2(0.06711056, 0.00583715)))) - 0.5;
    col = max(col, float3(0.015)) + noise / 255.0;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
