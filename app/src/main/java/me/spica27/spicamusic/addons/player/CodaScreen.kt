// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout and behaviour follow Coda, written in Compose.
package me.spica27.spicamusic.addons.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artworkflow.ArtworkFlowPlayerSlot
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.player.api.PlayMode
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.LyricsSourceRoute
import me.spica27.spicamusic.ui.navigation.PlaylistPickerRoute
import me.spica27.spicamusic.ui.navigation.SleepTimerRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsPanel
import me.spica27.spicamusic.ui.player.pages.CurrPlaylistPage
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.LyricsDisplayMode
import org.koin.compose.koinInject

private enum class CodaPage { Cover, Lyrics, Queue }

/** Coda style's full player. The sheet it rides on is the app's, until it gets its own. */
@Composable
internal fun CodaScreen(
    state: MochyPlayerState,
    stage: CodaStage,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val duration = rememberPlayerDuration()
    val ride = rememberCoverRide()
    LaunchedEffect(duration, ride) {
        state.durationMs = duration
        state.ride = ride
    }
    LaunchedEffect(item == null) { if (item == null) state.close() }
    if (!state.visible) return

    var page by remember { mutableStateOf(CodaPage.Cover) }
    SideEffect {
        stage.header = page != CodaPage.Cover
        stage.back = { page = CodaPage.Cover }
    }
    DisposableEffect(stage) { onDispose { stage.header = false } }
    var card by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var box by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // Worked out while composing, so it follows whichever of the two is placed last.
    val area = codaBounds(card, box)
    val screenDensity = LocalDensity.current
    with(screenDensity) {
        val left = area.left + 24.dp.toPx()
        val top = area.top + 20.dp.toPx()
        val thumb = Rect(left, top, left + 72.dp.toPx(), top + 72.dp.toPx())
        SideEffect { stage.thumb = thumb }
    }
    val slide = with(screenDensity) { 300.dp.roundToPx() }
    val arrived by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    LaunchedEffect(arrived) { state.squared = arrived }

    // A page opened from a menu would be hidden under the player, so the player makes way.
    val route = LocalBackStack.current.lastScreenOrNull()
    val openedOn = remember(state.expanded) { route }
    LaunchedEffect(route) { if (state.expanded && route != openedOn) state.close() }
    if (state.expanded) {
        BackHandler { state.close() }
        BackHandler(enabled = page != CodaPage.Cover) { page = CodaPage.Cover }
    }

    val view = LocalView.current
    val covering by remember(state) { derivedStateOf { state.progress.value > 0.6f } }
    DisposableEffect(view, covering) {
        val controller = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        if (covering) controller?.isAppearanceLightStatusBars = false
        onDispose { if (covering && before != null) controller?.isAppearanceLightStatusBars = before }
    }

    val artwork = item?.mediaMetadata?.artwork()
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = state.anchors().pill.top * (1f - state.progress.value.coerceIn(0f, 1f))
                alpha = (state.progress.value * 4f).coerceIn(0f, 1f)
                val corner = if (arrived) 0f else 28.dp.toPx()
                shape = RoundedCornerShape(topStart = corner, topEnd = corner)
                clip = true
            }.onGloballyPositioned { card = it }
            .background(Color(0xFF141416))
            // Nothing behind the player gets touches.
            .pointerInput(Unit) { detectTapGestures {} }
            .pointerInput(state) {
                val tracker = VelocityTracker()
                var travelled = 0f
                var wasOpen = true
                detectVerticalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        travelled = 0f
                        wasOpen = state.expanded
                        state.grab()
                    },
                    onDragEnd = { state.release(tracker.calculateVelocity().y, travelled, wasOpen, density) },
                    onDragCancel = { state.release(0f, travelled, wasOpen, density) },
                ) { change, amount ->
                    change.consume()
                    travelled += amount
                    tracker.addPosition(change.uptimeMillis, androidx.compose.ui.geometry.Offset(0f, travelled))
                    state.drag(amount)
                }
            },
    ) {
        ArtworkFlowPlayerSlot(player = player, visible = true, darkByDefault = true, modifier = Modifier.fillMaxSize()) {
            AudioCover(artwork, Modifier.fillMaxSize().blur(64.dp))
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(60.dp, 5.dp).background(Color.White.copy(alpha = 0.4f), RoundedCornerShape(3.dp)))
            AnimatedContent(
                targetState = page,
                modifier =
                    Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { box = it },
                // Coda: the cover page leaves upward, lyrics and queue grow from 90%.
                transitionSpec = {
                    val change =
                        if (initialState == CodaPage.Cover) {
                            (fadeIn(tween(180)) + scaleIn(spring(1f, 350f), 0.9f)) togetherWith
                                (slideOutVertically(tween(240)) { -slide } + fadeOut(tween(240)))
                        } else if (targetState == CodaPage.Cover) {
                            (slideInVertically(tween(220, 70)) { -slide } + fadeIn(tween(220, 70))) togetherWith
                                (fadeOut(tween(180)) + scaleOut(spring(1f, 350f), 0.9f))
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                        }
                    change using SizeTransform(clip = false)
                },
                label = "codaPage",
            ) { shown ->
                if (shown == CodaPage.Cover) {
                    var column by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    var hole by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    // Measured inside its own page, so the page's slide does not move the target.
                    val slot = codaBounds(column, hole)
                    val corner = area.topLeft
                    SideEffect {
                        if (!slot.isEmpty) stage.big = slot.translate(corner)
                    }
                    Column(Modifier.fillMaxSize().onGloballyPositioned { column = it }) {
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            // Room only: CodaCover draws the picture here.
                            Spacer(Modifier.size(minOf(maxWidth, maxHeight)).onGloballyPositioned { hole = it })
                        }
                        CodaTitleRow(Modifier.padding(horizontal = 32.dp))
                    }
                } else {
                    Column {
                        Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.size(72.dp))
                            CodaTitleRow(Modifier.padding(start = 12.dp))
                        }
                        CodaPanel(shown, Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) { page = CodaPage.Cover }
                    }
                }
            }
            Column(Modifier.widthIn(max = 484.dp).fillMaxWidth().padding(horizontal = 32.dp)) {
                Spacer(Modifier.height(12.dp))
                CodaSeek()
                Spacer(Modifier.height(16.dp))
                CodaTransport()
                Spacer(Modifier.height(20.dp))
                CodaVolume(state)
                Spacer(Modifier.height(4.dp))
                CodaBottomRow(page) { page = if (page == it) CodaPage.Cover else it }
            }
        }
    }
}

