package me.spica27.spicamusic.addons.player

// Open / close motion and layout modelled on Mochy Music's Flagship player (GPL-3.0). See NOTICE.md.

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import kotlin.math.roundToInt

/** Places a child at [rect], measured while laying out so the morph doesn't recompose. */
private fun Modifier.at(rect: () -> Rect): Modifier =
    layout { measurable, _ ->
        val r = rect()
        val w = r.width.roundToInt().coerceAtLeast(0)
        val h = r.height.roundToInt().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(w, h) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
    }

/** A line of text that moves and shrinks from the mini player to the full player. */
private fun Modifier.textAt(
    position: () -> Offset,
    width: () -> Float,
    scale: () -> Float,
): Modifier =
    layout { measurable, _ ->
        val s = scale()
        val placeable = measurable.measure(Constraints(maxWidth = (width() / s).roundToInt().coerceAtLeast(0)))
        val p = position()
        layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(p.x.roundToInt(), p.y.roundToInt()) {
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }

/** The visible part of the sheet, growing from the pill to the whole screen. */
private class SheetShape(
    val pill: Rect,
    val radius: Float,
    val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Rounded(
            RoundRect(
                left = lerp(pill.left, 0f, progress),
                top = 0f,
                right = lerp(pill.right, size.width, progress),
                bottom = lerp(pill.height, size.height, progress),
                cornerRadius = CornerRadius(lerp(radius.coerceAtMost(pill.height / 2f), 0f, progress)),
            ),
        )
}

@Composable
internal fun MochyPlayerOverlay(state: MochyPlayerState) {
    if (!state.visible) return
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    LaunchedEffect(item == null) { if (item == null) state.close() }

    BackHandler(enabled = state.expanded) { state.close() }
    LightStatusIcons(state)

    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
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
                    tracker.addPosition(change.uptimeMillis, change.position)
                    travelled += amount
                    state.drag(amount)
                }
            },
    ) {
        val density = LocalDensity.current
        val d = density.density
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()

        val pill = state.pill.translate(-origin)

        // Mini player parts, relative to the pill's top left corner of the screen column.
        fun local(r: Rect) = r.translate(-origin).translate(0f, -pill.top)

        // Full player positions.
        val textTop = minOf(h * 0.58f, h - navBottom - 260f * d)
        val centerY = textTop + 142f * d
        val fullUnit = (maxWidth / 1172f).coerceIn(0.18.dp, 0.42.dp).value * d
        val touch = 76f * d

        fun button(centerX: Float) = Rect(centerX - touch / 2f, centerY - touch / 2f, centerX + touch / 2f, centerY + touch / 2f)

        val p = { state.progress.value }
        val showControls by remember { derivedStateOf { state.progress.value > 0.25f } }
        val colors = MaterialTheme.colorScheme

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = lerp(pill.top, 0f, p())
                    shape = SheetShape(pill, state.pillRadius, p())
                    clip = true
                }.background(colors.surfaceContainerHigh),
        ) {
            val artwork = item?.mediaMetadata?.artwork()
            // Blurred cover behind everything.
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = (p() * 2.5f).coerceIn(0f, 1f)
                    val s = 1.1f - 0.1f * p()
                    scaleX = s
                    scaleY = s
                },
            ) {
                AudioCover(artwork = artwork, modifier = Modifier.fillMaxSize().blur(60.dp))
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
            }

            // The cover grows out of the mini player and fades into the backdrop.
            val miniArt = local(state.art)
            AudioCover(
                artwork = artwork,
                modifier =
                    Modifier
                        .at { lerp(miniArt, Rect(0f, 0f, w, textTop + 12f * d), p()) }
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            shape =
                                androidx.compose.foundation.shape.RoundedCornerShape(
                                    lerp(state.artRadius, 0f, p()),
                                )
                            clip = true
                        }.drawWithContent {
                            drawContent()
                            val from = lerp(1f, 0.68f, p())
                            if (from < 0.999f) {
                                drawRect(
                                    Brush.verticalGradient(
                                        listOf(Color.Black, Color.Transparent),
                                        startY = size.height * from,
                                        endY = size.height,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        },
            )

            if (showControls) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((p() - 0.25f) / 0.6f).coerceIn(0f, 1f) }) {
                    FullControls(
                        state = state,
                        top = with(density) { statusTop.toDp() },
                        textTop = with(density) { textTop.toDp() },
                        volumeTop = with(density) { minOf(h - navBottom - 58f * d, centerY + 56f * d).toDp() },
                    )
                }
            }

            // Title and artist travel with the cover.
            val at = p()
            val textColor = lerp(colors.onSurface, Color.White, at)
            val subColor = lerp(colors.onSurfaceVariant, Color.White.copy(alpha = 0.75f), at)
            val miniTitle = local(state.title)
            val miniArtist = local(state.artist)
            val fullWidth = w - 140f * d
            Text(
                text = item?.mediaMetadata?.title?.toString().orEmpty(),
                color = textColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier.textAt(
                        position = { androidx.compose.ui.geometry.lerp(miniTitle.topLeft, Offset(24f * d, textTop), p()) },
                        width = { lerp(miniTitle.width, fullWidth, p()) },
                        scale = { lerp(state.titleSize / 24f, 1f, p()) },
                    ),
            )
            val hasMiniArtist = state.artist != Rect.Zero
            Text(
                text = item?.mediaMetadata?.artist?.toString().orEmpty(),
                color = subColor,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .graphicsLayer { alpha = if (hasMiniArtist) 1f else p() }
                        .textAt(
                            position = {
                                val start = if (hasMiniArtist) miniArtist.topLeft else miniTitle.bottomLeft
                                androidx.compose.ui.geometry.lerp(start, Offset(24f * d, textTop + 34f * d), p())
                            },
                            width = { lerp(miniTitle.width, fullWidth, p()) },
                            scale = { lerp((state.titleSize - 2f) / 16f, 1f, p()) },
                        ),
            )

            // Buttons travel from the mini player to the middle.
            val playing by player.isPlaying.collectAsStateWithLifecycle()
            val miniPlay = local(state.play)
            val hasMiniNext = state.next != Rect.Zero
            val miniNext = if (hasMiniNext) local(state.next) else miniPlay
            val playUnit = state.icon * d * 0.9f / 131.26f
            val skipUnit = state.icon * d * 1.5f / 157.32f
            MochyPlayButton(
                playing = playing,
                color = textColor,
                description = stringResource(R.string.mini_play),
                onClick = { player.togglePlayPause() },
                modifier = Modifier.at { lerp(miniPlay, button(w * 0.5f), p()) },
                unit = { lerp(playUnit, fullUnit, p()) },
            )
            MochySkipButton(
                backwards = false,
                color = textColor,
                description = stringResource(R.string.mini_skip),
                onClick = { player.skipToNext() },
                modifier =
                    Modifier
                        .graphicsLayer { alpha = if (hasMiniNext) 1f else p() }
                        .at { lerp(miniNext, button(w * 0.785f), p()) },
                unit = { lerp(skipUnit, fullUnit, p()) },
            )
            if (showControls) {
                MochySkipButton(
                    backwards = true,
                    color = Color.White,
                    description = stringResource(R.string.mochy_previous),
                    onClick = { player.skipToPrevious() },
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = ((p() - 0.6f) * 2.5f).coerceIn(0f, 1f) }
                            .at { button(w * 0.215f) },
                    unit = { fullUnit },
                )
            }
        }
    }
}

