// SPDX-License-Identifier: AGPL-3.0-or-later
// Cover motion follows Coda (NowPlayingView.swift, NowPlayingPortraitArtwork.swift).
package me.spica27.spicamusic.addons.player

import com.kyant.backdrop.backdrops.LayerBackdrop
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.artwork.LoopingVideo
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.widget.AudioCover
import org.koin.compose.koinInject

/** Where the player wants the cover, in its own card's pixels. */
@Stable
internal class CodaStage {
    var big by mutableStateOf(Rect.Zero)
    var thumb by mutableStateOf(Rect.Zero)
    var header by mutableStateOf(false)

    /** The singer header shows the small cover as a circle. */
    var circle by mutableStateOf(false)

    /** The player's background, as the title bubble's glass sees it. */
    var titleGlass: LayerBackdrop? = null
    var back: () -> Unit = {}

    /** Full mode: where the title row starts, below which the cover takes no touches. */
    var touchBottom by mutableFloatStateOf(0f)

    /** Where the cover is now, for the layer that takes its touches. */
    var rect: () -> Rect by mutableStateOf({ Rect.Zero })
    val swipe = Animatable(0f)
}

/**
 * The one cover of Coda style: mini player, player and the lyrics / queue header. It is laid out
 * once at full size and only moved and scaled, so an album's video is never measured on the way.
 */
@Composable
internal fun CodaCover(
    state: MochyPlayerState,
    stage: CodaStage,
    barsShown: Boolean,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    if (item == null) return

    val songs = koinInject<ISongRepository>()
    val albums = koinInject<IAlbumRepository>()
    val album by produceState<Album?>(null, item?.mediaId) {
        val albumId =
            item?.mediaId?.toLongOrNull()?.let { withContext(Dispatchers.IO) { songs.getSongByMediaStoreId(it)?.albumId } }
        if (albumId == null) {
            value = null
        } else {
            albums.getAlbumFlow(albumId).collect { value = it }
        }
    }
    val tall = rememberCoda(CodaCoverMode) == 1
    val animated = rememberCoda(CodaCoverAnimation) == 1
    val video = if (animated) album?.let { rememberArtistVideo(it.artworkTarget()) }?.toString() else null
    val artwork = album?.artwork() ?: item?.mediaMetadata?.artwork()

    val playing by player.isPlaying.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val settled by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    val header = stage.header
    val inPlayer = state.expanded && !header
    val reduced = LocalReducedMotion.current
    val still = reduced || !state.expanded

    // The tall cover fills the top edge to edge: it never shrinks and has no corners.
    val pausedSize = if (tall) 1f else rememberCoda(CodaPausedCover) / 100f
    val bigRadius = if (tall) 0 else rememberCoda(CodaCoverRadius)
    val smallRadius = rememberCoda(CodaHeaderRadius)
    // Coda: paused, it shrinks without a bounce. Playing, it grows back with a pop. At 100% it
    // stays as it is both ways.
    val rest by animateFloatAsState(
        if (playing || header) 1f else pausedSize,
        if (still) snap() else spring(dampingRatio = 1f, stiffness = 171f),
        label = "codaRest",
    )
    val pop = remember { Animatable(1f) }
    LaunchedEffect(playing, inPlayer, reduced, pausedSize) {
        if (playing && inPlayer && !reduced && pausedSize < 1f) {
            pop.animateTo(1.055f, tween(170, easing = LinearOutSlowInEasing))
            pop.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 224f))
        } else {
            pop.snapTo(1f)
        }
    }
    // The same spring whether it goes to the header or comes back.
    val toHeader by animateFloatAsState(
        if (header) 1f else 0f,
        if (still) snap() else spring(dampingRatio = 1f, stiffness = 439f, visibilityThreshold = 0.0005f),
        label = "codaHeader",
    )
    val lift by animateFloatAsState(if (playing) 1f else 0f, tween(300), label = "codaLift")

    val swipe = stage.swipe
    val seen = state.visible || (barsShown && state.minis > 0)
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Stemfy's ride: where the cover is on its way between the mini player and the player.
    val coverAt = {
        val p = state.progress.value.coerceIn(0f, 1f)
        val travel = state.anchors().pill.top
        val way = state.coverProgress(state.art.bottom - travel, lerp(stage.big, stage.thumb, toHeader).bottom, travel, p)
        lerp(way, p, toHeader)
    }
    val rect = {
        val p = state.progress.value.coerceIn(0f, 1f)
        val mini = state.art.translate(-origin)
        if (stage.big.isEmpty) {
            mini
        } else {
            val top = state.anchors().pill.top
            val full = lerp(stage.big, stage.thumb, toHeader)
            val at = coverAt()
            val on = lerp(mini.translate(0f, -top), full, at).translate(0f, top * (1f - p))
            val scale = lerp(1f, lerp(rest * pop.value, 1f, toHeader), at)
            on.deflate(on.width * (1f - scale) / 2f)
        }
    }

    SideEffect { stage.rect = rect }

    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        Box(
            Modifier
                .layout { measurable, room ->
                    // Full size from the very first frame, even in the mini player: a picture is
                    // read at the size it is first laid out at, and would stay that coarse. It is
                    // always square; the tall cover shows a 3:4 window of a larger square.
                    val normal = minOf(room.maxWidth, room.maxHeight) - 48.dp.roundToPx()
                    val px = (if (tall) room.maxWidth * 4 / 3 else normal).coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(px, px))
                    layout(room.maxWidth, room.maxHeight) { placeable.place(0, 0) }
                }.graphicsLayer {
                    val now = rect()
                    // This block can run before the layer has a size: never let it be zero.
                    val side = size.width.coerceAtLeast(1f)
                    val fit = (now.height / side).coerceAtLeast(0.01f)
                    val p = state.progress.value.coerceIn(0f, 1f)
                    val fullness = if (tall) p * (1f - toHeader) else 0f
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = fit
                    scaleY = fit
                    // Out of sight it is kept, off the screen, so the video can go on later.
                    translationX = if (seen) now.center.x - side * fit / 2f + swipe.value else -side * 4f
                    translationY = now.top
                    alpha = if (seen) 1f else 0f
                    val small = if (stage.circle) now.height / 2f else smallRadius.dp.toPx()
                    val radius = lerp(lerp(state.artRadius, bigRadius.dp.toPx(), p), small, toHeader * p)
                    shape = CodaWindow((now.width / fit).coerceIn(1f, side), radius / fit)
                    clip = true
                    // The fade at the foot needs a buffer of its own.
                    compositingStrategy =
                        if (fullness > 0.01f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    shadowElevation =
                        if (tall) 0f else lerp(8.dp.toPx(), 24.dp.toPx(), lift) * p * (1f - toHeader)
                }.drawWithContent {
                    drawContent()
                    val p = state.progress.value.coerceIn(0f, 1f)
                    val fullness = if (tall) p * (1f - toHeader) else 0f
                    if (fullness > 0.01f) {
                        // A little shade for the status bar, and Coda's long fade behind the title.
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.28f * fullness),
                                0.16f to Color.Transparent,
                            ),
                        )
                        drawRect(
                            Brush.verticalGradient(
                                0.58f to Color.Black,
                                0.97f to Color.Black.copy(alpha = 1f - fullness),
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        ) {
            key(tall) {
            // Add-ons ▸ Thumbnails ▸ Cover Album chooses a saved size, as for the other player.
            AudioCover(artwork, Modifier.fillMaxSize(), thumb = ThumbGroup.CoverAlbum, backdrop = false)
            if (video != null) {
                LoopingVideo(
                    uri = video,
                    playing = playing && inPlayer && settled && lifecycle.isAtLeast(Lifecycle.State.RESUMED),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }
        }
    }
}

/** The part of the square picture that is seen: [width] from its middle, corners rounded. */
private data class CodaWindow(
    val width: Float,
    val radius: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val left = (size.width - width) / 2f
        return Outline.Rounded(RoundRect(left, 0f, left + width, size.height, CornerRadius(radius)))
    }
}

