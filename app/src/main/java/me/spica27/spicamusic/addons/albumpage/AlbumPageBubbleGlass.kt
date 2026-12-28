package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import me.spica27.spicamusic.addons.liquidglass.utils.GlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import kotlin.math.roundToInt

/** true = the "Bubble style" setting is Liquid glass. */
internal fun isGlassBubbles(values: Map<AlbumPageOpt, Float>): Boolean =
    values.getValue(AlbumPageOpt.BubbleStyle).roundToInt() == 1

/** What bubbles or buttons keep for themselves. Everything else comes from Liquid glass v2. */
internal data class AlbumGlassSpec(
    val corner: Float,
    val blur: Float,
    val refractHeight: Float,
    val refractAmount: Float,
)

internal fun bubbleGlassSpec(values: Map<AlbumPageOpt, Float>): AlbumGlassSpec =
    AlbumGlassSpec(
        corner = values.getValue(AlbumPageOpt.BubbleCorner),
        blur = values.getValue(AlbumPageOpt.BubbleBlur),
        refractHeight = values.getValue(AlbumPageOpt.BubbleRefractHeight),
        refractAmount = values.getValue(AlbumPageOpt.BubbleRefractAmount),
    )

internal fun buttonGlassSpec(values: Map<AlbumPageOpt, Float>): AlbumGlassSpec =
    AlbumGlassSpec(
        corner = values.getValue(AlbumPageOpt.ButtonCorner),
        blur = values.getValue(AlbumPageOpt.ButtonBlur),
        refractHeight = values.getValue(AlbumPageOpt.ButtonRefractHeight),
        refractAmount = values.getValue(AlbumPageOpt.ButtonRefractAmount),
    )

/** true = the "Button style" setting is Liquid glass. */
internal fun isGlassButtons(values: Map<AlbumPageOpt, Float>): Boolean =
    values.getValue(AlbumPageOpt.ButtonStyle).roundToInt() == 1

/**
 * The liquid glass of one bubble or button: the Liquid glass v2 look, with its own blur radius,
 * refraction height and refraction amount.
 */
@Composable
internal fun Modifier.albumGlass(
    backdrop: Backdrop,
    spec: AlbumGlassSpec,
): Modifier {
    // A CornerBasedShape, so the lens and the edge light get the real corner radius.
    val shape = remember(spec.corner) { RoundedCornerShape(spec.corner.dp) }
    val values = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val style = rememberGlassHighlightStyle()
    val look =
        remember(values, style, spec) {
            GlassLook(
                values +
                    (GlassOpt.BlurRadius to spec.blur) +
                    (GlassOpt.RefractionHeight to spec.refractHeight) +
                    (GlassOpt.RefractionAmount to spec.refractAmount),
                style,
            )
        }
    // Read while drawing, so a theme change always redraws the glass.
    val surface by rememberUpdatedState(MaterialTheme.colorScheme.surface)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { look.applyEffects(this) },
        highlight = { look.highlight() },
        shadow = { look.shadow() },
        innerShadow = { look.innerShadow() },
        onDrawSurface = { drawRect(surface.copy(alpha = surface.alpha * look.surfaceAlpha)) },
    )
}
