// SPDX-License-Identifier: AGPL-3.0-or-later
// The singer header of Coda's lyrics page, after the group header of Messages.
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

internal val CodaSingersKey = intPreferencesKey("coda_singer_header")

internal val CodaSingerCover = 68.dp
private val SingerSize = 44.dp

/** Places around the cover's middle, in the order they are taken. */
private val Seats =
    listOf(
        -66 to 12,
        66 to 12,
        0 to -58,
        -118 to -8,
        118 to -8,
    )

/** How far the circles reach above the cover's middle. */
internal fun codaSingerTop(count: Int): Dp = if (count >= 3) 80.dp else CodaSingerCover / 2

/**
 * Who sings this song: the lyrics' voices by name. Lyrics that name nobody give way to the
 * song's artists, and unnamed voices that outnumber those are numbered.
 */
@Composable
internal fun rememberCodaSingers(): List<String> {
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()
    val item by LocalPlayerViewModel.current.currentMediaItem.collectAsStateWithLifecycle()
    val lines = state.displayed?.items.orEmpty()
    val artist = item?.mediaMetadata?.artist?.toString().orEmpty()
    val numbered = stringResource(R.string.coda_singer_number)
    return remember(lines, artist, numbered) {
        val voices =
            lines
                .flatMap { line ->
                    val back = (line as? LyricItem.WordsLyric)?.accompaniment.orEmpty()
                    line.voiceAgents() + back.flatMap { it.voiceAgents() }
                }.distinctBy { it.id }
                .filterNot { it.type.equals("group", ignoreCase = true) }
        val named = voices.mapNotNull { voice -> voice.name?.takeIf { it.isNotBlank() } }.distinct()
        val artists =
            artist
                .split(Regex("""\s*(?:,|;| / | & |\bfeat\.|\bft\.)\s*""", RegexOption.IGNORE_CASE))
                .filter { it.isNotBlank() }
        when {
            named.isNotEmpty() && named.size == voices.size -> named
            voices.size > artists.size -> voices.mapIndexed { i, voice -> voice.name ?: numbered.format(i + 1) }
            else -> artists
        }.take(Seats.size)
    }
}

/** The cover in the middle (drawn by CodaCover), a circle per singer, and the title below. */
@Composable
internal fun CodaSingerHeader(
    singers: List<String>,
    buttonSize: Dp,
    iconSize: Dp,
    circleOpacity: Float,
    more: @Composable (Dp, Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val liked by player.currentSongIsLike.collectAsStateWithLifecycle()
    val repository = koinInject<IArtistRepository>()
    val flow = remember(repository) { repository.getAllArtistsFlow() }
    val artists by flow.collectAsState(emptyList())
    val ink = LocalPlayerInk.current
    val top = codaSingerTop(singers.size)
    val plate = Modifier.background(ink.copy(alpha = circleOpacity), CircleShape)
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(top + CodaSingerCover / 2)) {
                singers.forEachIndexed { i, name ->
                    val (x, y) = Seats[i]
                    CodaSinger(
                        name,
                        artists.firstOrNull { it.name.equals(name, ignoreCase = true) },
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(x.dp, top + y.dp - SingerSize / 2),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                item?.mediaMetadata?.title?.toString().orEmpty(),
                modifier =
                    Modifier
                        .widthIn(max = 260.dp)
                        .background(ink.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, ink.copy(alpha = 0.18f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                style = TextStyle(ink, 15.sp, FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CodaIconButton(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            stringResource(R.string.favorite),
            Modifier.align(Alignment.TopStart).padding(start = 16.dp).then(plate),
            tint = if (liked) Color(0xFFFF3B30) else ink,
            size = buttonSize,
            iconSize = iconSize,
            onClick = { player.toggleLikeCurrentSong() },
        )
        Box(Modifier.align(Alignment.TopEnd).padding(end = 16.dp)) { more(buttonSize, iconSize) }
    }
}

@Composable
private fun CodaSinger(
    name: String,
    artist: Artist?,
    modifier: Modifier,
) {
    val ink = LocalPlayerInk.current
    val initials: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() },
                style = TextStyle(ink, 16.sp, FontWeight.Bold),
            )
        }
    }
    Box(
        modifier
            .size(SingerSize)
            .clip(CircleShape)
            .background(ink.copy(alpha = 0.18f))
            .border(1.dp, ink.copy(alpha = 0.22f), CircleShape),
    ) {
        val picture = artist?.artwork()
        if (picture == null) {
            initials()
        } else {
            AudioCover(picture, Modifier.fillMaxSize(), placeHolder = initials, backdrop = false)
        }
    }
}
