package me.spica27.spicamusic.addons.colorfulx.engine

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import org.intellij.lang.annotations.Language
import kotlin.math.roundToInt

/**
 * The original Metal kernel `blend_colors`, rewritten as AGSL (Android 13+).
 * Same steps: jitter the sample position by `noise`, weight every color point by
 * 1 / (bias + distance^power), blend in LAB, convert to sRGB, premultiply by opacity.
 */
internal object ColorfulXShaderSource {
    @Language("AGSL")
    val AGSL =
        """
        uniform float2 u_res;
        uniform float u_count;
        uniform float u_bias;
        uniform float u_power;
        uniform float u_noise;
        uniform float2 u_points[8];
        uniform float4 u_colors[8];

        float2 hash23(float3 p3) {
            p3 = fract(p3 * float3(443.897, 441.423, 0.0973));
            p3 += dot(p3, p3.yzx + 19.19);
            return fract((p3.xx + p3.yz) * p3.zy);
        }

        float lab_inv(float t) {
            float c = t * t * t;
            if (c > 0.008856) { return c; }
            return (t - 0.137931034) / 7.787;
        }

        float srgb_enc(float v) {
            if (v > 0.0031308) { return 1.055 * pow(v, 0.41666667) - 0.055; }
            return 12.92 * v;
        }

        float3 lab_to_rgb(float3 lab) {
            float y = (lab.x + 16.0) / 116.0;
            float x = lab.y / 500.0 + y;
            float z = y - lab.z / 200.0;
            y = lab_inv(y);
            x = lab_inv(x);
            z = lab_inv(z);
            x = 95.047 * x / 100.0;
            y = 100.0 * y / 100.0;
            z = 108.883 * z / 100.0;
            float r = x * 3.2406 + y * -1.5372 + z * -0.4986;
            float g = x * -0.9689 + y * 1.8758 + z * 0.0415;
            float b = x * 0.0557 + y * -0.2040 + z * 1.0570;
            return float3(srgb_enc(r), srgb_enc(g), srgb_enc(b));
        }

        half4 main(float2 fragCoord) {
            float2 gid = floor(fragCoord);
            float width = u_res.x;
            float height = u_res.y;
            float2 n = hash23(float3(gid / float2(width, width), 0.0));
            float2 uv = (gid + float2(sin(n.x * 6.2831853), sin(n.y * 6.2831853)) * u_noise) / float2(width, width);

            float total = 0.0;
            float4 col = float4(0.0);
            for (int i = 0; i < 8; i++) {
                if (float(i) >= u_count) { break; }
                float2 pos = u_points[i] * float2(1.0, height / width);
                float dist = length(uv - pos);
                float c = 1.0 / (u_bias + pow(dist, u_power));
                total += c;
                col += u_colors[i] * c;
            }
            if (total <= 0.0) { return half4(0.0); }
            col = col / total;

            float alpha = clamp(col.w, 0.0, 1.0);
            float3 rgb = lab_to_rgb(col.xyz) * alpha;
            return half4(half3(clamp(rgb, 0.0, 1.0)), half(alpha));
        }
        """.trimIndent()
}

/**
 * Draws one engine frame with the AGSL shader. Android 13+ only.
 * If the shader does not compile or a uniform is rejected, it switches itself off
 * (draws nothing) instead of crashing the app.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class ColorfulXShaderRenderer {
    private val shader: RuntimeShader? = runCatching { RuntimeShader(ColorfulXShaderSource.AGSL) }.getOrNull()
    private val brush: ShaderBrush? = shader?.let { ShaderBrush(it) }
    private var failed = false

    val isAvailable: Boolean get() = brush != null && !failed

    /**
     * Draws into [scope]. With [renderScale] below 1 the gradient is first drawn in a smaller
     * offscreen [layer] and then stretched, which saves GPU work (the gradient is very soft).
     */
    fun draw(
        scope: DrawScope,
        layer: GraphicsLayer,
        frame: ColorfulXFrame,
        renderScale: Float,
    ) {
        val sh = shader ?: return
        val br = brush ?: return
        if (failed) return
        with(scope) {
            val s = renderScale.coerceIn(0.1f, 1f)
            if (s >= 0.999f) {
                if (!setUniforms(sh, frame, size.width, size.height)) return
                drawRect(br)
            } else {
                val w = (size.width * s).roundToInt().coerceAtLeast(1)
                val h = (size.height * s).roundToInt().coerceAtLeast(1)
                if (!setUniforms(sh, frame, w.toFloat(), h.toFloat())) return
                layer.record(this, layoutDirection, IntSize(w, h)) { drawRect(br) }
                withTransform({ scale(size.width / w, size.height / h, pivot = Offset.Zero) }) {
                    drawLayer(layer)
                }
            }
        }
    }

    private fun setUniforms(
        sh: RuntimeShader,
        f: ColorfulXFrame,
        width: Float,
        height: Float,
    ): Boolean =
        try {
            sh.setFloatUniform("u_res", width, height)
            sh.setFloatUniform("u_count", f.pointCount.toFloat())
            sh.setFloatUniform("u_bias", f.bias)
            sh.setFloatUniform("u_power", f.power)
            sh.setFloatUniform("u_noise", f.noise)
            sh.setFloatUniform("u_points", f.points)
            sh.setFloatUniform("u_colors", f.colors)
            true
        } catch (e: Exception) {
            failed = true
            false
        }
}