/** Parts that only exist on the full player: arrow, like, seek bar, volume. */
@Composable
private fun BoxScope.FullControls(
    state: MochyPlayerState,
    top: androidx.compose.ui.unit.Dp,
    textTop: androidx.compose.ui.unit.Dp,
    volumeTop: androidx.compose.ui.unit.Dp,
) {
    val player = LocalPlayerViewModel.current
    val liked by player.currentSongIsLike.collectAsStateWithLifecycle()
    val duration by player.currentDuration.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var position by remember { mutableLongStateOf(player.getCurrentPositionMs()) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var seekDrag by remember { mutableStateOf<Float?>(null) }
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            position = player.getCurrentPositionMs()
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(250)
        }
    }
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
        )

    IconButton(onClick = { state.close() }, modifier = Modifier.align(Alignment.TopCenter).padding(top = top)) {
        Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.mochy_close), tint = Color.White)
    }
    IconButton(
        onClick = { player.toggleLikeCurrentSong() },
        modifier = Modifier.align(Alignment.TopEnd).padding(top = textTop + 6.dp, end = 16.dp),
    ) {
        Icon(
            imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = stringResource(R.string.mochy_like),
            tint = Color.White,
        )
    }
    Column(Modifier.fillMaxWidth().padding(top = textTop + 58.dp, start = 24.dp, end = 24.dp)) {
        val total = duration.coerceAtLeast(1L).toFloat()
        val shown = (seekDrag ?: position.toFloat()).coerceIn(0f, total)
        Slider(
            value = shown,
            onValueChange = { seekDrag = it },
            onValueChangeFinished = {
                seekDrag?.let {
                    player.seekTo(it.toLong())
                    position = it.toLong()
                }
                seekDrag = null
            },
            valueRange = 0f..total,
            colors = sliderColors,
            modifier = Modifier.height(28.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val style = MaterialTheme.typography.labelSmall
            Text(time(shown.toLong()), color = Color.White.copy(alpha = 0.7f), style = style)
            Text(time(duration), color = Color.White.copy(alpha = 0.7f), style = style)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = volumeTop, start = 24.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.VolumeDown, null, tint = Color.White)
        Slider(
            value = volumeDrag ?: volume.toFloat(),
            onValueChange = {
                volumeDrag = it
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, it.roundToInt(), 0)
            },
            onValueChangeFinished = {
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                volumeDrag = null
            },
            valueRange = 0f..maxVolume.toFloat(),
            colors = sliderColors,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Color.White)
    }
}

private fun time(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** White status bar icons while the dark player covers the screen. */
@Composable
private fun LightStatusIcons(state: MochyPlayerState) {
    val view = LocalView.current
    val covering by remember { derivedStateOf { state.progress.value > 0.6f } }
    DisposableEffect(view, covering) {
        val apply = covering
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        if (apply) controller?.isAppearanceLightStatusBars = false
        onDispose { if (apply && before != null) controller?.isAppearanceLightStatusBars = before }
    }
}
