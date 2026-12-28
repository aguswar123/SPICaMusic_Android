package me.spica27.spicamusic.addons.materialglass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioRimStyle
import me.spica27.spicamusic.addons.liquidglass.utils.GlassLook
import me.spica27.spicamusic.addons.liquidglass.utils.grain
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues

/**
 * V2 glass over several shapes. [shapes] may read animation state: it is called while drawing,
 * so moving shapes redraw without recomposing.
 */
@Composable
internal fun Modifier.mergedGlass(
    backdrop: Backdrop,
    shapes: () -> List<GlassShape>,
    // Turns V2's saved Backdrop opacity (0..100) into the one to draw with.
    opacity: (saved: Float) -> Float = { it },
): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val values = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val style = rememberGlassHighlightStyle()
    val look = GlassLook(values, style, surface)
    fun value(opt: GlassOpt) = values[opt] ?: opt.default
    val tint = surface.copy(alpha = surface.alpha * look.surfaceAlpha)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { MergedShape(shapes()) },
        effects = {
            val saved = values[GlassOpt.BackdropOpacity] ?: GlassOpt.BackdropOpacity.default
            // The library's lens and grain are off, both are applied after its effects.
            GlassLook(
                values + (GlassOpt.RefractionHeight to 0f) + (GlassOpt.Grain to 0f) +
                    (GlassOpt.BackdropOpacity to opacity(saved)),
                style,
            ).applyEffects(this, edges = false)
            // The effects work in pixels scaled by the render quality.
            mergedLens(
                shapes = shapes().map { it.scaled(renderScale) },
                refractionHeight = value(GlassOpt.RefractionHeight).dp.toPx(),
                refractionAmount = value(GlassOpt.RefractionAmount).dp.toPx(),
                depthEffect = value(GlassOpt.DepthEffect) >= 0.5f,
                chromaticAberration = value(GlassOpt.Chromatic) >= 0.5f,
            )
            grain(value(GlassOpt.Grain) / 100f)
            look.applyEdges(this, shapes = shapes().map { it.scaled(renderScale) })
        },
        highlight = {
            look.highlight()?.let {
                val merged =
                    if (it.style is GlasmioRimStyle) GlasmioRimStyle(shapes()) else MergedHighlightStyle(it.style, shapes())
                it.copy(style = merged)
            }
        },
        shadow = { look.shadow() },
        innerShadow = { look.innerShadow() },
        onDrawSurface = { drawRect(tint) },
    )
}
