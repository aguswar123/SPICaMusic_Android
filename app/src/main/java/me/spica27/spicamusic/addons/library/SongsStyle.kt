package me.spica27.spicamusic.addons.library

import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.wrapContentWidth
import me.spica27.spicamusic.addons.colorfulx.LocalHomeAccent
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.fonts.textColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.addons.fonts.RoleStyle
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.ui.widget.AudioCover
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
    /** The room at the row's right end. */
    val padding: Dp,
    /** Where the cover starts and where the time starts, both from the row's left edge. */
    val albumLeft: Dp = 68.dp,
    val durationLeft: Dp = 12.dp,
    val titleSize: Float,
    val artistSize: Float,
    val textFromAlbum: Float,
    val textGap: Dp,
    /** Space between two songs, split on top and bottom of each row. */
    val spacing: Dp,
    // Layout switches
    val oneRow: Boolean = false,
    val showDuration: Boolean = false,
    val showDividers: Boolean = false,
    val dotsHorizontal: Boolean = false,
    // Duration column
    val durationSize: Float = 12f,
    val durationAlpha: Float = 0.6f,
    // One row mode
    val rowGap: Dp = 8.dp,
    val artistAlpha: Float = 0.7f,
    // Three dots
    val dotSize: Dp = 4.dp,
    val dotSpace: Dp = 2.dp,
    /** Moves the dots left, away from the right edge (and the divider end). */
    val dotShift: Dp = 6.dp,
    /** Moves title and artist up (negative) or down (positive). */
    val textShiftY: Dp = 0.dp,
    // Dividers
    val lineThickness: Dp = 0.5.dp,
    val lineAlpha: Float = 0.16f,
    val lineInset: Dp = 16.dp,
    val lineColor: Color = Color.White,
    // Fonts add-on: font, weight and size of the song title and the artist (null = original)
    val titleFont: RoleStyle? = null,
    val artistFont: RoleStyle? = null,
    val durationFont: RoleStyle? = null,
    // Up/down of the title and the artist alone
    val titleShiftY: Dp = 0.dp,
    val artistShiftY: Dp = 0.dp,
) {
    val verticalPadding: Dp get() = spacing / 2
    val albumGap: Dp get() = max(0f, textFromAlbum).dp
    private val textShift: Dp get() = min(0f, textFromAlbum).dp

    /** Continuous corners, and the outline is always white (dark and light mode). */
    fun coverModifier(): Modifier {
        val shape = listCornerShape(corner)
        return Modifier
            .size(albumSize)
            .clip(shape)
            .then(
                // 0.dp would still draw a hairline, so skip the border completely.
                if (outline > 0.dp) Modifier.border(outline, Color.White.copy(alpha = outlineAlpha), shape) else Modifier,
            )
    }

    /** Padding can't be negative, so a negative value shifts the text with offset instead. */
    fun columnModifier(): Modifier = Modifier.offset(x = textShift, y = textShiftY)

    /** Hairline at the bottom of the row (between two songs), drawn with the row. */
    fun dividerModifier(): Modifier =
        if (!showDividers) {
            Modifier
        } else {
            Modifier.drawBehind {
                val inset = lineInset.toPx()
                val thickness = lineThickness.toPx()
                val y = size.height - thickness / 2f
                drawLine(
                    color = lineColor.copy(alpha = lineAlpha),
                    start = Offset(inset, y),
                    end = Offset(size.width - inset, y),
                    strokeWidth = thickness,
                )
            }
        }

    // The title is normal weight in this row (the original row sets it itself); the Fonts add-on can change it.
    fun titleStyle(base: TextStyle): TextStyle =
        base.scaledTo(titleSize * (titleFont?.scale ?: 1f)).withSongFont(titleFont, FontWeight.Normal)

    fun artistStyle(base: TextStyle): TextStyle =
        base.scaledTo(artistSize * (artistFont?.scale ?: 1f)).withSongFont(artistFont, null)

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

/** Applies the Fonts add-on font of this row (family, weight, no fake bold on top of a real weight). */
internal fun TextStyle.withSongFont(
    font: RoleStyle?,
    defaultWeight: FontWeight?,
): TextStyle =
    if (font == null) {
        if (defaultWeight != null) copy(fontWeight = defaultWeight) else this
    } else {
        copy(
            fontFamily = font.family,
            fontWeight = font.weight,
            fontSynthesis = font.synthesis,
            letterSpacing = if (font.script) 0.sp else letterSpacing,
        )
    }

/**
 * Keeps the original line height ratio of the theme style, so the default size changes nothing.
 * The line is centered and the empty space above/below the text is trimmed, so title and artist
 * sit in the middle of the row even with fonts that have uneven top/bottom space.
 */
internal fun TextStyle.scaledTo(sizeSp: Float): TextStyle {
    val centered = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
    return if (fontSize.isSpecified && lineHeight.isSpecified && fontSize.value > 0f) {
        copy(fontSize = sizeSp.sp, lineHeight = (lineHeight.value * sizeSp / fontSize.value).sp, lineHeightStyle = centered)
    } else {
        copy(fontSize = sizeSp.sp, lineHeightStyle = centered)
    }
}

@Composable
internal fun SongsGap(width: Dp) {
    Spacer(Modifier.width(width))
}

/** Album cover of the styled row. The playing song gets a play icon inside the cover. */
@Composable
internal fun SongsCover(
    style: SongsStyle,
    song: Song,
    isPlaying: Boolean,
    highlight: Modifier = Modifier,
) {
    Box(style.coverModifier()) {
        AudioCover(artwork = song.artwork(), modifier = Modifier.fillMaxSize().then(highlight), thumb = ThumbGroup.Song)
        if (isPlaying) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size((style.albumSize / 2).coerceAtMost(28.dp)),
                )
            }
        }
    }
}

