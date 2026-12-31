// SPDX-License-Identifier: AGPL-3.0-or-later
// Cover motion follows Coda (NowPlayingView.swift, NowPlayingPortraitArtwork.swift).
package me.spica27.spicamusic.addons.player

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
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
import kotlin.math.roundToInt
import me.spica27.spicamusic.addons.artwork.LoopingVideo
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.mainscreen.continuousShape
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.LocalReducedMotion

/**
 * Coda style's one cover, for the mini player, the full player and the lyrics / queue header. It is
 * drawn above all of them and only moves between their places. An album's video lies over the still
 * picture and plays in the full player alone; anywhere else it stays on its current frame.
 */
@Composable
internal fun CodaCover(
    state: MochyPlayerState,
    barsShown: Boolean,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val lookup = rememberStemfyAlbum(item)
    val art = rememberStemfyArt(item, lookup)
    val video = lookup.album?.let { rememberArtistVideo(it.artworkTarget()) }?.toString()
    val has = item != null
    // The player leaves out its own covers while this one is there.
    DisposableEffect(has) {
        state.hasVideo = has
        onDispose { state.hasVideo = false }
    }
    if (!has) return

    val songPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val settled by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    val header = state.codaHeader
    val inPlayer = state.expanded && !header
    val videoPlays = inPlayer && settled && songPlaying && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val still = LocalReducedMotion.current || !state.expanded

    // Coda: shrinks to 74% without a bounce, grows back with a pop.
    val settle by animateFloatAsState(
        targetValue = if (songPlaying || header) 1f else 0.74f,
        animationSpec = if (still) snap() else spring(dampingRatio = 1f, stiffness = 171f),
        label = "codaRest",
    )
    val pop by rememberCodaPop(songPlaying, inPlayer && !LocalReducedMotion.current)
    val toHeader by animateFloatAsState(
        targetValue = if (header) 1f else 0f,
        animationSpec = if (still) snap() else spring(dampingRatio = 1f, stiffness = 439f),
        label = "codaHeader",
    )
    val lift by animateFloatAsState(if (songPlaying) 1f else 0f, tween(300), label = "codaShadow")

    val seen = !state.panelOpen && (state.visible || (barsShown && state.minis > 0))
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Where the big cover is heading: its own place, or the header's small one.
    val place = { lerp(state.coverRect, state.codaThumb, toHeader) }
    val coverAt = {
        val travel = state.pill.top
        val way = state.coverProgress(state.art.bottom - travel, place().bottom, travel, state.progress.value)
        lerp(way, state.progress.value.coerceIn(0f, 1f), toHeader)
    }
    val scale = { lerp(1f, lerp(settle * pop, 1f, toHeader), coverAt()) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        Box(
            Modifier
                .layout { measurable, _ ->
                    val rect =
                        if (!seen) {
                            Rect(0f, 0f, 1f, 1f)
                        } else {
                            val mini = state.art.translate(-origin)
                            if (state.coverRect.isEmpty) {
                                mini
                            } else {
                                // Set against the card's top, then carried down with it.
                                val travel = state.pill.top
                                val onCard = lerp(mini.translate(0f, -travel), place().translate(-origin), coverAt())
                                onCard.translate(0f, travel * (1f - state.progress.value.coerceIn(0f, 1f)))
                            }
                        }
                    val w = rect.width.roundToInt().coerceAtLeast(1)
                    val h = rect.height.roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(rect.left.roundToInt(), rect.top.roundToInt()) }
                }.codaSwipe(
                    enabled = inPlayer && settled,
                    onPrevious = { player.skipToPrevious() },
                    onNext = { player.skipToNext() },
                ).graphicsLayer {
                    scaleX = scale()
                    scaleY = scale()
                    alpha = if (!seen) 0f else lerp(1f, state.codaThumbAlpha, toHeader)
                    // No buffer, so the shadow is not cut off while fading.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }.drawBehind {
                    val strength = coverAt() * (1f - toHeader)
                    if (seen && strength > 0.01f) {
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                        paint.color = android.graphics.Color.BLACK
                        paint.setShadowLayer(
                            lerp(14f, 26f, lift).dp.toPx(),
                            0f,
                            lerp(8f, 15f, lift).dp.toPx(),
                            android.graphics.Color.argb((lerp(0.18f, 0.34f, lift) * strength * 255).roundToInt(), 0, 0, 0),
                        )
                        val corner = state.coverRadius / scale()
                        drawIntoCanvas {
                            it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, paint)
                        }
                    }
                }.graphicsLayer {
                    // Divided, as the scale shrinks the corner with the picture.
                    val corner = lerp(state.artRadius, state.coverRadius, coverAt()) / scale()
                    shape = continuousShape(corner.coerceAtLeast(0f).toDp())
                    clip = true
                }
                // It takes the touches of the place it covers: a tap opens, a pull moves the player.
                .then(
                    if (!seen) {
                        Modifier
                    } else if (header) {
                        // A tap on the small cover brings the big one back.
                        Modifier.clickable { state.codaBack() }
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
            StemfyArtImage(art, Modifier.fillMaxSize())
            if (video != null) LoopingVideo(uri = video, playing = videoPlays, modifier = Modifier.fillMaxSize())
        }
    }
}
