package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.animation.PageMotion
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import me.spica27.spicamusic.addons.liquidglass.utils.EdgeHighlightStyle
import kotlin.math.roundToInt

/** true = the "Bubble style" setting is Liquid glass. */
internal fun isGlassBubbles(values: Map<AlbumPageOpt, Float>): Boolean =
    values.getValue(AlbumPageOpt.BubbleStyle).roundToInt() == 1

/** The glass settings of one kind of element (bubbles or buttons). */
internal data class AlbumGlassSpec(
    val corner: Float,
    val tintMode: Int,
    val tint: Float,
    val blur: Float,
    val refractHeight: Float,
    val refractAmount: Float,
    val edgeWidth: Float,
    val white: Float,
    val angle: Float,
    val falloff: Float,
    val top: Float,
    val bottom: Float,
    val shade: Float,
    val outlineWidth: Float,
    val outline: Float,
    val darkAngle: Float,
    val darkFalloff: Float,
)

internal fun bubbleGlassSpec(values: Map<AlbumPageOpt, Float>): AlbumGlassSpec =
    AlbumGlassSpec(
        corner = values.getValue(AlbumPageOpt.BubbleCorner),
        tintMode = values.getValue(AlbumPageOpt.BubbleTintMode).roundToInt(),
        tint = values.getValue(AlbumPageOpt.BubbleTint),
        blur = values.getValue(AlbumPageOpt.BubbleBlur),
        refractHeight = values.getValue(AlbumPageOpt.BubbleRefractHeight),
        refractAmount = values.getValue(AlbumPageOpt.BubbleRefractAmount),
        edgeWidth = values.getValue(AlbumPageOpt.BubbleEdgeWidth),
        white = values.getValue(AlbumPageOpt.BubbleWhite),
        angle = values.getValue(AlbumPageOpt.BubbleAngle),
        falloff = values.getValue(AlbumPageOpt.BubbleFalloff),
        top = values.getValue(AlbumPageOpt.BubbleTop),
        bottom = values.getValue(AlbumPageOpt.BubbleBottom),
        shade = values.getValue(AlbumPageOpt.BubbleShade),
        outlineWidth = values.getValue(AlbumPageOpt.BubbleOutlineWidth),
        outline = values.getValue(AlbumPageOpt.BubbleOutline),
        darkAngle = values.getValue(AlbumPageOpt.BubbleDarkAngle),
        darkFalloff = values.getValue(AlbumPageOpt.BubbleDarkFalloff),
    )

internal fun buttonGlassSpec(values: Map<AlbumPageOpt, Float>): AlbumGlassSpec =
    AlbumGlassSpec(
        corner = values.getValue(AlbumPageOpt.ButtonCorner),
        tintMode = values.getValue(AlbumPageOpt.ButtonTintMode).roundToInt(),
        tint = values.getValue(AlbumPageOpt.ButtonTint),
        blur = values.getValue(AlbumPageOpt.ButtonBlur),
        refractHeight = values.getValue(AlbumPageOpt.ButtonRefractHeight),
        refractAmount = values.getValue(AlbumPageOpt.ButtonRefractAmount),
        edgeWidth = values.getValue(AlbumPageOpt.ButtonEdgeWidth),
        white = values.getValue(AlbumPageOpt.ButtonWhite),
        angle = values.getValue(AlbumPageOpt.ButtonAngle),
        falloff = values.getValue(AlbumPageOpt.ButtonFalloff),
        top = values.getValue(AlbumPageOpt.ButtonTop),
        bottom = values.getValue(AlbumPageOpt.ButtonBottom),
        shade = values.getValue(AlbumPageOpt.ButtonShade),
        outlineWidth = values.getValue(AlbumPageOpt.ButtonOutlineWidth),
        outline = values.getValue(AlbumPageOpt.ButtonOutline),
        darkAngle = values.getValue(AlbumPageOpt.ButtonDarkAngle),
        darkFalloff = values.getValue(AlbumPageOpt.ButtonDarkFalloff),
    )

/** true = the "Button style" setting is Liquid glass. */
internal fun isGlassButtons(values: Map<AlbumPageOpt, Float>): Boolean =
    values.getValue(AlbumPageOpt.ButtonStyle).roundToInt() == 1

/** true = dark glass with white text. "Auto" follows the app theme. */
@Composable
internal fun isDarkGlassTint(tintMode: Int): Boolean =
    when (tintMode) {
        1 -> false
        2 -> true
        else -> MaterialTheme.colorScheme.background.luminance() < 0.5f
    }

/**
 * The liquid glass of one bubble or button. It has its own settings (in the album page settings)
 * and does not follow Liquid glass v2. Blur needs Android 12, refraction and the full edge light
 * need Android 13.
 */
@Composable
internal fun Modifier.albumGlass(
    backdrop: Backdrop,
    spec: AlbumGlassSpec,
): Modifier {
    // A CornerBasedShape, so the lens and the edge light get the real corner radius.
    val shape = remember(spec.corner) { RoundedCornerShape(spec.corner.dp) }
    val dark = isDarkGlassTint(spec.tintMode)
    val tintColor = (if (dark) Color(0xFF1A1A1A) else Color(0xFFF7F7F7)).copy(alpha = spec.tint / 100f)
    // Read while drawing, so a theme or setting change always redraws the glass.
    val surface by rememberUpdatedState(tintColor)
    val highlight by rememberUpdatedState(remember(spec) { glassHighlight(spec) })

    return albumGlassOutline(spec).drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            val still = !PageMotion.moving // simpler glass while pages move
            if (still) vibrancy()
            blur(spec.blur.dp.toPx())
            if (still) lens(spec.refractHeight.dp.toPx(), spec.refractAmount.dp.toPx())
        },
        highlight = { highlight },
        shadow = { null },
        onDrawSurface = { drawRect(surface) },
    )
}

private fun glassHighlight(spec: AlbumGlassSpec): Highlight {
    val width = spec.edgeWidth
    val strength = spec.white / 100f
    val angle = spec.angle
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        // The library's own highlight. It counts its angle from the side, hence the extra 90.
        return Highlight(
            width = width.dp,
            blurRadius = 0.dp,
            alpha = strength,
            style = HighlightStyle.Default(angle = angle + 90f, falloff = 1f),
        )
    }
    val shade = spec.shade / 100f
    return Highlight(
        // Wide enough for the soft glow (8x the band) and the inner shade.
        width = maxOf(width * 8f, if (shade > 0f) 19f else 1f).dp,
        blurRadius = 0.dp,
        alpha = 1f,
        style =
            EdgeHighlightStyle(
                angle = angle,
                falloff = spec.falloff / 100f,
                heightDp = width,
                strength = strength,
                // The library can only draw a full ring. The bubble draws its own dark line.
                outlineWidthDp = 0f,
                outlineStrength = 0f,
                shade = shade,
                bottom = spec.bottom / 100f,
                upper = spec.top / 100f,
            ),
    )
}
