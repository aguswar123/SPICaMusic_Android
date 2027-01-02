package me.spica27.spicamusic.addons.materialglass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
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
): Modifier = mergedGlass(backdrop, shapes, null, opacity)

/** The same with its own [blur] in dp, where one is given. */
@Composable
internal fun Modifier.mergedGlass(
    backdrop: Backdrop,
    shapes: () -> List<GlassShape>,
    blur: Float?,
    opacity: (saved: Float) -> Float,
): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val saved = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val values = if (blur == null) saved else saved + (GlassOpt.BlurRadius to blur)
    val style = rememberGlassHighlightStyle()
    val look = GlassLook(values, style)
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
            ).applyEffects(this)
            // The effects work in pixels scaled by the render quality.
            mergedLens(
                shapes = shapes().map { it.scaled(renderScale) },
                refractionHeight = value(GlassOpt.RefractionHeight).dp.toPx(),
                refractionAmount = value(GlassOpt.RefractionAmount).dp.toPx(),
                depthEffect = value(GlassOpt.DepthEffect) >= 0.5f,
                chromaticAberration = value(GlassOpt.Chromatic) >= 0.5f,
            )
            grain(value(GlassOpt.Grain) / 100f)
        },
        highlight = {
            look.highlight()?.let { it.copy(style = MergedHighlightStyle(it.style, shapes())) }
        },
        shadow = { look.shadow() },
        innerShadow = { look.innerShadow() },
        onDrawSurface = { drawRect(tint) },
    )
}