/** The cover's taps, drags and swipes, on a layer above the player so that they reach it. */
@Composable
internal fun CodaCoverTouch(
    state: MochyPlayerState,
    stage: CodaStage,
    barsShown: Boolean,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    if (item == null) return
    val tall = rememberCoda(CodaCoverMode) == 1
    val header = stage.header
    val inPlayer = state.expanded && !header
    val swipe = stage.swipe
    val scope = rememberCoroutineScope()
    val seen = state.visible || (barsShown && state.minis > 0)
    if (!seen) return

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .layout { measurable, room ->
                    val now = stage.rect()
                    val left = now.left.coerceAtLeast(0f)
                    var bottom = now.bottom
                    if (tall && !header && state.progress.value >= 0.99f && stage.touchBottom > 0f) {
                        bottom = minOf(bottom, stage.touchBottom)
                    }
                    val w = (minOf(now.right, room.maxWidth.toFloat()) - left).roundToInt().coerceAtLeast(0)
                    val h = (bottom - now.top).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(room.maxWidth, room.maxHeight) {
                        placeable.place(left.roundToInt(), now.top.roundToInt())
                    }
                }.pointerInput(state, header) {
                    detectTapGestures {
                        if (header) {
                            stage.back()
                        } else if (!state.expanded) {
                            state.open()
                        }
                    }
                }.pointerInput(state, header) {
                    if (header) return@pointerInput
                    val tracker = VelocityTracker()
                    var travelled = 0f
                    var wasOpen = false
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
                        tracker.addPosition(change.uptimeMillis, Offset(0f, travelled))
                        state.drag(amount)
                    }
                }.pointerInput(inPlayer) {
                    // Swipe left for the next song, right for the previous one.
                    if (!inPlayer) return@pointerInput
                    var drag = 0f

                    fun back() {
                        scope.launch { swipe.animateTo(0f, tween(220, easing = FastOutSlowInEasing)) }
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragCancel = { back() },
                        onDragEnd = {
                            if (abs(drag) < size.width * 0.25f) {
                                back()
                            } else {
                                val way = if (drag < 0f) -1f else 1f
                                scope.launch {
                                    swipe.animateTo(way * size.width * 1.2f, tween(160))
                                    if (way < 0f) player.skipToNext() else player.skipToPrevious()
                                    swipe.snapTo(-way * size.width * 0.5f)
                                    swipe.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                                }
                            }
                        },
                    ) { change, amount ->
                        change.consume()
                        drag += amount
                        scope.launch { swipe.snapTo(drag) }
                    }
                },
        )
    }
}
