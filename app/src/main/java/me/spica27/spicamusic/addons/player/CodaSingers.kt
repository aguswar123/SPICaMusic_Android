// SPDX-License-Identifier: AGPL-3.0-or-later
// The singer header of Coda's lyrics page, after the group header of Messages.
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import kotlin.math.abs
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

/** The cover's width at a header size of 100%. The seats below are measured against it. */
private val BaseCover = 88.dp

/** How far the title reaches up behind the cover, at 100%. */
private const val TITLE_TUCK = 10

/** One singer's circle: where its middle is from the cover's middle, and how wide it is. In dp. */
internal data class CodaSeat(
    val x: Int,
    val y: Int,
    val size: Int,
)

/** Spread to the left and right of the cover, as in Messages. Taken in this order. */
private val Seats =
    listOf(
        CodaSeat(-74, -18, 46),
        CodaSeat(76, 8, 46),
        CodaSeat(62, -32, 26),
        CodaSeat(-62, 22, 24),
        CodaSeat(-120, 6, 32),
        CodaSeat(121, -14, 32),
        CodaSeat(-118, -32, 24),
    )

/** The seats in use at one header size, and how far the group reaches above the cover's middle. */
internal data class CodaCluster(
    val seats: List<CodaSeat>,
    val scale: Float,
    val top: Dp,
) {
    val cover: Dp get() = BaseCover * scale
}

internal fun codaCluster(
    count: Int,
    buttonSize: Dp,
    width: Dp,
    percent: Int,
): CodaCluster {
    val seats = Seats.take(count)
    // A large header is held back where it would leave the screen.
    val reach = seats.maxOfOrNull { abs(it.x) + it.size / 2 } ?: 44
    val scale = minOf(percent / 100f, (width.value / 2f - 4f) / reach)
    var top = BaseCover / 2 * scale
    seats.forEach {
        val above = (it.size / 2 - it.y).dp * scale
        top = maxOf(top, above)
        // A circle under the heart or menu button starts below it.
        val underButton = (abs(it.x) + it.size / 2).dp * scale > width / 2 - 16.dp - buttonSize
        if (underButton) top = maxOf(top, buttonSize + above + 4.dp)
    }
    return CodaCluster(seats, scale, top)
}

/**
 * Everyone on this song: its artists, then singers only the lyrics name. Voices without a name
 * are numbered when there is nobody else to show.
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
        val artists =
            artist
                .split(Regex("""\s*(?:,|;| / | & |\bfeat\.|\bft\.)\s*""", RegexOption.IGNORE_CASE))
                .filter { it.isNotBlank() }
        val named = voices.mapNotNull { voice -> voice.name?.takeIf { it.isNotBlank() } }
        (artists + named)
            .map { it.trim() }
            .distinctBy { it.lowercase() }
            .ifEmpty { List(voices.size) { numbered.format(it + 1) } }
            .take(Seats.size)
    }
}

/** The cover in the middle (drawn by CodaCover), a circle per singer, and the title below. */
@Composable
internal fun CodaSingerHeader(
    singers: List<String>,
    buttonSize: Dp,
    iconSize: Dp,
    circleOpacity: Float,
    cluster: CodaCluster,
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
    val top = cluster.top
    val scale = cluster.scale
    val plate = Modifier.background(ink.copy(alpha = circleOpacity), CircleShape)
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(top + cluster.cover / 2 - TITLE_TUCK.dp * scale)) {
                singers.forEachIndexed { i, name ->
                    val seat = cluster.seats[i]
                    CodaSinger(
                        name,
                        artists.firstOrNull { it.name.equals(name, ignoreCase = true) },
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(seat.x.dp * scale, top + (seat.y - seat.size / 2).dp * scale),
                        size = seat.size.dp * scale,
                    )
                }
            }
            // The cover is drawn above the page, so the top of the bubble goes behind it.
            Text(
                item?.mediaMetadata?.title?.toString().orEmpty(),
                modifier =
                    Modifier
                        .widthIn(max = 260.dp * scale)
                        .background(ink.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, ink.copy(alpha = 0.18f), CircleShape)
                        .padding(
                            start = 16.dp * scale,
                            end = 16.dp * scale,
                            top = (TITLE_TUCK + 3).dp * scale,
                            bottom = 7.dp * scale,
                        ),
                style = TextStyle(ink, (15 * scale).sp, FontWeight.SemiBold),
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
    size: Dp,
) {
    val ink = LocalPlayerInk.current
    val initials: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() },
                style = TextStyle(ink, (size.value * 0.36f).sp, FontWeight.Bold),
            )
        }
    }
    Box(
        modifier
            .size(size)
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
