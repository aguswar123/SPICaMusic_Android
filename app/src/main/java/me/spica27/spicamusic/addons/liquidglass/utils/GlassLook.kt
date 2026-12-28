package me.spica27.spicamusic.addons.liquidglass.utils

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightAmbient
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightEdge
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightGlasmio
import me.spica27.spicamusic.addons.mainscreen.GlassHighlightPlain
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.materialglass.GlassShape
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues

private val GlassLookOpts: List<GlassOpt> = GlassOpt.entries.filter { it.group.card == GlassCard.Glass }

/** The shared Glass look (Liquid glass v2 -> Glass look) as Backdrop library objects. */
internal class GlassLook(
    private val v: Map<GlassOpt, Float>,
    private val style: String,
    /** Color of the surface tint drawn over the glass. */
    private val surface: Color = Color.Unspecified,
) {
    private fun f(o: GlassOpt) = v[o] ?: o.default

    private fun on(o: GlassOpt) = f(o) >= 0.5f

    private fun pct(o: GlassOpt) = f(o) / 100f

    /** Opacity of the surface tint (Surface tint opacity). */
    val surfaceAlpha: Float get() = pct(GlassOpt.SurfaceAlpha)

    /** Vibrancy, color controls, opacity, blur and lens, in the order of the library. */
    fun applyEffects(scope: BackdropEffectScope, lensScale: Float = 1f, edges: Boolean = true) {
        with(scope) {
            // Must come first: it scales the blur, lens and corner sizes that follow.
            renderScale = pct(GlassOpt.RenderQuality)
            smoothDownscale = on(GlassOpt.SmoothDownscale)
            if (on(GlassOpt.Vibrancy)) vibrancy()
            colorControls(pct(GlassOpt.Brightness), pct(GlassOpt.Contrast), pct(GlassOpt.Saturation))
            val backdropAlpha = pct(GlassOpt.BackdropOpacity)
            if (backdropAlpha < 1f) opacity(backdropAlpha)
            blur(f(GlassOpt.BlurRadius).dp.toPx())
            lens(
                f(GlassOpt.RefractionHeight).dp.toPx() * lensScale,
                f(GlassOpt.RefractionAmount).dp.toPx() * lensScale,
                on(GlassOpt.DepthEffect),
                on(GlassOpt.Chromatic),
            )
            // Last, so the noise is not blurred or bent by the effects before it.
            grain(pct(GlassOpt.Grain))
        }
        if (edges) applyEdges(scope, lensScale)
    }

    /** The Glasmio edges, when that style is selected. Must be the last effect. */
    fun applyEdges(
        scope: BackdropEffectScope,
        strength: Float = 1f,
        shapes: List<GlassShape>? = null,
    ) {
        if (style != GlassHighlightGlasmio || !on(GlassOpt.HighlightOn)) return
        val tint = if (surface == Color.Unspecified) surface else surface.copy(alpha = surface.alpha * surfaceAlpha)
        scope.glasmioEdges(tint, strength.coerceIn(0f, 1f), shapes)
    }

    fun highlight(): Highlight? {
        if (style == GlassHighlightGlasmio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!on(GlassOpt.HighlightOn)) return null
            return Highlight(width = 1.dp, blurRadius = 0.dp, alpha = 1f, style = GlasmioRimStyle())
        }
        if (style == GlassHighlightEdge && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!on(GlassOpt.HighlightOn)) return null
            val strength = if (on(GlassOpt.EdgeHighlightOn)) pct(GlassOpt.EdgeStrength) else 0f
            val outline = if (on(GlassOpt.EdgeOutlineOn)) pct(GlassOpt.EdgeOutlineStrength) else 0f
            val shade = pct(GlassOpt.EdgeShade)
            if (strength <= 0f && outline <= 0f && shade <= 0f) return null
            val height = f(GlassOpt.EdgeWidth)
            val outlineWidth = f(GlassOpt.EdgeOutlineWidth)
            return Highlight(
                // The stroke must be wide enough for the soft glow (8x the band) and the soft shade.
                width = maxOf(height * 8f, 1f, if (shade > 0f) 19f else 0f).dp,
                blurRadius = 0.dp,
                alpha = 1f,
                style = EdgeHighlightStyle(
                    angle = f(GlassOpt.EdgeAngle),
                    falloff = pct(GlassOpt.EdgeFalloff),
                    heightDp = height,
                    strength = strength,
                    outlineWidthDp = outlineWidth,
                    outlineStrength = outline,
                    shade = shade,
                ),
            )
        }
        if (!on(GlassOpt.HighlightOn)) return null
        val highlightStyle: HighlightStyle = when (style) {
            GlassHighlightPlain -> HighlightStyle.Plain()
            GlassHighlightAmbient -> HighlightStyle.Ambient(pct(GlassOpt.HighlightIntensity))
            else -> HighlightStyle.Default(
                angle = f(GlassOpt.HighlightAngle),
                falloff = pct(GlassOpt.HighlightFalloff),
            )
        }
        return Highlight(
            width = f(GlassOpt.HighlightWidth).dp,
            blurRadius = f(GlassOpt.HighlightBlur).dp,
            alpha = pct(GlassOpt.HighlightAlpha),
            style = highlightStyle,
        )
    }

    fun shadow(): Shadow? {
        if (!on(GlassOpt.ShadowOn)) return null
        return Shadow(
            radius = f(GlassOpt.ShadowRadius).dp,
            offset = DpOffset(f(GlassOpt.ShadowOffsetX).dp, f(GlassOpt.ShadowOffsetY).dp),
            color = (if (on(GlassOpt.ShadowWhite)) Color.White else Color.Black).copy(alpha = pct(GlassOpt.ShadowAlpha)),
        )
    }

    fun innerShadow(): InnerShadow? {
        if (!on(GlassOpt.InnerShadowOn)) return null
        return InnerShadow(
            radius = f(GlassOpt.InnerShadowRadius).dp,
            offset = DpOffset(f(GlassOpt.InnerShadowOffsetX).dp, f(GlassOpt.InnerShadowOffsetY).dp),
            color = (if (on(GlassOpt.InnerShadowWhite)) Color.White else Color.Black).copy(alpha = pct(GlassOpt.InnerShadowAlpha)),
        )
    }
}

@Composable
internal fun rememberGlassLook(): GlassLook {
    val values = rememberGlassValues(GlassLookOpts)
    val style = rememberGlassHighlightStyle()
    val surface = MaterialTheme.colorScheme.surface
    return remember(values, style, surface) { GlassLook(values, style, surface) }
}