private val EndPadding = 12.dp

/**
 * The room left of the cover, with the time in it. The two are placed on their own, so they may
 * overlap; the time is drawn on top.
 */
@Composable
internal fun SongsDuration(
    style: SongsStyle,
    song: Song,
    // Only the Songs list passes its font; other lists keep the Details font.
    font: RoleStyle? = null,
    titleColor: Color = Color.Unspecified,
) {
    if (!style.showDuration) {
        Spacer(Modifier.width(style.albumLeft))
        return
    }
    val colors = MaterialTheme.colorScheme
    // ColorfulX pages: the duration takes the First color.
    val pageFirst = LocalPageTextPalette.current?.first?.copy(alpha = style.durationAlpha)
    val color =
        pageFirst ?: font.textColor(
            title = style.titleFont,
            current = colors.onSurfaceVariant.copy(alpha = style.durationAlpha),
            base = if (titleColor == Color.Unspecified) colors.onSurface else titleColor,
            accent = colors.primary,
        )
    val shadow = font.textShadow()
    Box(
        modifier = Modifier.width(style.albumLeft).zIndex(1f),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = song.getFormattedDuration(),
            style =
                MaterialTheme.typography.bodySmall
                    .scaledTo(style.durationSize * (font?.scale ?: 1f))
                    .withSongFont(font, null)
                    .copy(shadow = shadow),
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true).offset(x = style.durationLeft),
        )
    }
}

