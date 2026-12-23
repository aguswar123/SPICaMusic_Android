package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.R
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

    Text(
        text = if (v(AlbumPageOpt.InfoCaps) >= 0.5f) line.uppercase() else line,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = v(AlbumPageOpt.InfoTop).dp, bottom = v(AlbumPageOpt.InfoBottom).dp),
        fontSize = v(AlbumPageOpt.InfoSize).sp,
        fontWeight = FontWeight(v(AlbumPageOpt.InfoWeight).roundToInt()),
        letterSpacing = v(AlbumPageOpt.InfoSpacing).sp,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = v(AlbumPageOpt.InfoOpacity) / 100f),
        textAlign = TextAlign.Center,
    )
}
