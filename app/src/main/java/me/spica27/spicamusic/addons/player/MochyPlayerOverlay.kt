package me.spica27.spicamusic.addons.player

// Open / close motion and layout modelled on Mochy Music's Flagship player (GPL-3.0). See NOTICE.md.

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.audio_seekbar.GlowParticleSeekBar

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
    val layout = rememberPlayerLayout()
    var editing by remember { mutableStateOf(false) }

    BackHandler(enabled = state.expanded) { state.close() }
    BackHandler(enabled = editing) { editing = false }
    LightStatusIcons(state)

    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // Nothing behind the player gets touches.
            .pointerInput(Unit) { detectTapGestures {} }
            .pointerInput(state, editing) {
                // No pull-to-close while the settings are open.
                if (editing) return@pointerInput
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

        // One unit of the approved 392 x 871 layout, in pixels.
        val u = minOf(w / 392f, h / 871f)
        val ox = (w - 392f * u) / 2f

        fun x(units: Float) = ox + units * u

        fun dpOf(px: Float) = with(density) { px.toDp() }

        fun spOf(px: Float) = with(density) { px.toSp() }

        val side = layout[PlayerOpt.Side]
        val artSide = minOf(layout[PlayerOpt.ArtSize], 392f - 2f * side) * u
        val artTop = layout[PlayerOpt.ArtY] * u
        val fullArt = Rect((w - artSide) / 2f, artTop, (w + artSide) / 2f, artTop + artSide)
        val artRadius = layout[PlayerOpt.ArtRadius] * u

        val titlePx = layout[PlayerOpt.TitleSize] * u
        val artistPx = layout[PlayerOpt.ArtistSize] * u
        val titleTop = layout[PlayerOpt.TitleY] * u
        val artistTop = titleTop + titlePx * 1.3f + layout[PlayerOpt.TitleGap] * u
        val textWidth = (392f - 2f * side - 2f * layout[PlayerOpt.ButtonSize] - 24f) * u

        val controlY = layout[PlayerOpt.ControlY] * u
        val playSize = layout[PlayerOpt.PlaySize] * u
        val skipSize = layout[PlayerOpt.SkipSize] * u

        fun button(
            centerX: Float,
            size: Float,
        ): Rect {
            val half = maxOf(size, 76f * u) / 2f
            return Rect(centerX - half, controlY - half, centerX + half, controlY + half)
        }

        val pill = state.pill.translate(-origin)

        // Mini player parts, relative to the pill's top.
        fun local(r: Rect) = r.translate(-origin).translate(0f, -pill.top)

        val p = { state.progress.value }
        val showControls by remember { derivedStateOf { state.progress.value > 0.25f } }
        val colors = MaterialTheme.colorScheme
        // The cover follows the tap; the background and colours wait for the animation to end.
        val shownArt = rememberCalm(item?.mediaMetadata?.artwork())
        val settled = rememberSettled(item)
        val coverColor = rememberCoverColor(settled?.mediaMetadata?.artworkUri, colors.primary)
        val neighbors by player.neighborItems.collectAsStateWithLifecycle()
        val ahead = rememberSettled(neighbors)
        ahead.forEach { key(it.mediaId) { PreloadCoverColor(it.mediaMetadata.artworkUri, colors.primary) } }
        val accent = lerp(coverColor, Color.White, 0.6f)

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // While editing, the whole player shrinks into the space above the settings.
                    if (editing) {
                        scaleX = 0.54f
                        scaleY = 0.54f
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = lerp(pill.top, 0f, p())
                        shape = SheetShape(pill, state.pillRadius, p())
                        clip = true
                    }.background(colors.surfaceContainerHigh),
            ) {
                // Blurred cover behind everything.
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = (p() * 2.5f).coerceIn(0f, 1f)
                        val scale = 1.1f - 0.1f * p()
                        scaleX = scale
                        scaleY = scale
                    },
                ) {
                    AudioCover(artwork = settled?.mediaMetadata?.artwork(), modifier = Modifier.fillMaxSize().blur(60.dp))
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                }

                // Invisible: loads the previous and next covers at the size they will be shown.
                ahead.forEach { next ->
                    key(next.mediaId) {
                        AudioCover(
                            artwork = next.mediaMetadata.artwork(),
                            modifier = Modifier.at { fullArt }.graphicsLayer { alpha = 0f },
                        )
                    }
                }

                // The cover grows out of the mini player. It is always laid out at full size,
                // so the picture is loaded sharp, and only scaled down for the mini player.
                val miniArt = local(state.art)

                fun artScale() = (lerp(miniArt, fullArt, p()).width / fullArt.width.coerceAtLeast(1f)).coerceAtLeast(0.01f)
                AudioCover(
                    artwork = shownArt,
                    modifier =
                        Modifier
                            .at { fullArt }
                            .graphicsLayer {
                                val now = lerp(miniArt, fullArt, p())
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = artScale()
                                scaleY = artScale()
                                translationX = now.left - fullArt.left
                                translationY = now.top - fullArt.top
                                shape = RoundedCornerShape(lerp(state.artRadius, artRadius, p()) / artScale())
                                clip = true
                            }.drawWithContent {
                                drawContent()
                                // Outline on top of the picture, so the picture keeps its size.
                                val line = layout[PlayerOpt.ArtLine] * u * p() / artScale()
                                if (line > 0f) {
                                    val radius =
                                        (lerp(state.artRadius, artRadius, p()) / artScale() - line / 2f).coerceAtLeast(0f)
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = layout[PlayerOpt.ArtLineAlpha] / 100f),
                                        topLeft = Offset(line / 2f, line / 2f),
                                        size = Size(size.width - line, size.height - line),
                                        cornerRadius = CornerRadius(radius),
                                        style = Stroke(line),
                                    )
                                }
                            },
                )

                if (showControls) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((p() - 0.25f) / 0.6f).coerceIn(0f, 1f) }) {
                        FullControls(layout = layout, u = u, ox = ox, accent = accent, onEdit = { editing = true })
                    }
                }

                // Title and artist travel with the cover.
                val at = p()
                val textColor = lerp(colors.onSurface, Color.White, at)
                val subColor = lerp(colors.onSurfaceVariant, Color.White, at)
                val miniTitle = local(state.title)
                val miniArtist = local(state.artist)
                val miniTitlePx = state.titleSize * d * density.fontScale
                val miniArtistPx = (state.titleSize - 2f) * d * density.fontScale

                fun lineStyle(
                    px: Float,
                    weight: FontWeight,
                ) = TextStyle(
                        fontSize = spOf(px),
                        lineHeight = spOf(px * 1.3f),
                        fontWeight = weight,
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                    )

                Text(
                    text = item?.mediaMetadata?.title?.toString().orEmpty(),
                    color = textColor,
                    style = lineStyle(titlePx, FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier.textAt(
                            position = { androidx.compose.ui.geometry.lerp(miniTitle.topLeft, Offset(x(side), titleTop), p()) },
                            width = { lerp(miniTitle.width, textWidth, p()) },
                            scale = { lerp(miniTitlePx / titlePx, 1f, p()) },
                        ),
                )
                val hasMiniArtist = state.artist != Rect.Zero
                Text(
                    text = item?.mediaMetadata?.artist?.toString().orEmpty(),
                    color = subColor,
                    style = lineStyle(artistPx, FontWeight.Normal),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = if (hasMiniArtist) 1f else p() }
                            .textAt(
                                position = {
                                    val start = if (hasMiniArtist) miniArtist.topLeft else miniTitle.bottomLeft
                                    androidx.compose.ui.geometry.lerp(start, Offset(x(side), artistTop), p())
                                },
                                width = { lerp(miniTitle.width, textWidth, p()) },
                                scale = { lerp(miniArtistPx / artistPx, 1f, p()) },
                            ),
                )

                // Buttons travel from the mini player to their place.
                val playing by player.isPlaying.collectAsStateWithLifecycle()
                val miniPlay = local(state.play)
                val hasMiniNext = state.next != Rect.Zero
                val miniNext = if (hasMiniNext) local(state.next) else miniPlay
                val miniPlayUnit = state.icon * d * 0.9f / 131.26f
                val miniSkipUnit = state.icon * d * 1.5f / 157.32f
                MochyPlayButton(
                    playing = playing,
                    color = textColor,
                    description = stringResource(R.string.mini_play),
                    onClick = { player.togglePlayPause() },
                    modifier = Modifier.at { lerp(miniPlay, button(x(196f), playSize), p()) },
                    unit = { lerp(miniPlayUnit, playSize / 131.26f, p()) },
                )
                MochySkipButton(
                    backwards = false,
                    color = textColor,
                    description = stringResource(R.string.mini_skip),
                    onClick = { player.skipToNext() },
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = if (hasMiniNext) 1f else p() }
                            .at { lerp(miniNext, button(x(338f - side), skipSize), p()) },
                    unit = { lerp(miniSkipUnit, skipSize / 157.32f, p()) },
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
                                .at { button(x(54f + side), skipSize) },
                        unit = { skipSize / 157.32f },
                    )
                }
            }
        }

        if (editing) {
            PlayerLayoutPanel(
                layout = layout,
                onDone = { editing = false },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(dpOf(h * 0.46f)),
            )
        }
    }
}