/** Where [child] lies within [parent]; empty until both are placed. */
private fun codaBounds(
    parent: LayoutCoordinates?,
    child: LayoutCoordinates?,
): Rect =
    if (parent != null && child != null && parent.isAttached && child.isAttached) {
        parent.localBoundingBoxOf(child, false)
    } else {
        Rect.Zero
    }

@Composable
private fun CodaTitleRow(modifier: Modifier) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val liked by player.currentSongIsLike.collectAsStateWithLifecycle()
    val backStack = LocalBackStack.current
    val songs = koinInject<ISongRepository>()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                item?.mediaMetadata?.title?.toString().orEmpty(),
                style = TextStyle(Color.White, 20.sp, FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CodaArtistLine(item?.mediaMetadata?.artist?.toString().orEmpty(), TextStyle(Color.White.copy(alpha = 0.62f), 20.sp))
        }
        CodaIconButton(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.coda_add_to_playlist)) {
            val id = item?.mediaId?.toLongOrNull() ?: return@CodaIconButton
            scope.launch { songs.getSongByMediaStoreId(id)?.let { backStack.add(PlaylistPickerRoute(song = it)) } }
        }
        CodaIconButton(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            stringResource(R.string.favorite),
            tint = if (liked) Color(0xFFFF3B30) else Color.White,
            onClick = { player.toggleLikeCurrentSong() },
        )
        Box {
            CodaIconButton(Icons.Filled.MoreHoriz, stringResource(R.string.coda_more)) { menu = true }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.coda_lyrics_source)) },
                    onClick = {
                        menu = false
                        backStack.add(LyricsSourceRoute)
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.coda_use_stemfy)) },
                    onClick = {
                        menu = false
                        scope.launch { prefs.setInt(CodaStyleKey, 0) }
                    },
                )
            }
        }
    }
}

/** The app's lyrics or queue, in the cover's place. */
@Composable
private fun CodaPanel(
    page: CodaPage,
    modifier: Modifier,
    onBack: () -> Unit,
) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Color.White, onPrimary = Color.Black)) {
        CompositionLocalProvider(LocalContentColor provides Color.White, LocalEmbeddedLyrics provides true) {
            Box(modifier) {
                if (page == CodaPage.Lyrics) {
                    LyricsPanel(modifier = Modifier.fillMaxSize(), displayMode = LyricsDisplayMode.Compact)
                } else {
                    CurrPlaylistPage(
                        onNavigateBack = onBack,
                        navigationIcon = Icons.Rounded.KeyboardArrowDown,
                        navigationContentDescription = stringResource(R.string.coda_back),
                        chromeColor = Color.Black,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.fillMaxSize(),
                        hazeState = rememberHazeState(),
                    )
                }
            }
        }
    }
}

