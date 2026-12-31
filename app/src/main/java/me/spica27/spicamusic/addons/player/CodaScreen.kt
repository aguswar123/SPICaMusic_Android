// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout and behaviour follow Coda, written in Compose.
package me.spica27.spicamusic.addons.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import org.koin.compose.viewmodel.koinActivityViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import me.spica27.spicamusic.common.entity.LyricItem
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.spring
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
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // Cover with Coda's gaps (28 above, 32 below) and the title; short screens shrink it.
                val upper = minOf(maxWidth - 48.dp + 28.dp + 32.dp + 60.dp, maxHeight - 244.dp).coerceAtLeast(0.dp)
                val lower = maxHeight - upper
                var controls by remember { mutableStateOf(true) }
                var held by remember { mutableStateOf(false) }
                var touches by remember { mutableIntStateOf(0) }
                LaunchedEffect(page, controls, held, touches) {
                    if (page != CodaPage.Lyrics) {
                        controls = true
                    } else if (controls && !held) {
                        delay(3000)
                        controls = false
                    }
                }
                // Pages are stacked and only drawn differently, so nothing changes size on the way.
                val onCover = page == CodaPage.Cover
                val hidden = page == CodaPage.Lyrics && !controls
                var lastPanel by remember { mutableStateOf(CodaPage.Lyrics) }
                val panel = if (onCover) lastPanel else page
                // As Coda does, the lyrics are made ready shortly after the player has opened.
                var loaded by remember { mutableStateOf(false) }
                LaunchedEffect(arrived, page) {
                    if (page == CodaPage.Lyrics) {
                        loaded = true
                    } else if (arrived) {
                        delay(600)
                        loaded = true
                    }
                }
                SideEffect { lastPanel = panel }
                val cover by animateFloatAsState(
                    if (onCover) 1f else 0f,
                    if (onCover) tween(220, 70) else tween(240),
                    label = "codaCoverPage",
                )
                val content by animateFloatAsState(if (onCover) 0f else 1f, tween(180), label = "codaContent")
                val grow by animateFloatAsState(if (onCover) 0.9f else 1f, spring(1f, 350f), label = "codaGrow")
                val header by animateFloatAsState(
                    if (onCover) 0f else 1f,
                    if (onCover) tween(240) else tween(400, 80),
                    label = "codaTitle",
                )
                val queued by animateFloatAsState(if (panel == CodaPage.Queue) 1f else 0f, tween(180), label = "codaQueued")

                Box(Modifier.fillMaxSize().onGloballyPositioned { box = it }) {
                    if (loaded || panel == CodaPage.Queue) {
                        Column(Modifier.fillMaxSize().graphicsLayer { codaShow(content) }) {
                            Row(
                                Modifier
                                    .padding(start = 24.dp, end = 24.dp, top = 20.dp)
                                    .graphicsLayer { alpha = header },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(Modifier.size(72.dp))
                                CodaTitleRow(Modifier.padding(start = 12.dp))
                            }
                            Box(
                                Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp).graphicsLayer {
                                    scaleX = grow
                                    scaleY = grow
                                },
                            ) {
                                if (loaded) {
                                    CodaPanel(
                                        CodaPage.Lyrics,
                                        Modifier.fillMaxSize().graphicsLayer { codaShow(1f - queued) },
                                        hidden = hidden,
                                        below = lower,
                                        onTouch = { down, tapped ->
                                            held = down
                                            if (tapped) controls = !controls
                                            if (!down) touches++
                                        },
                                    ) { page = CodaPage.Cover }
                                }
                                if (panel == CodaPage.Queue) {
                                    CodaPanel(
                                        CodaPage.Queue,
                                        Modifier.fillMaxSize().graphicsLayer { alpha = queued },
                                        hidden = false,
                                        below = lower,
                                        onTouch = { _, _ -> },
                                    ) { page = CodaPage.Cover }
                                }
                            }
                        }
                    }

                    var column by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    var hole by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    // Measured inside its own page, so the page's slide does not move the target.
                    val slot = codaBounds(column, hole)
                    val corner = area.topLeft
                    SideEffect {
                        if (!slot.isEmpty) stage.big = slot.translate(corner)
                    }
                    Column(
                        Modifier
                            .height(upper)
                            .fillMaxWidth()
                            .graphicsLayer {
                                codaShow(cover)
                                translationY = -300.dp.toPx() * (1f - cover)
                            }.onGloballyPositioned { column = it },
                    ) {
                        BoxWithConstraints(
                            Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 32.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            // Room only: CodaCover draws the picture here.
                            Spacer(Modifier.size(minOf(maxWidth, maxHeight)).onGloballyPositioned { hole = it })
                        }
                        CodaTitleRow(Modifier.height(60.dp).padding(horizontal = 32.dp))
                    }

                    // Coda's gaps between the rows. The rows leave one a little after another.
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .height(lower)
                            .widthIn(max = 484.dp)
                            .fillMaxWidth()
                            // Shown, they keep touches from the lyrics behind.
                            .then(if (hidden) Modifier else Modifier.pointerInput(Unit) { detectTapGestures {} })
                            .padding(horizontal = 32.dp),
                    ) {
                        Spacer(Modifier.weight(1f))
                        Column(Modifier.codaLeave(hidden, 180.dp, showDelay = 25, hideDelay = 75)) { CodaSeek() }
                        Spacer(Modifier.weight(1.7f))
                        Box(Modifier.codaLeave(hidden, 165.dp, showDelay = 50, hideDelay = 50)) { CodaTransport() }
                        Spacer(Modifier.weight(2.2f))
                        Box(Modifier.codaLeave(hidden, 148.dp, showDelay = 75, hideDelay = 25)) { CodaVolume(state) }
                        Spacer(Modifier.weight(0.3f))
                        Box(Modifier.codaLeave(hidden, 128.dp, showDelay = 100, hideDelay = 0)) {
                            CodaBottomRow(page) { page = if (page == it) CodaPage.Cover else it }
                        }
                        Spacer(Modifier.weight(0.5f))
                    }
                }
            }
        }
    }
}

