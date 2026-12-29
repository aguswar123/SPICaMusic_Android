package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.library.rememberSongEdge
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.artistpage.listeningText
import me.spica27.spicamusic.addons.artistpage.SongListeningLine
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import me.spica27.spicamusic.addons.library.withSongFont
import me.spica27.spicamusic.addons.library.scaledTo
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.fonts.textColor
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.library.SongsDuration
import me.spica27.spicamusic.addons.library.SongsMoreButton
import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.addons.library.rememberSongsStyle
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.widget.combinedClickHighlight
import kotlin.math.max
import me.spica27.spicamusic.addons.artistpage.ALBUM_ROWS
import me.spica27.spicamusic.addons.artistpage.FeaturedLook
import me.spica27.spicamusic.addons.artistpage.TitleWithLogo
import me.spica27.spicamusic.addons.artistpage.rememberFeaturedLook

/**
 * The song rows of the new album page. The listening time can add a second row. They use your Songs view settings ([SongsStyle]) directly,
 * with three differences: no album cover, its own second row, and no divider under the last song
 * (the first song has no divider above it either, because dividers are drawn under a row).
 * The artist is only written for a duet or a feature, see [albumFeatureArtists].
 *
 * [spacingAdjust] is added to the Songs view spacing for this page only; it may make a row smaller
 * than its content. [outerDividers] adds the line above the first song and under the last one.
 */
@Composable
internal fun AlbumPageSongRow(
    song: Song,
    albumArtist: String,
    isPlaying: Boolean,
    isLast: Boolean,
    style: SongsStyle,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    isFirst: Boolean = false,
    spacingAdjust: Dp = 0.dp,
    outerDividers: Boolean = false,
    showTrack: Boolean = false,
    trackGap: Dp = 0.dp,
    // The second row (listening time and tag), or null for one-line rows.
    listening: AlbumListening? = null,
) {
    val spacing = (style.spacing + spacingAdjust).coerceAtLeast(MIN_SPACING)
    val colors = MaterialTheme.colorScheme
    val highlight by animateColorAsState(
        targetValue = if (isPlaying) colors.primaryContainer.copy(alpha = 0.35f) else colors.primaryContainer.copy(alpha = 0f),
        label = "albumPageSongHighlight",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isPlaying) colors.primary else colors.onSurface,
        label = "albumPageSongTitle",
    )
    val featured = remember(song.artist, albumArtist) { albumFeatureArtists(song.artist, albumArtist) }
    val edge = rememberSongEdge(song)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind { if (edge == null) drawRect(highlight) else edge.fill(this, highlight) }
                .then(if (edge != null || (isLast && !outerDividers)) Modifier else style.dividerModifier())
                .then(if (edge == null && isFirst && outerDividers) style.topDividerModifier() else Modifier)
                .then(edge?.modifier ?: Modifier)
                .combinedClickHighlight(onClick = onClick, onLongClick = onMore)
                // Like a vertical padding of half the spacing, but it may also be negative.
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val extra = spacing.roundToPx()
                    val height = (placeable.height + extra).coerceAtLeast(0)
                    layout(placeable.width, height) { placeable.placeRelative(0, (height - placeable.height) / 2) }
                }.padding(horizontal = edge?.contentPadding(style.padding) ?: style.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (style.showDuration) SongsDuration(style = style, song = song, font = style.durationFont, titleColor = titleColor, atStart = edge != null)
        if (showTrack) AlbumPageTrackNumber(style = style, number = song.trackNumber, titleColor = titleColor)
        // With a track number, its own slider is the space to the title.
        val textModifier =
            if (showTrack) Modifier.padding(start = trackGap).offset(y = style.textShiftY) else style.columnModifier()
        Column(modifier = Modifier.weight(1f).then(textModifier)) {
            val extras = rememberFeaturedLook(ALBUM_ROWS)
            TitleWithLogo(
                song = song,
                style = style,
                titleColor = titleColor,
                spaces = extras.spaces,
                // Its own read: [listening] is null while the listening time is off.
                look = rememberAlbumAudioLook().copy(tagShift = extras.tagShift).takeIf { it.logoBeforeTitle },
            ) {
                AlbumPageOneLineText(style = style, title = song.displayName, featured = featured, titleColor = titleColor, extras = extras)
            }
            if (listening != null) {
                SongListeningLine(
                    song = song,
                    listening = listeningText(listening.times[song.mediaStoreId]),
                    style = style,
                    titleColor = titleColor,
                    look = listening.look.copy(timeShift = extras.timeShift, tagShift = extras.tagShift),
                )
            }
        }
        SongsMoreButton(style = style, onClick = onMore)
    }
}

// Keeps the title readable: the row's content is 48dp high.
private val MIN_SPACING = (-28).dp

internal fun SongsStyle.topDividerModifier(): Modifier =
    if (!showDividers) {
        Modifier
    } else {
        Modifier.drawBehind {
            val inset = lineInset.toPx()
            val thickness = lineThickness.toPx()
            drawLine(
                color = lineColor.copy(alpha = lineAlpha),
                start = Offset(inset, thickness / 2f),
                end = Offset(size.width - inset, thickness / 2f),
                strokeWidth = thickness,
            )
        }
    }

