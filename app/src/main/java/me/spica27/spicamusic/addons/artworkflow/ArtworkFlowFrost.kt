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

/** Puts the glass over whatever is drawn inside. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun Modifier.artworkFlowFrost(
    texture: Float,
    bumpSize: Float,
): Modifier {
    // If the shader can't be made, the flow is shown without glass.
    val shader = remember { runCatching { RuntimeShader(FROST_SHADER) }.getOrNull() } ?: return this
    return graphicsLayer {
        if (size.width < 1f || size.height < 1f) return@graphicsLayer
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("cell", BUMP_DP * density * bumpSize)
        shader.setFloatUniform("amount", texture)
        renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        clip = true
    }
}