/** Fades a stacked page. Once unseen it is moved away, so that it takes no touches. */
private fun GraphicsLayerScope.codaShow(amount: Float) {
    alpha = amount
    translationX = if (amount <= 0.001f) size.width * 3f else 0f
}

/** A control row on its way out or back: down and fading, then out of reach. */
@Composable
private fun Modifier.codaLeave(
    hidden: Boolean,
    distance: Dp,
    showDelay: Int,
    hideDelay: Int,
): Modifier {
    val gone by animateFloatAsState(
        if (hidden) 1f else 0f,
        tween(240, if (hidden) hideDelay else showDelay),
        label = "codaLeave",
    )
    return graphicsLayer {
        translationY = distance.toPx() * gone
        translationX = if (gone >= 0.999f) size.width * 3f else 0f
        alpha = 1f - gone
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
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val lyricsState by lyrics.uiState.collectAsStateWithLifecycle()
    val hidden = rememberCodaPlaylistHidden()
    val addToPlaylist: () -> Unit = {
        val id = item?.mediaId?.toLongOrNull()
        if (id != null) {
            scope.launch { songs.getSongByMediaStoreId(id)?.let { backStack.add(PlaylistPickerRoute(song = it)) } }
        }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                item?.mediaMetadata?.title?.toString().orEmpty(),
                style = TextStyle(Color.White, 20.sp, FontWeight.SemiBold, lineHeight = 28.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CodaArtistLine(item?.mediaMetadata?.artist?.toString().orEmpty(), TextStyle(Color.White.copy(alpha = 0.62f), 20.sp, lineHeight = 28.sp))
        }
        if (!hidden) {
            CodaIconButton(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.coda_add_to_playlist), onClick = addToPlaylist)
            Spacer(Modifier.width(8.dp))
        }
        CodaIconButton(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            stringResource(R.string.favorite),
            tint = if (liked) Color(0xFFFF3B30) else Color.White,
            onClick = { player.toggleLikeCurrentSong() },
        )
        Spacer(Modifier.width(8.dp))
        Box {
            CodaIconButton(Icons.Filled.MoreHoriz, stringResource(R.string.coda_more)) { menu = true }
            DropdownMenu(menu, { menu = false }) {
                if (hidden) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.coda_add_to_playlist)) },
                        onClick = {
                            menu = false
                            addToPlaylist()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(if (hidden) R.string.coda_show_playlist else R.string.coda_hide_playlist)) },
                    onClick = {
                        menu = false
                        scope.launch { prefs.setInt(CodaHidePlaylistKey, if (hidden) 0 else 1) }
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.coda_lyrics_source)) },
                    onClick = {
                        menu = false
                        lyrics.openPanel()
                        backStack.add(LyricsSourceRoute)
                    },
                )
                if (!lyricsState.lyricsSuppressed) {
                    val offset = lyricsState.lyricsOffsetMs
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.coda_offset_sooner)) },
                        onClick = { lyrics.updateOffset(offset + 500) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.coda_offset_later)) },
                        onClick = { lyrics.updateOffset(offset - 500) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.coda_offset_reset, "%.1f".format(offset / 1000f))) },
                        onClick = { lyrics.updateOffset(0L) },
                    )
                }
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
    hidden: Boolean,
    below: Dp,
    onTouch: (down: Boolean, tapped: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val translated = !rememberCodaFlag(CodaNoTranslationKey)
    val romanized = !rememberCodaFlag(CodaNoRomanKey)
    val items = state.displayed?.items.orEmpty()
    val hasTranslation = remember(items) { items.any { it.hasTranslation() } }
    val hasRoman = remember(items) { items.any { it.hasRomanization() } }
    val lines = remember(translated, romanized) { { all: List<LyricItem> -> all.codaVariants(translated, romanized) } }
    val touch by rememberUpdatedState(onTouch)
    val away by animateFloatAsState(if (hidden) 1f else 0f, tween(240), label = "codaRoom")
    val under by rememberUpdatedState(below)
    MaterialTheme(colorScheme = darkColorScheme(primary = Color.White, onPrimary = Color.Black)) {
        CompositionLocalProvider(LocalContentColor provides Color.White, LocalEmbeddedLyrics provides true) {
            Box(modifier) {
                if (page == CodaPage.Lyrics) {
                    LyricsPanel(
                        // Watches the finger without taking the touch from the lyrics.
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val edge = size.height - under.toPx() * (1f - away)
                                    if (away < 0.999f) {
                                        drawRect(
                                            Brush.verticalGradient(
                                                listOf(Color.Black, Color.Transparent),
                                                startY = edge - 56.dp.toPx(),
                                                endY = edge,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                }.pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    touch(true, false)
                                    var moved = false
                                    var pressed = true
                                    try {
                                        while (pressed) {
                                            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                                            moved = moved ||
                                                changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }
                                            pressed = changes.any { it.pressed }
                                        }
                                    } finally {
                                        touch(false, !pressed && !moved)
                                    }
                                }
                            },
                        displayMode = LyricsDisplayMode.Compact,
                        toolbar = false,
                        lines = lines,
                    )
                    run {
                        Column(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 24.dp, bottom = below + 8.dp)
                                .codaLeave(hidden, 64.dp, showDelay = 0, hideDelay = 100),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val plate = Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape)
                            if (hasRoman) {
                                CodaIconButton(Icons.Rounded.Abc, stringResource(R.string.coda_romanization), plate, lit = romanized) {
                                    scope.launch { prefs.setInt(CodaNoRomanKey, if (romanized) 1 else 0) }
                                }
                            }
                            if (hasTranslation) {
                                CodaIconButton(Icons.Rounded.Translate, stringResource(R.string.coda_translation), plate, lit = translated) {
                                    scope.launch { prefs.setInt(CodaNoTranslationKey, if (translated) 1 else 0) }
                                }
                            }
                        }
                    }
                } else {
                    CurrPlaylistPage(
                        onNavigateBack = onBack,
                        navigationIcon = Icons.Rounded.KeyboardArrowDown,
                        navigationContentDescription = stringResource(R.string.coda_back),
                        chromeColor = Color.Black,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.fillMaxSize().padding(bottom = below),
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
    val format =
        when (val type = extras?.getString("mimeType").orEmpty().substringAfter('/').removePrefix("x-").uppercase()) {
            "MPEG" -> "MP3"
            "MP4", "MP4A-LATM" -> "M4A"
            else -> type
        }
    val rate = (extras?.getInt("bitRate") ?: 0) / 1000
    // M4A holds both kinds; at these rates it is the lossless one.
    val lossless = format in setOf("FLAC", "ALAC", "WAV", "AIFF", "APE") || (format == "M4A" && rate >= 500)
    val label =
        when {
            lossless && (extras?.getInt("sampleRate") ?: 0) > 48000 -> stringResource(R.string.coda_hi_res)
            lossless -> stringResource(R.string.coda_lossless)
            rate >= 192 -> stringResource(R.string.coda_high_quality)
            else -> null
        }
    val detail =
        listOfNotNull(format.ifEmpty { null }, if (rate > 0) "${rate}kbps" else null).joinToString(" · ")
    var showDetail by remember { mutableStateOf(false) }
    val tag = if (showDetail) detail else label ?: detail
    Box(Modifier.fillMaxWidth().height(22.dp)) {
        Text(codaTime(shown.toLong()), Modifier.align(Alignment.CenterStart), style = faint)
        if (tag.isNotEmpty()) {
            Row(
                Modifier
                    .align(Alignment.Center)
                    .height(21.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable { showDetail = !showDetail }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (lossless && !showDetail) {
                    Canvas(Modifier.padding(end = 4.dp).size(14.dp, 9.dp)) {
                        // Three slanting waves, as on Coda's tag.
                        repeat(3) { i ->
                            val x = i * size.width * 0.22f
                            val wave = Path()
                            wave.moveTo(x, size.height * 0.45f)
                            wave.cubicTo(x + size.width * 0.2f, -size.height * 0.3f, x + size.width * 0.3f, size.height * 1.3f, x + size.width * 0.55f, size.height * 0.6f)
                            drawPath(wave, Color.White.copy(alpha = 0.7f), style = Stroke(1.dp.toPx()))
                        }
                    }
                }
                Text(tag, style = faint.copy(fontSize = 11.sp, lineHeight = 14.sp), maxLines = 1)
            }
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
