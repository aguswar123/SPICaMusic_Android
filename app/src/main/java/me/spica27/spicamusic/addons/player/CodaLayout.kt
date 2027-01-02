// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Where things stand on the player page, from its top (under the grabber). Title, progress bar and
 * volume bar can be moved; whatever lies between two of them centres itself in that space, judged
 * by what is seen rather than by touch boxes.
 */
internal class CodaLayout(
    width: Dp,
    height: Dp,
    titleMove: Dp,
    progressMove: Dp,
    volumeMove: Dp,
    /** Half of what is seen of the title and artist, and the height of their touch row. */
    private val titleHalf: Dp,
    rowHeight: Dp,
    lyricsMove: Dp,
    playFromTag: Boolean,
    /** Room for a second row of pills above the progress bar. */
    titleLift: Dp = 0.dp,
) {
    // Seen heights, halved where a row is placed by its centre.
    private val barsHeight = 39.dp
    private val playHeight = 37.dp
    private val volumeHalf = 8.dp
    private val iconsHalf = 10.dp

    /** The top of the navigation bar: the page ends 8 above it. */
    private val floor = height + 8.dp

    // The highest the title goes, which leaves room for a tall cover.
    private val titleHome = within(width + 55.dp, 120.dp, height - 274.dp)
    private val gap = ((floor - titleHome - titleHalf - barsHeight - playHeight - 36.dp) / 5).coerceAtLeast(8.dp)
    private val progressHome = titleHome + titleHalf + gap
    private val volumeHome = progressHome + barsHeight + gap + playHeight + gap + volumeHalf
    private val lowestVolume = floor - iconsHalf * 2 - volumeHalf - 16.dp

    /** The seen top of the progress bar. */
    private val progress =
        within(progressHome + progressMove, titleHome + titleHalf + 8.dp, lowestVolume - volumeHalf - playHeight - 16.dp - barsHeight)
    private val volume =
        within(volumeHome + volumeMove, progress + barsHeight + playHeight + 16.dp + volumeHalf, lowestVolume)

    val titleCenter = minOf(within(titleHome + titleMove, titleHome, progress - titleHalf - 8.dp), progress - titleHalf - 8.dp - titleLift)

    val coverSize = minOf(width - 48.dp, titleCenter - titleHalf - 32.dp).coerceAtLeast(0.dp)
    val coverTop = (titleCenter - titleHalf - coverSize) / 2

    /** Tops of the rows' touch boxes: title 60, progress 50, play 76, volume 32, icons 50. */
    val titleTop = titleCenter - rowHeight / 2
    val progressTop = progress - 10.5.dp
    // Halfway between the two bars' lines; the time and quality under the first do not count.
    val playTop = (progress + 3.5.dp + volume) / 2 - 38.dp
    val volumeTop = volume - 16.dp
    val iconsTop = (volume + volumeHalf + floor) / 2 - 25.dp

    // In lyrics there is no volume bar and no icons: the progress bar comes down, keeping the
    // same span above the navigation bar that it has above the volume bar on the player page.
    private val lyricsProgress =
        within(floor - (volumeHome - progressHome) + lyricsMove, titleHome, floor - 120.dp)

    // The upper edge of play/pause's room: the bar's line, or the bottom of the quality tag.
    private val lyricsPlayFrom = lyricsProgress + if (playFromTag) barsHeight else 3.5.dp
    val lyricsProgressTop = lyricsProgress - 10.5.dp
    val lyricsPlayTop = (lyricsPlayFrom + floor) / 2 - 38.dp
    val lyricsBelow = (height - lyricsProgressTop + 8.dp).coerceAtLeast(0.dp)

    /** From the controls' top to the page's end, for the lyrics and the queue. */
    val below = (height - progressTop + 8.dp).coerceAtLeast(0.dp)

    private fun within(
        value: Dp,
        low: Dp,
        high: Dp,
    ): Dp = maxOf(low, minOf(value, high))
}
