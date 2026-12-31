package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import me.spica27.spicamusic.addons.artwork.LoopingVideo
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.mainscreen.continuousShape
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel

/**
 * The album's animated cover: one video for the mini player and the big player. It is drawn above
 * both and moves between their cover places, so it is never made again and goes on from the frame it
 * stopped on. It plays only when the player is fully open and the song is playing.
 */
@Composable
internal fun StemfyVideoCover(
    state: MochyPlayerState,
    barsShown: Boolean,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val album = rememberStemfyAlbum(item).album
    val video = album?.let { rememberArtistVideo(it.artworkTarget()) }?.toString()
    val has = video != null && item != null
    // The player leaves its still cover out while this one is there.
    DisposableEffect(has) {
        state.hasVideo = has
        onDispose { state.hasVideo = false }
    }
    if (video == null || item == null) return

    val songPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val settled by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    val playing =
        state.expanded && !state.panelOpen && state.coverFade >= 1f && settled && songPlaying &&
            lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    // Out of sight it is kept, one pixel small and clear, so it can go on later.
    val seen = !state.panelOpen && state.coverFade > 0.01f && (state.visible || (barsShown && state.minis > 0))
    var origin by remember { mutableStateOf(Offset.Zero) }
    // The same way as the still cover, from where the bar's cover is to the big place.
    val coverAt = {
        val travel = state.pill.top
        state.coverProgress(state.art.bottom - travel, state.coverRect.bottom, travel, state.progress.value)
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        Box(
            Modifier
                .layout { measurable, _ ->
                    val rect =
                        if (!seen) {
                            Rect(0f, 0f, 1f, 1f)
                        } else {
                            val mini = state.art.translate(-origin)
                            val big = state.coverRect
                            if (big.isEmpty) {
                                mini
                            } else {
                                // Set against the card's top, then carried down with it.
                                val travel = state.pill.top
                                val onCard = lerp(mini.translate(0f, -travel), big.translate(-origin), coverAt())
                                onCard.translate(0f, travel * (1f - state.progress.value.coerceIn(0f, 1f)))
                            }
                        }
                    val w = rect.width.roundToInt().coerceAtLeast(1)
                    val h = rect.height.roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(rect.left.roundToInt(), rect.top.roundToInt()) }
                }.graphicsLayer {
                    val p = coverAt()
                    translationY = state.bounce.value * density
                    val scale = lerp(1f, state.coverRest, p)
                    scaleX = scale
                    scaleY = scale
                    alpha = if (seen) state.coverFade else 0f
                    shape = continuousShape(lerp(state.artRadius, state.coverRadius, p).toDp())
                    clip = true
                    if (state.coverFull) compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    if (state.coverFull) {
                        val p = coverAt()
                        drawRect(
                            Brush.verticalGradient(0.65f to Color.Black, 1f to Color.Black.copy(alpha = 1f - p)),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                // It takes the touches of the place it covers: a tap opens, a pull moves the player.
                .then(
                    if (!seen || state.coverFade < 1f) {
                        Modifier
                    } else {
                        Modifier
                            .pointerInput(state) {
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
                                    // The cover moves under the finger, so its own positions would mislead.
                                    travelled += amount
                                    tracker.addPosition(change.uptimeMillis, Offset(0f, travelled))
                                    state.drag(amount)
                                }
                            }.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { if (!state.expanded) state.open() }
                    },
                ),
        ) {
            LoopingVideo(uri = video, playing = playing, modifier = Modifier.fillMaxSize())
        }
    }
}
