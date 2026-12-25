package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Song
import kotlin.math.roundToInt

private val GenreSeparators = Regex("[;/|]")

/** The album's genres, the ones on the most songs first. */
internal fun albumGenres(
    songs: List<Song>,
    max: Int,
): List<String> =
    songs
        .flatMap { song ->
            song.genre
                .split(GenreSeparators)
                .map(String::trim)
                .filter(String::isNotEmpty)
                .distinctBy(String::lowercase)
        }.groupBy(String::lowercase)
        .values
        .sortedByDescending { it.size }
        .take(max)
        .map { it.first() }

/** "Artist · Songs · Minutes · Year", centered. A long line wraps. */
@Composable
internal fun AlbumPageInfoLine(
    album: Album,
    artist: String,
    songs: List<Song>,
    values: Map<AlbumPageOpt, Float>,
) {
    fun v(opt: AlbumPageOpt) = values.getValue(opt)
    if (v(AlbumPageOpt.InfoShow) < 0.5f) return

    val resources = LocalContext.current.resources
    val count = if (songs.isNotEmpty()) songs.size else album.numberOfSongs
    val totalMs = songs.sumOf { it.duration }
    val minutes = (totalMs / 60_000.0).roundToInt().coerceAtLeast(if (songs.isEmpty()) 0 else 1)
    val line =
        listOfNotNull(
            artist.takeIf { it.isNotBlank() },
            if (count > 0) resources.getQuantityString(R.plurals.album_page_bubble_songs, count, count) else null,
            if (minutes > 0) resources.getQuantityString(R.plurals.album_page_bubble_minutes, minutes, minutes) else null,
            album.year.takeIf { it > 0 }?.toString(),
        ).joinToString(" · ")

    AlbumPageInfoText(line, values)
}

/** The styled info line itself, also used by the artist page. */
@Composable
internal fun AlbumPageInfoText(
    line: String,
    values: Map<AlbumPageOpt, Float>,
    // Own place and alignment for the artist page's section titles; null = the info line's.
    modifier: Modifier? = null,
    textAlign: TextAlign = TextAlign.Center,
) {
    fun v(opt: AlbumPageOpt) = values.getValue(opt)
    val font = LocalFontRoles.current?.get(FontRole.AlbumInfo)
    val base = LocalTextStyle.current

    Text(
        style = if (font == null) base else base.copy(fontFamily = font.family, fontSynthesis = font.synthesis),
        text = if (v(AlbumPageOpt.InfoCaps) >= 0.5f) line.uppercase() else line,
        modifier =
            modifier ?: Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = v(AlbumPageOpt.InfoTop).dp, bottom = v(AlbumPageOpt.InfoBottom).dp),
        fontSize = (v(AlbumPageOpt.InfoSize) * (font?.scale ?: 1f)).sp,
        fontWeight = font?.weight ?: FontWeight(v(AlbumPageOpt.InfoWeight).roundToInt()),
        letterSpacing = if (font?.script == true) 0.sp else v(AlbumPageOpt.InfoSpacing).sp,
        // ColorfulX: the info line takes the second color, section titles (own modifier) the first.
        color = (LocalPageTextPalette.current?.second?.takeIf { modifier == null } ?: albumPageTextColor()).copy(alpha = v(AlbumPageOpt.InfoOpacity) / 100f),
        textAlign = textAlign,
    )
}
