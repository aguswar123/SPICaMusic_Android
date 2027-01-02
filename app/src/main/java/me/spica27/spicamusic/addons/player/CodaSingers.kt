// SPDX-License-Identifier: AGPL-3.0-or-later
// The singer header of Coda's lyrics page, after the group header of Messages.
package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.findPlayingIndex
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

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

/** Moves each circle further out until it touches none of those placed before it on its side. */
private fun spread(seats: List<CodaSeat>): List<CodaSeat> {
    val placed = mutableListOf<CodaSeat>()
    seats.forEach { seat ->
        val side = if (seat.x < 0f) -1f else 1f
        var far = abs(seat.x)
        // Nearest first, so one move never lands on a circle already passed.
        placed.filter { it.x * side >= 0f }.sortedBy { abs(it.x) }.forEach { other ->
            val need = (seat.size + other.size) / 2f + BETWEEN
            val dy = seat.y - other.y
            if (hypot(far - abs(other.x), dy) < need) far = abs(other.x) + sqrt((need * need - dy * dy).coerceAtLeast(0f))
        }
        placed += seat.copy(x = side * far)
    }
    return placed
}

/** While someone sings, the others give up a fifth of their width. */
private const val OTHERS = 0.8f

/** Puts the singers to the left and right of a cover of radius [radius]. */
private fun seatsFor(
    count: Int,
    radius: Float,
    artist: Float,
    singing: Set<Int>,
    grown: Float,
): List<CodaSeat> {
    val shrink = if (singing.isEmpty()) artist else artist * OTHERS
    val r =
        SingerSizes.mapIndexed { i, base ->
            val idle = minOf(base * shrink, radius * 2f - 8f)
            // A singer's circle grows up to the cover's width, never past it.
            (if (i in singing) maxOf(idle, radius * 2f * grown) else idle) / 2f
        }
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

    // One side's big circle sits high, the other's reaches the foot of the cover.
    if (count > 0) seats += hug(0, -1, -0.25f * radius)
    if (count > 1) seats += hug(1, 1, radius - r[1])
    if (count > 2) seats += hug(2, 1, -0.7f * radius)
    if (count > 3) seats += hug(3, -1, radius - r[3])

    fun outer(side: Int) = seats.filter { it.x * side > 0 }.maxOf { abs(it.x) + it.size / 2f }
    if (count > 4) seats += CodaSeat(-(outer(-1) + BETWEEN + r[4]), 0f, r[4] * 2f)
    if (count > 5) seats += CodaSeat(outer(1) + BETWEEN + r[5], 0f, r[5] * 2f)
    if (count > 6) seats += CodaSeat(seats[4].x, -(r[4] + r[6] + BETWEEN), r[6] * 2f)
    return spread(seats)
}

internal fun codaCluster(
    count: Int,
    buttonSize: Dp,
    width: Dp,
    coverPercent: Int,
    artistPercent: Int,
    singing: Set<Int>,
    singingPercent: Int,
): CodaCluster {
    val radius = COVER / 2f * coverPercent / 100f
    // The heart and menu buttons stand level with the cover, so the singers stay between them.
    val limit = width.value / 2f - 16f - buttonSize.value - 4f

    fun fitted(active: Set<Int>): List<CodaSeat> {
        var artist = artistPercent / 100f
        var grown = singingPercent / 100f
        var seats = seatsFor(count, radius, artist, active, grown)
        while (true) {
            val over = seats.indices.filter { abs(seats[it].x) + seats[it].size / 2f > limit }
            if (over.isEmpty()) break
            // Give way where it helps: the grown circle if that is what sticks out.
            when {
                over.any { it in active } && grown > 0.5f -> grown -= 0.05f
                artist > 0.4f -> artist -= 0.05f
                grown > 0.4f -> grown -= 0.05f
                else -> break
            }
            seats = seatsFor(count, radius, artist, active, grown)
        }
        return seats
    }
    // One height for everyone who may sing, so the cover and lyrics never jump.
    val everyone = List(count) { it }
    val layouts = everyone.map { fitted(setOf(it)) } + listOf(fitted(emptySet()), fitted(everyone.toSet()))
    var top = maxOf(radius, buttonSize.value / 2f)
    layouts.forEach { seats -> seats.forEach { top = maxOf(top, it.size / 2f - it.y) } }
    return CodaCluster(fitted(singing), (radius * 2f).dp, top.dp)
}

/** Who sings now, as places in the singer list, and whether the lyrics can tell at all. */
internal data class CodaSinging(
    val known: Boolean = false,
    val now: Set<Int> = emptySet(),
)

/** A line stays lit this long after its end, so short breaths do not make the circles jump. */
private const val HOLD_MS = 800L

private fun voicesAt(
    lines: List<LyricItem>,
    time: Long,
    behind: LyricItem.Agent?,
): List<LyricItem.Agent> {
    val current = lines.getOrNull(lines.findPlayingIndex(time))
    return lines.flatMap { line ->
        if (line is LyricItem.WordsLyric) {
            val main = if (time >= line.startTime && time < line.endTime + HOLD_MS) line.voiceAgents() else emptyList()
            main +
                line.accompaniment
                    .filter { time >= it.startTime && time < it.endTime + HOLD_MS }
                    .flatMap { if (behind != null) listOf(behind) else it.voiceAgents() }
        } else if (line === current) {
            line.voiceAgents()
        } else {
            emptyList()
        }
    }
}