/** Places a line of text so that its baseline is at [baseline] pixels. */
private fun Modifier.baselineAt(
    left: Float,
    width: Float,
    baseline: Float,
): Modifier =
    layout { measurable, _ ->
        val w = width.roundToInt().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints(minWidth = w, maxWidth = w))
        val first = placeable[FirstBaseline]
        layout(placeable.width, placeable.height) {
            placeable.place(left.roundToInt(), (baseline - first).roundToInt())
        }
    }

/** Parts that only exist on the full player: like, menu, lyric, bars, time. */
@Composable
private fun FullControls(
    layout: PlayerLayout,
    u: Float,
    ox: Float,
    accent: Color,
    onEdit: () -> Unit,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val liked by player.currentSongIsLike.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    fun x(units: Float) = ox + units * u

    fun dpOf(px: Float) = with(density) { px.toDp() }

    val side = layout[PlayerOpt.Side]

    // Like and menu.
    val size = layout[PlayerOpt.ButtonSize] * u
    val radius = minOf(layout[PlayerOpt.ButtonRadius] * u, size / 2f)
    val top = layout[PlayerOpt.ButtonY] * u - size / 2f
    val right = x(392f - side)
    val iconSize = dpOf(layout[PlayerOpt.IconSize] * u)

    @Composable
    fun RoundButton(
        left: Float,
        icon: ImageVector,
        description: String,
        tint: Color,
        onClick: () -> Unit,
    ) {
        Box(
            Modifier
                .at { Rect(left, top, left + size, top + size) }
                .clip(RoundedCornerShape(dpOf(radius)))
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = tint, modifier = Modifier.requiredSize(iconSize))
        }
    }
    RoundButton(right - size, Icons.Default.MoreHoriz, stringResource(R.string.pl_edit), Color.White, onEdit)
    RoundButton(
        left = right - 2f * size - 8f * u,
        icon = Icons.Default.Star,
        description = stringResource(R.string.mochy_like),
        tint = if (liked) Color(0xFFFFEE4A) else Color.White,
        onClick = { player.toggleLikeCurrentSong() },
    )

    // Separate functions, so their timers don't rebuild the rest of the player.
    SeekSection(layout = layout, u = u, ox = ox, accent = accent)
    VolumeSection(layout = layout, u = u, ox = ox)
}

