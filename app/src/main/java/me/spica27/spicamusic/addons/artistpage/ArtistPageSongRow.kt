package me.spica27.spicamusic.addons.artistpage

import me.spica27.spicamusic.addons.library.rememberSongEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.albumpage.AlbumPageOneLineText
import me.spica27.spicamusic.addons.albumpage.albumFeatureArtists
import me.spica27.spicamusic.addons.albumpage.topDividerModifier
import me.spica27.spicamusic.addons.fonts.textColor
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.library.SongsCover
import me.spica27.spicamusic.addons.library.SongsDuration
import me.spica27.spicamusic.addons.library.SongsGap
import me.spica27.spicamusic.addons.library.SongsMoreButton
import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.widget.combinedClickHighlight

/**
 * A song of the artist page, in the Songs view style. The text is as on the album page: the title
 * and only the featured artists. [listening] adds a second line under it.
 */
@Composable
internal fun ArtistPageSongRow(
    song: Song,
    artistName: String,
    listening: String?,
    isPlaying: Boolean,
    style: SongsStyle,
    isFirst: Boolean,
    isLast: Boolean,
    outerDividers: Boolean,
    textBelow: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val highlight by animateColorAsState(
        targetValue = if (isPlaying) colors.primaryContainer.copy(alpha = 0.35f) else colors.primaryContainer.copy(alpha = 0f),
        label = "artistPageSongHighlight",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isPlaying) colors.primary else colors.onSurface,
        label = "artistPageSongTitle",
    )
    val featured = remember(song.artist, artistName) { albumFeatureArtists(song.artist, artistName) }
    val edge = rememberSongEdge(song)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind { if (edge == null) drawRect(highlight) else edge.fill(this, highlight) }
                // As on the album page: the line above the first song and under the last one is optional.
                .then(if (edge != null || (isLast && (!outerDividers || textBelow))) Modifier else style.dividerModifier())
                .then(if (edge == null && isFirst && outerDividers) style.topDividerModifier() else Modifier)
                .then(edge?.modifier ?: Modifier)
                .combinedClickHighlight(onClick = onClick, onLongClick = onMore)
                .padding(
                    start = edge?.contentPadding(0.dp) ?: 0.dp,
                    end = edge?.contentPadding(style.padding) ?: style.padding,
                    top = style.verticalPadding,
                    bottom = style.verticalPadding,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongsDuration(style = style, song = song, font = style.durationFont, titleColor = titleColor)
        SongsCover(style = style, song = song, isPlaying = isPlaying, highlight = edge?.cover ?: Modifier)
        SongsGap(style.albumGap)
        Column(modifier = Modifier.weight(1f).then(style.columnModifier())) {
            val extras = rememberFeaturedLook(ARTIST_ROWS)
            val look =
                AudioLineLook(
                    iconSize = rememberAudioIconSize(),
                    dolbyWeight = rememberDolbyWeight(),
                    logoOffset = rememberLogoOffset(),
                    logoLeft = rememberLogoLeft(),
                    logoOnly = rememberLogoOnly(),
                    logoBeforeTitle = rememberLogoPosition() == ROW_LOGO_BEFORE_TITLE,
                    timeShift = extras.timeShift,
                    tagShift = extras.tagShift,
                )
            TitleWithLogo(
                song = song,
                style = style,
                titleColor = titleColor,
                spaces = extras.spaces,
                look = look.takeIf { it.logoBeforeTitle },
            ) {
                AlbumPageOneLineText(style = style, title = song.displayName, featured = featured, titleColor = titleColor, extras = extras)
            }
            if (listening != null) {
                SongListeningLine(
                    song = song,
                    listening = listening,
                    style = style,
                    titleColor = titleColor,
                    look = look,
                )
            }
        }
        SongsMoreButton(style = style, onClick = onMore)
    }
}

/** "Not played yet", "<1 min listened", "15 min listened" or "2 hr 15 min listened". */
@Composable
internal fun listeningText(millis: Long?): String {
    if (millis == null) return stringResource(R.string.artist_page_not_played)
    val minutes = (millis / 60_000L).toInt()
    return when {
        minutes < 1 -> stringResource(R.string.artist_page_listened_under_minute)
        minutes < 60 -> stringResource(R.string.artist_page_listened_minutes, minutes)
        minutes % 60 == 0 -> stringResource(R.string.artist_page_listened_hours, minutes / 60)
        else -> stringResource(R.string.artist_page_listened_hours_minutes, minutes / 60, minutes % 60)
    }
}

/** The space the Show all item takes under its line. */
internal val SHOW_ALL_UNDER_LINE = 12.dp

/**
 * "Show all 35 songs" set into the divider under the last song, in the song artist's font. Its
 * middle is exactly where that divider would be, whatever the song spacing is. The side lines
 * follow the Songs view divider settings.
 */
@Composable
internal fun ArtistShowAllDivider(
    text: String,
    style: SongsStyle,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    // Only the half under the line takes space; the tap area reaches into both sides.
                    layout(placeable.width, SHOW_ALL_UNDER_LINE.roundToPx()) {
                        val halfLine = style.lineThickness.roundToPx() / 2
                        placeable.place(0, -placeable.height / 2 - halfLine)
                    }
                }.height(40.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = style.lineInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val line =
            if (style.showDividers) {
                Modifier.height(style.lineThickness).background(style.lineColor.copy(alpha = style.lineAlpha))
            } else {
                Modifier
            }
        Box(Modifier.weight(1f).then(line))
        Text(
            text = text,
            style = style.artistStyle(MaterialTheme.typography.bodySmall).copy(shadow = style.artistFont.textShadow()),
            color = style.artistFont.textColor(style.titleFont, colors.onSurfaceVariant, colors.onSurface, colors.primary),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        Box(Modifier.weight(1f).then(line))
    }
}