@Composable
internal fun rememberCodaSinging(cast: CodaCast): CodaSinging {
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()
    val player = LocalPlayerViewModel.current
    val lines = state.displayed?.items.orEmpty()
    val offset = state.lyricsOffsetMs
    val singing by produceState(CodaSinging(), lines, offset, cast) {
        val behind = LyricItem.Agent(BACKGROUND_VOICE).takeIf { BACKGROUND_VOICE in cast.picks }
        val known = behind != null || cast.voices.any { cast.target(it.id) >= 0 }
        while (true) {
            val now =
                voicesAt(lines, player.getCurrentPositionMs() + offset, behind)
                    .flatMap { voice ->
                        if (voice.type.equals("group", ignoreCase = true)) {
                            cast.singers.indices.filter { it != cast.harmony }
                        } else {
                            listOf(cast.target(voice.id))
                        }
                    }.filter { it >= 0 }
                    .toSet()
            value = CodaSinging(known, now)
            delay(100)
        }
    }
    return singing
}

/** A circle per singer beside the cover (drawn by CodaCover), and the title's bubble below. */
@Composable
internal fun CodaSingerHeader(
    cast: CodaCast,
    buttonSize: Dp,
    iconSize: Dp,
    circleOpacity: Float,
    cluster: CodaCluster,
    singing: CodaSinging,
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
    val singers = cast.singers
    var picking by remember(item?.mediaId) { mutableStateOf(false) }
    if (picking) CodaVoiceDialog(cast) { picking = false }
    val top = cluster.top
    val radius = cluster.cover / 2
    val bubble = rememberCoda(CodaSingerTitleSize) / 100f
    val move = rememberCoda(CodaSingerTitleMove).dp
    val glow = if (rememberCoda(CodaSingerGlow) == 1) rememberCoda(CodaSingerGlowStrength) / 100f else 0f
    val dim = rememberCoda(CodaSingerDim) / 100f
    // The bubble starts a little behind the foot of the cover. Its text stays clear of it.
    val under = radius - 6.dp * bubble + move
    val plate = Modifier.background(ink.copy(alpha = circleOpacity), CircleShape)
    Box(modifier.fillMaxWidth()) {
        // First, so that it lies behind the singers too.
        Row(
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
            horizontalArrangement = Arrangement.spacedBy(10.dp * bubble),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    item?.mediaMetadata?.title?.toString().orEmpty(),
                    style = TextStyle(ink, (15 * bubble).sp, FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // The line is kept while nobody sings, so the bubble holds its height.
                if (singing.known) {
                    Text(
                        singing.now.mapNotNull { singers.getOrNull(it) }.joinToString(" & ").ifEmpty { " " },
                        style = TextStyle(ink.copy(alpha = 0.75f), (12 * bubble).sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Shown until every voice of the lyrics has a circle.
            if (cast.unplaced) {
                Icon(
                    Icons.Filled.Add,
                    stringResource(R.string.coda_singer_pick),
                    Modifier
                        .size(24.dp * bubble)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.22f))
                        .clickable { picking = true },
                    tint = ink,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(top + radius)) {
            singers.take(cluster.seats.size).forEachIndexed { i, name ->
                val seat = cluster.seats[i]
                val lit = i in singing.now
                val x by animateFloatAsState(seat.x, label = "singerX")
                val y by animateFloatAsState(seat.y, label = "singerY")
                val width by animateFloatAsState(seat.size, label = "singerSize")
                val shine by animateFloatAsState(if (lit) glow else 0f, label = "singerGlow")
                val faded by animateFloatAsState(if (!lit && singing.now.isNotEmpty()) dim else 0f, label = "singerDim")
                CodaSinger(
                    name,
                    artists.firstOrNull { it.name.equals(name, ignoreCase = true) },
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(x.dp, top + (y - width / 2f).dp)
                        .zIndex(if (lit) 1f else 0f),
                    size = width.dp,
                    harmony = i == cast.harmony,
                    glow = { shine },
                    alpha = { 1f - faded },
                )
            }
        }
        CodaIconButton(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            stringResource(R.string.favorite),
            Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = top - buttonSize / 2).then(plate),
            tint = if (liked) Color(0xFFFF3B30) else ink,
            size = buttonSize,
            iconSize = iconSize,
            onClick = { player.toggleLikeCurrentSong() },
        )
        Box(Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = top - buttonSize / 2)) { more(buttonSize, iconSize) }
    }
}

@Composable
private fun CodaSinger(
    name: String,
    artist: Artist?,
    modifier: Modifier,
    size: Dp,
    harmony: Boolean,
    glow: () -> Float,
    alpha: () -> Float,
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
            .drawBehind {
                val strength = glow().coerceIn(0f, 1f)
                if (strength > 0f) {
                    val reach = this.size.minDimension * 0.75f
                    drawCircle(
                        Brush.radialGradient(
                            0.6f to ink.copy(alpha = strength),
                            1f to Color.Transparent,
                            center = center,
                            radius = reach,
                        ),
                        radius = reach,
                    )
                }
            }.graphicsLayer { this.alpha = alpha() }
            .clip(CircleShape)
            .background(ink.copy(alpha = 0.18f))
            .border(1.dp, ink.copy(alpha = 0.22f), CircleShape),
    ) {
        val picture = artist?.artwork()
        if (harmony) {
            Icon(Icons.Filled.MusicNote, name, Modifier.fillMaxSize().padding(size / 4), tint = ink)
        } else if (picture == null) {
            initials()
        } else {
            AudioCover(picture, Modifier.fillMaxSize(), placeHolder = initials, backdrop = false)
        }
    }
}
