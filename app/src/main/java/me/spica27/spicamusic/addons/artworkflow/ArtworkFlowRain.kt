// SPDX-License-Identifier: GPL-3.0-or-later
// Droplet effect and texture from toadstorm's RainyGlassShader (Unity), originally LGPL 2.1,
// used here under the GPL as section 3 of the LGPL allows. Ported to AGSL and modified in 2027.
package me.spica27.spicamusic.addons.artworkflow

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RawRes
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import org.intellij.lang.annotations.Language

/** One copy of the droplet texture is this many screen widths wide. Larger means bigger drops. */
private const val TILE_WIDTHS = 3f

/**
 * drops: red and green = the slope of a drop, blue = its shape.
 * phase: one random value per area, which decides how large that area's drop is.
 */
@Language("AGSL")
private val RAIN_SHADER =
    """
    uniform shader content;
    uniform shader drops;
    uniform shader phase;
    uniform float2 size;
    uniform float tile;

    half4 main(float2 coord) {
        half4 back = content.eval(coord);
        float2 at = coord / tile * 1024.0;
        float3 drop = float3(drops.eval(at).rgb);
        float shape = drop.b - fract(float(phase.eval(at).r) * 2.0);
        float mask = clamp(shape * 8.0, 0.0, 1.0);
        if (mask <= 0.0) { return back; }
        float2 n = drop.rg * 2.0 - 1.0;
        // Each drop is a small lens that shows another part of the flow.
        float2 from = clamp(coord + float2(n.x, -n.y) * 0.05 * size.x, float2(0.5), size - 0.5);
        float3 lens = float3(content.eval(from).rgb) * float3(0.862, 0.893, 0.896);
        // Light from above, and a darker rim.
        float rim = clamp(length(n), 0.0, 1.0);
        lens += 0.45 * (-n.y * 0.7 - n.x * 0.25) - 0.11 * rim * rim;
        float3 rgb = mix(float3(back.rgb), clamp(lens, float3(0.0), float3(float(back.a))), mask);
        return half4(half3(rgb), back.a);
    }
    """.trimIndent()

private class RainTextures(
    val drops: BitmapShader,
    val phase: BitmapShader,
)

private fun rainTexture(
    resources: Resources,
    @RawRes id: Int,
    filter: Int,
): BitmapShader {
    val options =
        BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
    val bitmap = resources.openRawResource(id).use { BitmapFactory.decodeStream(it, null, options) }
    return BitmapShader(checkNotNull(bitmap), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { filterMode = filter }
}

/** Puts rain drops over whatever is drawn inside. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun Modifier.artworkFlowRain(): Modifier {
    val resources = LocalContext.current.resources
    // Read off the main thread. Until then, or if it fails, the flow is shown without rain.
    val shader by produceState<RuntimeShader?>(null, resources) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    val textures =
                        RainTextures(
                            drops = rainTexture(resources, R.raw.artworkflow_rain_drops, BitmapShader.FILTER_MODE_LINEAR),
                            // Not smoothed, so neighbouring areas keep their own value.
                            phase = rainTexture(resources, R.raw.artworkflow_rain_phase, BitmapShader.FILTER_MODE_NEAREST),
                        )
                    RuntimeShader(RAIN_SHADER).apply {
                        setInputBuffer("drops", textures.drops)
                        setInputBuffer("phase", textures.phase)
                    }
                }.getOrNull()
            }
    }
    val ready = shader ?: return this
    return graphicsLayer {
        if (size.width < 1f || size.height < 1f) return@graphicsLayer
        ready.setFloatUniform("size", size.width, size.height)
        ready.setFloatUniform("tile", minOf(size.width, size.height) * TILE_WIDTHS)
        renderEffect = RenderEffect.createRuntimeShaderEffect(ready, "content").asComposeRenderEffect()
        clip = true
    }
}