/** Lyric line, seek bar, times and song info. */
@Composable
private fun SeekSection(
    layout: PlayerLayout,
    u: Float,
    ox: Float,
    accent: Color,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val duration by player.currentDuration.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    var position by remember { mutableLongStateOf(player.getCurrentPositionMs()) }
    var seekDrag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            position = player.getCurrentPositionMs()
            delay(200)
        }
    }

    fun x(units: Float) = ox + units * u

    fun dpOf(px: Float) = with(density) { px.toDp() }

    val side = layout[PlayerOpt.Side]
    val contentWidth = (392f - 2f * side) * u

    // Lyric, seek bar, times and song info.
    val barY = layout[PlayerOpt.BarY] * u
    val half = layout[PlayerOpt.BarWeight] * u / 2f
    val pad = layout[PlayerOpt.BarPad] * u
    val textPx = layout[PlayerOpt.TextSize] * u
    val textStyle = TextStyle(fontSize = with(density) { textPx.toSp() }, fontWeight = FontWeight.Normal)
    val total = duration.coerceAtLeast(1L).toFloat()
    val shown = (seekDrag ?: position.toFloat()).coerceIn(0f, total)

    LyricLine(
        style = textStyle.copy(fontSize = with(density) { (layout[PlayerOpt.LyricSize] * u).toSp() }),
        modifier = Modifier.baselineAt(x(side), contentWidth, barY - half - pad),
    )
    GlowParticleSeekBar(
        progress = shown / total,
        onProgressChange = { seekDrag = it * total },
        onProgressChangeFinished = {
            seekDrag?.let {
                player.seekTo(it.toLong())
                position = it.toLong()
            }
            seekDrag = null
        },
        glowColor = accent,
        trackColor = Color.White.copy(alpha = 0.2f),
        barWeight = dpOf(half * 2f),
        modifier = Modifier.at { Rect(x(side), barY - 32f * u, x(side) + contentWidth, barY + 32f * u) },
    )
    // Digits are about 0.72 of the text size tall.
    val timeBaseline = barY + half + pad + textPx * 0.72f
    Text(time(shown.toLong()), style = textStyle, color = Color.White, modifier = Modifier.baselineAt(x(side), contentWidth, timeBaseline))
    Text(
        text = songInfo(item),
        style = textStyle,
        color = Color.White.copy(alpha = 0.75f),
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.baselineAt(x(side), contentWidth, timeBaseline),
    )
    Text(
        text = time(duration),
        style = textStyle,
        color = Color.White,
        textAlign = TextAlign.End,
        modifier = Modifier.baselineAt(x(side), contentWidth, timeBaseline),
    )
}

