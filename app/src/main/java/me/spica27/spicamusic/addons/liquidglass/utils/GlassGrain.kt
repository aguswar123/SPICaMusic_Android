package me.spica27.spicamusic.addons.liquidglass.utils

import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.runtimeShaderEffect

// Static noise added on top of the finished glass. The triangular noise removes banding in
// the blurred gradients (dithering), and at higher values it works as film grain.
// The color is premultiplied, so the noise is scaled by alpha and kept inside 0..alpha.
private const val GrainShader = """
uniform shader content;
uniform float amount;

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float2 p = floor(coord);
    float n = hash12(p) + hash12(p + 17.0) - 1.0;
    half3 rgb = c.rgb + half3(n * amount) * c.a;
    return half4(clamp(rgb, half3(0.0), half3(c.a)), c.a);
}
"""

/** Adds grain / dither noise. [amount] is 0..1, where 1 is about +-10% brightness. */
internal fun BackdropEffectScope.grain(amount: Float) {
    if (amount <= 0f) return
    runtimeShaderEffect("GlassGrain", GrainShader, "content") {
        setFloatUniform("amount", amount * 0.1f)
    }
}