/** The track number from the tags, in the same font, size and colour as the duration. */
@Composable
private fun AlbumPageTrackNumber(
    style: SongsStyle,
    number: Int,
    titleColor: Color,
) {
    val colors = MaterialTheme.colorScheme
    val font = style.durationFont
    val size = style.durationSize * (font?.scale ?: 1f)
    // Wide enough for two digits, so the titles line up. A song without a number stays blank.
    Box(Modifier.widthIn(min = (size * 1.6f).dp), contentAlignment = Alignment.Center) {
        Text(
            text = if (number > 0) number.toString() else "",
            style =
                MaterialTheme.typography.bodySmall
                    .scaledTo(size)
                    .withSongFont(font, null)
                    .copy(shadow = font.textShadow()),
            color =
                // Same as the duration on ColorfulX pages.
                LocalPageTextPalette.current?.first?.copy(alpha = style.durationAlpha) ?: font.textColor(
                    title = style.titleFont,
                    current = colors.onSurfaceVariant.copy(alpha = style.durationAlpha),
                    base = titleColor,
                    accent = colors.primary,
                ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** "Title   Feature" on one line. The feature is cut first, never the title. */
@Composable
internal fun AlbumPageOneLineText(
    style: SongsStyle,
    title: String,
    featured: String,
    titleColor: Color,
    // The spaces and the optional "·" between the title and the featured artists.
    extras: FeaturedLook,
) {
    val titleStyle = style.titleStyle(MaterialTheme.typography.bodyLarge)
    // Featured artists copy the title, or use the second text's font settings.
    val colors = MaterialTheme.colorScheme
    val titleTextColor = style.titleFont.textColor(null, titleColor, titleColor, colors.primary)
    val titleShadow = style.titleFont.textShadow()
    val artistStyle = style.artistStyle(MaterialTheme.typography.bodySmall).copy(shadow = style.artistFont.textShadow())
    val featuredColor =
        LocalPageTextPalette.current?.featured
            ?: style.artistFont.textColor(
                title = style.titleFont,
                current = colors.onSurfaceVariant.copy(alpha = style.artistAlpha),
                base = titleColor,
                accent = colors.primary,
            )
    val space = " ".repeat(extras.spaces)
    val featuredText = if (extras.dot) "$space·$space$featured" else space + featured
    Layout(
        content = {
            Text(
                text = title,
                style = titleStyle.copy(shadow = titleShadow),
                color = titleTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (featured.isNotEmpty()) {
                Text(
                    text = featuredText,
                    style = if (extras.matchTitle) titleStyle.copy(shadow = titleShadow) else artistStyle,
                    color = if (extras.matchTitle) titleTextColor else featuredColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { measurables, c ->
        // The spaces are part of the second text.
        val gapPx = 0
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val titlePlaceable = measurables[0].measure(loose)
        val artistPlaceable =
            measurables.getOrNull(1)?.let {
                val room = if (c.hasBoundedWidth) (c.maxWidth - titlePlaceable.width - gapPx).coerceAtLeast(0) else Constraints.Infinity
                it.measure(loose.copy(maxWidth = room))
            }
        val width =
            (
                if (c.hasBoundedWidth) {
                    c.maxWidth
                } else {
                    titlePlaceable.width + (artistPlaceable?.let { gapPx + it.width } ?: 0)
                }
            ).coerceIn(c.minWidth, c.maxWidth)
        val height = max(titlePlaceable.height, artistPlaceable?.height ?: 0)
        layout(width, height) {
            titlePlaceable.placeRelative(0, (height - titlePlaceable.height) / 2 + extras.titleShift.dp.roundToPx())
            artistPlaceable?.placeRelative(
                titlePlaceable.width + gapPx,
                // Same shift as the title when matching, so both stay on one line.
                (height - artistPlaceable.height) / 2 +
                    (if (extras.matchTitle) extras.titleShift else extras.featuredShift).dp.roundToPx(),
            )
        }
    }
}

/** The Songs view style, or the default look if it is not ready yet (the page only shows with Main screen UI on). */
@Composable
internal fun rememberAlbumSongsStyle(): SongsStyle {
    val style = rememberSongsStyle()
    return style ?: remember {
        SongsStyle(
            albumSize = 0.dp,
            corner = 0.dp,
            outline = 0.dp,
            outlineAlpha = 0f,
            padding = 16.dp,
            titleSize = 16f,
            artistSize = 12f,
            textFromAlbum = 0f,
            textGap = 0.dp,
            spacing = 16.dp,
        )
    }
}

private val ArtistSplit = Regex("""\s*(?:,|&|;|/|\+|\bfeaturing\b|\bfeat(?:\.|\b)|\bft(?:\.|\b))\s*""", RegexOption.IGNORE_CASE)

private fun splitNames(raw: String): List<String> =
    raw
        .replace("(", ",")
        .replace(")", ",")
        .replace("[", ",")
        .replace("]", ",")
        .split(ArtistSplit)
        .map { it.trim() }
        .filter { it.isNotEmpty() }

/**
 * The artists of a song that are not the album artist. Empty when the song is only by the album
 * artist, so only duets and features show a name: "Ariana Grande, Kehlani" on an Ariana Grande
 * album gives "Kehlani". On a Various Artists album every song keeps its own artists.
 */
internal fun albumFeatureArtists(
    songArtist: String,
    albumArtist: String,
): String {
    val song = songArtist.trim()
    if (song.isEmpty() || song.equals(albumArtist.trim(), ignoreCase = true)) return ""
    val own = buildSet {
        add(albumArtist.trim().lowercase())
        splitNames(albumArtist).forEach { add(it.lowercase()) }
    }
    return splitNames(song).filter { it.lowercase() !in own }.distinctBy { it.lowercase() }.joinToString(", ")
}
