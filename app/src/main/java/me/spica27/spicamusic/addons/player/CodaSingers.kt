// SPDX-License-Identifier: AGPL-3.0-or-later
// The singer header of Coda's lyrics page, after the group header of Messages.
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
import kotlin.math.sqrt
import kotlin.math.hypot
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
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

/** Sizes at 100%, in dp. The cover is the main thing: no singer is ever as wide as it. */
private const val COVER = 88f

/** Singers in the order they are taken: left, right, right, left, far left, far right, far left. */
private val SingerSizes = listOf(46f, 46f, 26f, 26f, 32f, 32f, 24f)

private const val GAP = 6f
private const val BETWEEN = 4f

/** One singer's circle: where its middle is from the cover's middle, and how wide it is. In dp. */
internal data class CodaSeat(
    val x: Float,
    val y: Float,
    val size: Float,
)

/** The seats in use, the cover's width, and how far the singers reach above its middle. */
internal data class CodaCluster(
    val seats: List<CodaSeat>,
    val cover: Dp,
    val top: Dp,
)

/** Puts the singers to the left and right of a cover of radius [radius]. */
private fun seatsFor(
    count: Int,
    radius: Float,
    artist: Float,
): List<CodaSeat> {
    val r = SingerSizes.map { minOf(it * artist, radius * 2f - 8f) / 2f }
    val seats = mutableListOf<CodaSeat>()

    // Just off the cover's edge, at height y.
    fun hug(
        i: Int,
        side: Int,
        y: Float,
    ): CodaSeat {
        val far = radius + GAP + r[i]
        return CodaSeat(side * sqrt((far * far - y * y).coerceAtLeast(0f)), y, r[i] * 2f)
    }

    // The same, moved further out if it would touch the big circle on its side.
    fun clear(
        seat: CodaSeat,
        other: CodaSeat,
        side: Int,
    ): CodaSeat {
        val need = (seat.size + other.size) / 2f + BETWEEN
        val dy = seat.y - other.y
        if (hypot(seat.x - other.x, dy) >= need) return seat
        return seat.copy(x = other.x + side * sqrt((need * need - dy * dy).coerceAtLeast(0f)))
    }

    // One side's big circle sits high, the other's reaches the foot of the cover.
    if (count > 0) seats += hug(0, -1, -0.25f * radius)
    if (count > 1) seats += hug(1, 1, radius - r[1])
    if (count > 2) seats += clear(hug(2, 1, -0.7f * radius), seats[1], 1)
    if (count > 3) seats += clear(hug(3, -1, radius - r[3]), seats[0], -1)

    fun outer(side: Int) = seats.filter { it.x * side > 0 }.maxOf { abs(it.x) + it.size / 2f }
    if (count > 4) seats += CodaSeat(-(outer(-1) + BETWEEN + r[4]), 0f, r[4] * 2f)
    if (count > 5) seats += CodaSeat(outer(1) + BETWEEN + r[5], 0f, r[5] * 2f)
    if (count > 6) seats += CodaSeat(seats[4].x, -(r[4] + r[6] + BETWEEN), r[6] * 2f)
    return seats
}

internal fun codaCluster(
    count: Int,
    buttonSize: Dp,
    width: Dp,
    coverPercent: Int,
    artistPercent: Int,
): CodaCluster {
    val radius = COVER / 2f * coverPercent / 100f
    val half = width.value / 2f
    var artist = artistPercent / 100f
    var seats = seatsFor(count, radius, artist)
    // Many or large singers are held back where they would leave the screen.
    while (artist > 0.4f && seats.any { abs(it.x) + it.size / 2f > half - 4f }) {
        artist -= 0.05f
        seats = seatsFor(count, radius, artist)
    }
    var top = radius
    seats.forEach {
        val above = it.size / 2f - it.y
        top = maxOf(top, above)
        // A circle under the heart or menu button starts below it.
        if (abs(it.x) + it.size / 2f > half - 16f - buttonSize.value) top = maxOf(top, buttonSize.value + above + 4f)
    }
    return CodaCluster(seats, (radius * 2f).dp, top.dp)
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
            .take(SingerSizes.size)
    }
}

/** A circle per singer beside the cover (drawn by CodaCover), and the title's bubble below. */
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
    val radius = cluster.cover / 2
    val bubble = rememberCoda(CodaSingerTitleSize) / 100f
    val move = rememberCoda(CodaSingerTitleMove).dp
    // The bubble starts a little behind the foot of the cover. Its text stays clear of it.
    val under = radius - 6.dp * bubble + move
    val plate = Modifier.background(ink.copy(alpha = circleOpacity), CircleShape)
    Box(modifier.fillMaxWidth()) {
        // First, so that it lies behind the singers too.
        Text(
            item?.mediaMetadata?.title?.toString().orEmpty(),
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = top + under)
                    .widthIn(max = 260.dp * bubble)
                    // The cover lies below this page, so its circle is cut out of the bubble.
                    .drawWithContent {
                        val cover = Path()
                        cover.addOval(Rect(Offset(size.width / 2f, -under.toPx()), radius.toPx()))
                        clipPath(cover, ClipOp.Difference) { this@drawWithContent.drawContent() }
                    }.background(ink.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, ink.copy(alpha = 0.18f), CircleShape)
                    .padding(horizontal = 16.dp * bubble, vertical = 7.dp * bubble),
            style = TextStyle(ink, (15 * bubble).sp, FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.fillMaxWidth().height(top + radius)) {
            singers.take(cluster.seats.size).forEachIndexed { i, name ->
                val seat = cluster.seats[i]
                CodaSinger(
                    name,
                    artists.firstOrNull { it.name.equals(name, ignoreCase = true) },
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(seat.x.dp, top + (seat.y - seat.size / 2f).dp),
                    size = seat.size.dp,
                )
            }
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
