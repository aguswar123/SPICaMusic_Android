package me.spica27.spicamusic.addons.morph.liquid

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightAmbient
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightPlain
import me.spica27.spicamusic.addons.mainscreen.GlassOpt

/** The Liquid glass v2 "Glass look" values, resolved once for drawing. */
internal class MorphGlassSpec(
    private val v: Map<GlassOpt, Float>,
    private val highlightStyle: String,
) {
    private fun f(o: GlassOpt) = v[o] ?: o.default

    private fun on(o: GlassOpt) = f(o) > 0.5f

    val blurDp get() = f(GlassOpt.BlurRadius)
    val vibrancy get() = on(GlassOpt.Vibrancy)
    val brightness get() = f(GlassOpt.Brightness) / 100f
    val contrast get() = f(GlassOpt.Contrast) / 100f
    val saturation get() = f(GlassOpt.Saturation) / 100f
    val depthEffect get() = on(GlassOpt.DepthEffect)
    val chromatic get() = on(GlassOpt.Chromatic)
    val refractionHeightDp get() = f(GlassOpt.RefractionHeight)
    val refractionAmountDp get() = f(GlassOpt.RefractionAmount)
    val surfaceAlpha get() = f(GlassOpt.SurfaceAlpha) / 100f

    fun highlight(): Highlight? {
        if (!on(GlassOpt.HighlightOn)) return null
        val intensity = (f(GlassOpt.HighlightIntensity) / 100f).coerceIn(0f, 1f)
        val style: HighlightStyle =
            when (highlightStyle) {
                GlassHighlightPlain -> HighlightStyle.Plain(color = Color.White.copy(alpha = intensity))
                GlassHighlightAmbient -> HighlightStyle.Ambient(intensity = intensity)
                else ->
                    HighlightStyle.Default(
                        color = Color.White.copy(alpha = intensity),
                        angle = f(GlassOpt.HighlightAngle),
                        falloff = f(GlassOpt.HighlightFalloff) / 100f,
                    )
            }
        return Highlight(
            width = f(GlassOpt.HighlightWidth).dp,
            alpha = (f(GlassOpt.HighlightAlpha) / 100f).coerceIn(0f, 1f),
            style = style,
        )
    }

    fun shadow(): Shadow? =
        if (!on(GlassOpt.ShadowOn)) {
            null
        } else {
            Shadow(
                radius = f(GlassOpt.ShadowRadius).dp,
                offset = DpOffset(0.dp, f(GlassOpt.ShadowOffsetY).dp),
                color = Color.Black.copy(alpha = (f(GlassOpt.ShadowAlpha) / 100f).coerceIn(0f, 1f)),
            )
        }

    fun innerShadow(): InnerShadow? =
        if (!on(GlassOpt.InnerShadowOn)) {
            null
        } else {
            InnerShadow(
                radius = f(GlassOpt.InnerShadowRadius).dp,
                offset = DpOffset(0.dp, f(GlassOpt.InnerShadowOffsetY).dp),
                color = Color.Black.copy(alpha = (f(GlassOpt.InnerShadowAlpha) / 100f).coerceIn(0f, 1f)),
            )
        }
}
