package me.spica27.spicamusic.addons.albumpage

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/**
 * The liquid glass of one info bubble. It has its own settings (in the album page's Bubbles group)
 * and does not follow Liquid glass v2. Blur needs Android 12, refraction and the full edge light
 * need Android 13.
 */
@Composable
internal fun Modifier.albumBubbleGlass(
    backdrop: Backdrop,
    values: Map<AlbumPageOpt, Float>,
): Modifier {
    fun v(opt: AlbumPageOpt) = values.getValue(opt)

    val corner = v(AlbumPageOpt.BubbleCorner)
    // A CornerBasedShape, so the lens and the edge light get the real corner radius.
    val shape = remember(corner) { RoundedCornerShape(corner.dp) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surface = (if (dark) Color(0xFF1A1A1A) else Color(0xFFF7F7F7)).copy(alpha = v(AlbumPageOpt.BubbleTint) / 100f)
    val blurRadius = v(AlbumPageOpt.BubbleBlur)
    val refractHeight = v(AlbumPageOpt.BubbleRefractHeight)
    val refractAmount = v(AlbumPageOpt.BubbleRefractAmount)
    val highlight = remember(values) { bubbleHighlight(values) }

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.dp.toPx())
            lens(refractHeight.dp.toPx(), refractAmount.dp.toPx())
        },
        highlight = { highlight },
        shadow = { null },
        onDrawSurface = { drawRect(surface) },
    )
}

private fun bubbleHighlight(values: Map<AlbumPageOpt, Float>): Highlight {
    fun v(opt: AlbumPageOpt) = values.getValue(opt)

    val width = v(AlbumPageOpt.BubbleEdgeWidth)
    val strength = v(AlbumPageOpt.BubbleWhite) / 100f
    val angle = v(AlbumPageOpt.BubbleAngle)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        // The library's own highlight. It counts its angle from the side, hence the extra 90.
        return Highlight(
            width = width.dp,
            blurRadius = 0.dp,
            alpha = strength,
            style = HighlightStyle.Default(angle = angle + 90f, falloff = 1f),
        )
    }
    val shade = v(AlbumPageOpt.BubbleShade) / 100f
    val outlineWidth = v(AlbumPageOpt.BubbleOutlineWidth)
    return Highlight(
        // Wide enough for the soft glow (8x the band) and the inner shade.
        width = maxOf(width * 8f, if (shade > 0f) 19f else 1f).dp,
        blurRadius = 0.dp,
        alpha = 1f,
        style =
            EdgeHighlightStyle(
                angle = angle,
                falloff = v(AlbumPageOpt.BubbleFalloff) / 100f,
                heightDp = width,
                strength = strength,
                outlineWidthDp = outlineWidth,
                outlineStrength = if (outlineWidth > 0f) v(AlbumPageOpt.BubbleOutline) / 100f else 0f,
                shade = shade,
                bottom = v(AlbumPageOpt.BubbleBottom) / 100f,
            ),
    )
}