@Composable
private fun LyricLine(
    style: TextStyle,
    modifier: Modifier,
) {
    Text(
        text = rememberActiveLyric(),
        style = style,
        color = Color.White.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun VolumeSection(
    layout: PlayerLayout,
    u: Float,
    ox: Float,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(200)
        }
    }

    fun x(units: Float) = ox + units * u

    fun dpOf(px: Float) = with(density) { px.toDp() }

    val side = layout[PlayerOpt.Side]
    val right = x(392f - side)

    // Volume, the same bar without glow and particles.
    val volumeY = layout[PlayerOpt.VolumeY] * u
    val volumeSize = 22f * u
    Icon(
        Icons.AutoMirrored.Filled.VolumeDown,
        null,
        tint = Color.White,
        modifier = Modifier.at { Rect(x(side), volumeY - volumeSize / 2f, x(side) + volumeSize, volumeY + volumeSize / 2f) },
    )
    Icon(
        Icons.AutoMirrored.Filled.VolumeUp,
        null,
        tint = Color.White,
        modifier = Modifier.at { Rect(right - volumeSize, volumeY - volumeSize / 2f, right, volumeY + volumeSize / 2f) },
    )
    GlowParticleSeekBar(
        progress = (volumeDrag ?: volume.toFloat()) / maxVolume,
        onProgressChange = {
            volumeDrag = it * maxVolume
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVolume).roundToInt(), 0)
        },
        onProgressChangeFinished = {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            volumeDrag = null
        },
        animationsEnabled = false,
        effects = false,
        glowColor = Color.White,
        trackColor = Color.White.copy(alpha = 0.2f),
        barWeight = dpOf(layout[PlayerOpt.VolumeWeight] * u),
        modifier = Modifier.at { Rect(x(side + 35f), volumeY - 32f * u, x(392f - side - 35f), volumeY + 32f * u) },
    )
}

/** Like "MP3 · 320kbps". */
private fun songInfo(item: MediaItem?): String {
    val extras = item?.mediaMetadata?.extras
    val mime = extras?.getString("mimeType").orEmpty().substringAfter('/').lowercase()
    val format =
        when (mime) {
            "mpeg" -> "MP3"
            "mp4", "mp4a-latm" -> "M4A"
            else -> mime.removePrefix("x-").uppercase()
        }
    val rate = (extras?.getInt("bitRate") ?: 0) / 1000
    return listOfNotNull(format.ifEmpty { null }, if (rate > 0) "${rate}kbps" else null).joinToString(" · ")
}

private fun time(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}".padStart(5, '0')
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