/** One row mode: "Title   Artist" on one line. The artist is cut first, never the title. */
@Composable
internal fun SongsOneLineText(
    style: SongsStyle,
    song: Song,
    titleColor: Color,
    // This many spaces (of the artist's font) instead of the row gap; 0 keeps the row gap.
    spaces: Int = 0,
    // A "·" with that many spaces on each side.
    dot: Boolean = false,
) {
    val gap = if (spaces > 0) 0.dp else style.rowGap
    val name = song.artist.ifBlank { stringResource(R.string.unknown_artist) }
    val space = " ".repeat(spaces)
    val artistName = if (dot && spaces > 0) "$space·$space$name" else space + name
    // The artist is written exactly like the title, as "featuring ..." inside a title is.
    val titleStyle = style.titleStyle(MaterialTheme.typography.bodyLarge)
    val colors = MaterialTheme.colorScheme
    val titleShadow = style.titleFont.textShadow()
    val titleTextColor = style.titleFont.textColor(null, titleColor, titleColor, colors.primary)
    Layout(
        content = {
            Text(
                text = song.displayName,
                style = titleStyle.copy(shadow = titleShadow),
                color = titleTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artistName,
                style = titleStyle.copy(shadow = titleShadow),
                color = titleTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) { measurables, c ->
        val gapPx = gap.roundToPx()
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val title = measurables[0].measure(loose)
        val room = if (c.hasBoundedWidth) (c.maxWidth - title.width - gapPx).coerceAtLeast(0) else Constraints.Infinity
        val artist = measurables[1].measure(loose.copy(maxWidth = room))
        val width = (if (c.hasBoundedWidth) c.maxWidth else title.width + gapPx + artist.width).coerceIn(c.minWidth, c.maxWidth)
        val height = max(title.height, artist.height)
        layout(width, height) {
            title.placeRelative(0, (height - title.height) / 2 + style.titleShiftY.roundToPx())
            artist.placeRelative(title.width + gapPx, (height - artist.height) / 2 + style.titleShiftY.roundToPx())
        }
    }
}

/**
 * The three dots on the right of the styled row. Opens the same window as holding the song.
 * Drawn as dots, so weight, spacing and direction can change.
 */
@Composable
internal fun SongsMoreButton(
    style: SongsStyle,
    onClick: () -> Unit,
) {
    val description = stringResource(R.string.songs_more_cd)
    // Home look: the dots take the First color too.
    val color =
        LocalPageTextPalette.current?.first ?: LocalHomeAccent.current ?: MaterialTheme.colorScheme.onSurfaceVariant
    // The dots sit in the middle of the 48dp round button. Shift it right so the dots line up
    // with the right padding, like the cover on the left (never past the screen edge).
    val dotsWidth = if (style.dotsHorizontal) style.dotSize * 3 + style.dotSpace * 2 else style.dotSize
    val shift = maxOf(0.dp, (48.dp - dotsWidth) / 2)
    IconButton(
        onClick = onClick,
        modifier = Modifier.offset(x = minOf(shift, style.padding) - style.dotShift).semantics { contentDescription = description },
    ) {
        if (style.dotsHorizontal) {
            Row(horizontalArrangement = Arrangement.spacedBy(style.dotSpace)) {
                repeat(3) { Box(Modifier.size(style.dotSize).background(color, CircleShape)) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(style.dotSpace)) {
                repeat(3) { Box(Modifier.size(style.dotSize).background(color, CircleShape)) }
            }
        }
    }
}

/** null = keep the original Songs row (Main screen UI is off or still loading). */
@Composable
internal fun rememberSongsStyle(): SongsStyle? {
    val active = rememberMainScreenUiActive() == true
    val v = rememberSongsValues()
    val lineColor = MaterialTheme.colorScheme.onSurface
    val fontRoles = LocalFontRoles.current
    val titleShift = rememberSongsTitleShift()
    val artistShift = rememberSongsArtistShift()
    return remember(active, v, lineColor, fontRoles, titleShift, artistShift) {
        if (!active) {
            null
        } else {
            SongsStyle(
                albumSize = v.getValue(SongsOpt.AlbumSize).dp,
                corner = v.getValue(SongsOpt.Corner).dp,
                outline = v.getValue(SongsOpt.Outline).dp,
                outlineAlpha = v.getValue(SongsOpt.OutlineAlpha) / 100f,
                albumLeft = v.getValue(SongsOpt.AlbumPad).dp,
                durationLeft = v.getValue(SongsOpt.DurationPad).dp,
                padding = EndPadding,
                titleSize = v.getValue(SongsOpt.TitleSize),
                artistSize = v.getValue(SongsOpt.ArtistSize),
                textFromAlbum = v.getValue(SongsOpt.TextFromAlbum),
                textGap = v.getValue(SongsOpt.TextGap).dp,
                spacing = v.getValue(SongsOpt.Spacing).dp,
                oneRow = v.getValue(SongsOpt.RowLayout) >= 0.5f,
                showDuration = v.getValue(SongsOpt.ShowDuration) >= 0.5f,
                showDividers = v.getValue(SongsOpt.ShowDividers) >= 0.5f,
                dotsHorizontal = v.getValue(SongsOpt.DotsDirection) >= 0.5f,
                durationSize = v.getValue(SongsOpt.DurationSize),
                durationAlpha = v.getValue(SongsOpt.DurationAlpha) / 100f,
                rowGap = v.getValue(SongsOpt.RowGap).dp,
                artistAlpha = v.getValue(SongsOpt.ArtistAlpha) / 100f,
                dotSize = v.getValue(SongsOpt.DotSize).dp,
                dotSpace = v.getValue(SongsOpt.DotSpace).dp,
                dotShift = v.getValue(SongsOpt.DotShift).dp,
                textShiftY = v.getValue(SongsOpt.TextShiftY).dp,
                lineThickness = v.getValue(SongsOpt.LineThickness).dp,
                lineAlpha = v.getValue(SongsOpt.LineAlpha) / 100f,
                lineInset = v.getValue(SongsOpt.LineInset).dp,
                lineColor = lineColor,
                titleFont = fontRoles?.get(FontRole.SongTitle),
                artistFont = fontRoles?.get(FontRole.SongArtist),
                durationFont = fontRoles?.get(FontRole.SongDuration),
                titleShiftY = titleShift.dp,
                artistShiftY = artistShift.dp,
            )
        }
    }
}
