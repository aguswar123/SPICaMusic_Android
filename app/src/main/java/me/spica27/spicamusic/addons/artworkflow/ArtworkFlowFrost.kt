// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language

/** Width of one bump in dp at 100% size. */
private const val BUMP_DP = 5f

/** Width of one small water drop's space in dp at 100% size. */
private const val DROP_DP = 4.5f

/**
 * Frosted glass: soft bumps bend the picture under them and catch light from the top left.
 * The bumps stay still while the colors move behind them.
 */
@Language("AGSL")
private val FROST_SHADER =
    """
    uniform shader content;
    uniform float2 size;
    uniform float cell;
    uniform float amount;

    float rnd(float2 p) {
        float3 p3 = fract(float3(p.xyx) * 0.1031);
        p3 += dot(p3, p3.yzx + 33.33);
        return fract((p3.x + p3.y) * p3.z);
    }

    float smoothNoise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        return mix(
            mix(rnd(i), rnd(i + float2(1.0, 0.0)), u.x),
            mix(rnd(i + float2(0.0, 1.0)), rnd(i + float2(1.0, 1.0)), u.x),
            u.y);
    }

    float bumps(float2 p) {
        return smoothNoise(p) * 0.65 + smoothNoise(p * 2.3 + 17.0) * 0.35;
    }

    half4 main(float2 coord) {
        float2 p = coord / cell;
        float e = 0.35;
        float2 slope = float2(
            bumps(p + float2(e, 0.0)) - bumps(p - float2(e, 0.0)),
            bumps(p + float2(0.0, e)) - bumps(p - float2(0.0, e))) / (2.0 * e);
        float2 bent = clamp(coord + slope * cell * 1.5 * amount, float2(0.5), size - 0.5);
        half4 c = content.eval(bent);
        float light = dot(slope, float2(-0.53, -0.85));
        // The last term is very fine noise, which also hides color steps.
        float shine = light * 0.22 * amount + (rnd(coord) - 0.5) / 128.0;
        float3 rgb = float3(c.rgb) + shine * float(c.a);
        return half4(half3(clamp(rgb, float3(0.0), float3(float(c.a)))), c.a);
    }
    """.trimIndent()

/** A fogged window: a milky veil with water drops of three sizes. */
@Language("AGSL")
private val MIST_SHADER =
    """
    uniform shader content;
    uniform float2 size;
    uniform float cell;
    uniform float amount;
    uniform float haze;

    float rnd(float2 p) {
        float3 p3 = fract(float3(p.xyx) * 0.1031);
        p3 += dot(p3, p3.yzx + 33.33);
        return fract((p3.x + p3.y) * p3.z);
    }

    float smoothNoise(float2 p) {
        float2 i = floor(p);
        float2 f = fract(p);
        float2 u = f * f * (3.0 - 2.0 * f);
        return mix(
            mix(rnd(i), rnd(i + float2(1.0, 0.0)), u.x),
            mix(rnd(i + float2(0.0, 1.0)), rnd(i + float2(1.0, 1.0)), u.x),
            u.y);
    }

    // x, y: position inside the drop (-1..1). z: 1 inside a drop, 0 outside.
    float3 drop(float2 coord, float width, float seed, float chance, float stretch, float turn) {
        float s = sin(turn);
        float c = cos(turn);
        // The small turn keeps the drops of the big sizes upright enough, and hides the grid.
        float2 q = float2(c * coord.x - s * coord.y, s * coord.x + c * coord.y);
        float2 p = q / float2(width, width * stretch);
        float2 wobble = float2(
            smoothNoise(p * 1.7 + float2(seed, 0.0)),
            smoothNoise(p * 1.7 + float2(0.0, seed)));
        p += (wobble - 0.5) * 0.4;
        float2 id = floor(p);
        float r = 0.18 + 0.27 * rnd(id + float2(seed, 7.0));
        float2 centre = 0.5 + (float2(rnd(id + float2(seed + 3.0, 0.0)), rnd(id + float2(0.0, seed + 5.0))) - 0.5) * (1.0 - 2.0 * r);
        float2 n = (p - id - centre) / r;
        float patches = smoothNoise(coord / (cell * 20.0) + float2(seed, 0.0));
        float on = step(rnd(id + float2(11.0, seed)), chance * (0.35 + 1.3 * patches));
        float mask = (1.0 - smoothstep(0.75, 1.0, length(n))) * on;
        // Turned back, so the light comes from the same side for every size.
        return float3(c * n.x + s * n.y, c * n.y - s * n.x, mask);
    }

    float3 addDrop(float3 base, float3 veil, float2 coord, float3 d, float width, float strength) {
        if (d.z <= 0.0) { return base; }
        float2 n = d.xy;
        float l = length(n);
        // A drop is a small lens: it shows what is behind it, upside down and clear.
        float2 from = clamp(coord - n * width * 0.6, float2(0.5), size - 0.5);
        float3 lens = float3(content.eval(from).rgb);
        float light = dot(n, float2(0.45, 0.89));
        float shade = light * 0.2 * clamp(l, 0.0, 1.0) - 0.12 * smoothstep(0.55, 0.95, l) * (1.0 - clamp(light, 0.0, 1.0));
        float spot = 0.25 * (1.0 - smoothstep(0.08, 0.3, length(n + float2(0.3, 0.4))));
        float3 water = lens + veil * 0.35 + shade + spot;
        return mix(base, water, d.z * strength);
    }

    half4 main(float2 coord) {
        half4 src = content.eval(coord);
        float3 clear = float3(src.rgb);
        float lum = dot(clear, float3(0.299, 0.587, 0.114));
        float3 fog = mix(clear, float3(lum), 0.35 * haze);
        fog += (1.0 - fog) * 0.3 * haze;
        fog += (rnd(floor(coord / (cell * 0.27))) - 0.5) * 0.07 * amount;
        float strength = clamp(amount * 1.6, 0.0, 1.0);
        float3 veil = fog - clear;
        float3 rgb = fog;
        rgb = addDrop(rgb, veil, coord, drop(coord, cell, 1.0, 0.75, 1.0, 0.55), cell, 0.7 * strength);
        rgb = addDrop(rgb, veil, coord, drop(coord, cell * 2.9, 23.0, 0.4, 1.25, -0.16), cell * 2.9, strength);
        rgb = addDrop(rgb, veil, coord, drop(coord, cell * 6.7, 57.0, 0.16, 1.5, 0.08), cell * 6.7, strength);
        return half4(half3(clamp(rgb, float3(0.0), float3(float(src.a)))), src.a);
    }
    """.trimIndent()

/** Puts the glass over whatever is drawn inside. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun Modifier.artworkFlowFrost(settings: ArtworkFlowSettings): Modifier {
    val misted = settings.frostStyle == ArtworkFlowSettings.GLASS_MISTED
    // If the shader can't be made, the flow is shown without glass.
    val shader = remember(misted) { runCatching { RuntimeShader(if (misted) MIST_SHADER else FROST_SHADER) }.getOrNull() } ?: return this
    return graphicsLayer {
        if (size.width < 1f || size.height < 1f) return@graphicsLayer
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("cell", (if (misted) DROP_DP else BUMP_DP) * density * settings.frostSize)
        shader.setFloatUniform("amount", settings.frostTexture)
        if (misted) shader.setFloatUniform("haze", settings.frostHaze)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        clip = true
    }
}