private fun codaTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun CodaSeek() {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val duration by player.currentDuration.collectAsStateWithLifecycle()
    var position by remember { mutableLongStateOf(player.getCurrentPositionMs()) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(item?.mediaId) {
        while (true) {
            position = player.getCurrentPositionMs()
            delay(200)
        }
    }
    val total = duration.coerceAtLeast(1L).toFloat()
    val shown = (drag ?: position.toFloat()).coerceIn(0f, total)
    CodaSlider(
        value = shown / total,
        description = stringResource(R.string.coda_position),
        onChange = { drag = it * total },
        onFinished = {
            drag?.let {
                player.seekTo(it.toLong())
                position = it.toLong()
            }
            drag = null
        },
        modifier = Modifier.fillMaxWidth().height(28.dp),
    )
    val faint = TextStyle(Color.White.copy(alpha = 0.6f), 12.sp)
    val extras = item?.mediaMetadata?.extras
    val format = extras?.getString("mimeType").orEmpty().substringAfter('/').removePrefix("x-").uppercase()
    val rate = (extras?.getInt("bitRate") ?: 0) / 1000
    val quality =
        listOfNotNull(
            when (format) {
                "MPEG" -> "MP3"
                "MP4", "MP4A-LATM" -> "M4A"
                else -> format.ifEmpty { null }
            },
            if (rate > 0) "${rate}kbps" else null,
        ).joinToString(" · ")
    Box(Modifier.fillMaxWidth()) {
        Text(codaTime(shown.toLong()), Modifier.align(Alignment.CenterStart), style = faint)
        if (quality.isNotEmpty()) {
            Text(
                quality,
                Modifier.align(Alignment.Center).background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(9.dp)).padding(horizontal = 8.dp),
                style = faint.copy(fontSize = 11.sp),
                maxLines = 1,
            )
        }
        Text("-" + codaTime((duration - shown.toLong()).coerceAtLeast(0L)), Modifier.align(Alignment.CenterEnd), style = faint)
    }
}

@Composable
private fun CodaTransport() {
    val player = LocalPlayerViewModel.current
    val playing by player.isPlaying.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        CodaTransportButton(CodaGlyph.Previous, 32.dp, stringResource(R.string.previous)) { player.skipToPrevious() }
        CodaTransportButton(
            if (playing) CodaGlyph.Pause else CodaGlyph.Play,
            44.dp,
            stringResource(R.string.play),
        ) { player.togglePlayPause() }
        CodaTransportButton(CodaGlyph.Next, 32.dp, stringResource(R.string.next)) { player.skipToNext() }
    }
}

@Composable
private fun CodaVolume(state: MochyPlayerState) {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(state.expanded) {
        do {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(300)
        } while (state.expanded)
    }
    val faint = Color.White.copy(alpha = 0.6f)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        me.spica27.spicamusic.addons.icons.Icon(Icons.AutoMirrored.Filled.VolumeDown, null, Modifier.size(18.dp), faint)
        CodaSlider(
            value = (drag ?: volume.toFloat()) / max,
            description = stringResource(R.string.coda_volume),
            onChange = {
                drag = it * max
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * max).roundToInt(), 0)
            },
            onFinished = {
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                drag = null
            },
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp).height(32.dp),
        )
        me.spica27.spicamusic.addons.icons.Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.width(18.dp).height(18.dp), faint)
    }
}

@Composable
private fun CodaBottomRow(
    page: CodaPage,
    onPage: (CodaPage) -> Unit,
) {
    val player = LocalPlayerViewModel.current
    val mode by player.playMode.collectAsStateWithLifecycle()
    val backStack = LocalBackStack.current
    Row(Modifier.fillMaxWidth().height(50.dp), Arrangement.SpaceAround, Alignment.CenterVertically) {
        CodaIconButton(
            when (mode) {
                PlayMode.SHUFFLE -> Icons.Rounded.Shuffle
                PlayMode.LIST -> Icons.Rounded.RepeatOne
                else -> Icons.Rounded.Repeat
            },
            stringResource(R.string.coda_play_mode),
            lit = mode != PlayMode.LOOP,
        ) {
            player.setPlayMode(
                when (mode) {
                    PlayMode.LOOP -> PlayMode.LIST
                    PlayMode.LIST -> PlayMode.SHUFFLE
                    else -> PlayMode.LOOP
                },
            )
        }
        CodaIconButton(Icons.Rounded.FormatQuote, stringResource(R.string.coda_lyrics), lit = page == CodaPage.Lyrics) {
            onPage(CodaPage.Lyrics)
        }
        CodaIconButton(Icons.Filled.Schedule, stringResource(R.string.settings_sleep_timer)) { backStack.add(SleepTimerRoute) }
        CodaIconButton(Icons.AutoMirrored.Filled.PlaylistPlay, stringResource(R.string.coda_queue), lit = page == CodaPage.Queue) {
            onPage(CodaPage.Queue)
        }
    }
}
