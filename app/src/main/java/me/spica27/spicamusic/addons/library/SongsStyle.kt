package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import kotlin.math.max
import kotlin.math.min

/**
 * The Songs view sliders, applied to the Songs list of the Music tab ([MusicSongRow]).
 * The original look is used whenever this is null.
 */
@Immutable
internal class SongsStyle(
    val albumSize: Dp,
    val corner: Dp,
    val outline: Dp,
    val outlineAlpha: Float,
    val padding: Dp,
    val titleSize: Float,
    val artistSize: Float,
    val textFromAlbum: Float,
    val textGap: Dp,
    /** Space between two songs, split on top and bottom of each row. */
    val spacing: Dp,
) {
    val verticalPadding: Dp get() = spacing / 2
    val albumGap: Dp get() = max(0f, textFromAlbum).dp
    private val textShift: Dp get() = min(0f, textFromAlbum).dp

    fun coverModifier(outlineColor: Color): Modifier {
        val shape = RoundedCornerShape(corner)
        return Modifier
            .size(albumSize)
            .clip(shape)
            .then(
                // 0.dp would still draw a hairline, so skip the border completely.
                if (outline > 0.dp) Modifier.border(outline, outlineColor.copy(alpha = outlineAlpha), shape) else Modifier,
            )
    }

    /** Padding can't be negative, so a negative value shifts the text with offset instead. */
    fun columnModifier(): Modifier = Modifier.offset(x = textShift)

    fun titleStyle(base: TextStyle): TextStyle = base.scaledTo(titleSize)

    fun artistStyle(base: TextStyle): TextStyle = base.scaledTo(artistSize)

    fun artistModifier(): Modifier {
        val gap = textGap
        return Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val g = gap.roundToPx()
            layout(placeable.width, (placeable.height + g).coerceAtLeast(0)) {
                placeable.placeRelative(0, g)
            }
        }
    }
}

/** Keeps the original line height ratio of the theme style, so the default size changes nothing. */
private fun TextStyle.scaledTo(sizeSp: Float): TextStyle =
    if (fontSize.isSpecified && lineHeight.isSpecified && fontSize.value > 0f) {
        copy(fontSize = sizeSp.sp, lineHeight = (lineHeight.value * sizeSp / fontSize.value).sp)
    } else {
        copy(fontSize = sizeSp.sp)
    }

@Composable
internal fun SongsGap(width: Dp) {
    Spacer(Modifier.width(width))
}

/** null = keep the original Songs row (Main screen UI is off or still loading). */
@Composable
internal fun rememberSongsStyle(): SongsStyle? {
    val active = rememberMainScreenUiActive() == true
    val v = rememberSongsValues()
    return remember(active, v) {
        if (!active) {
            null
        } else {
            SongsStyle(
                albumSize = v.getValue(SongsOpt.AlbumSize).dp,
                corner = v.getValue(SongsOpt.Corner).dp,
                outline = v.getValue(SongsOpt.Outline).dp,
                outlineAlpha = v.getValue(SongsOpt.OutlineAlpha) / 100f,
                padding = v.getValue(SongsOpt.Padding).dp,
                titleSize = v.getValue(SongsOpt.TitleSize),
                artistSize = v.getValue(SongsOpt.ArtistSize),
                textFromAlbum = v.getValue(SongsOpt.TextFromAlbum),
                textGap = v.getValue(SongsOpt.TextGap).dp,
                spacing = v.getValue(SongsOpt.Spacing).dp,
            )
        }
    }
}
