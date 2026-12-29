package me.spica27.spicamusic.addons.player

// Layout of STEMFY's redesigned player (GPL-3.0); the open and close motion is from the Mochy style player. See NOTICE.md.

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.ColorfulXPlayerBackground
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.mainscreen.continuousShape
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.LyricsSourceRoute
import me.spica27.spicamusic.ui.navigation.SleepTimerRoute
import me.spica27.spicamusic.ui.player.FullscreenLyricsSurface
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.pages.CurrPlaylistPage
import me.spica27.spicamusic.ui.theme.LocalReducedMotion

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
private class StemfySheetShape(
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
internal fun StemfyPlayerOverlay(state: MochyPlayerState) {
    if (!state.visible) return
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    LaunchedEffect(item == null) { if (item == null) state.close() }
    var panel by remember { mutableStateOf<StemfyPanel?>(null) }
    LaunchedEffect(state.expanded) { if (!state.expanded) panel = null }

    // A page opened from a menu would be hidden under the player, so the player makes way.
    val route = LocalBackStack.current.lastScreenOrNull()
    val openedOn = remember { route }
    LaunchedEffect(route) { if (route != openedOn) state.close() }

    BackHandler(enabled = state.expanded) { state.close() }
    BackHandler(enabled = state.expanded && panel != null) { panel = null }
    LightStatusIcons(state, enabled = panel == null)

    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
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
            val metrics =
                stemfyMetrics(
                    w = w,
                    h = h,
                    top = WindowInsets.statusBars.getTop(density).toFloat(),
                    bottom = WindowInsets.navigationBars.getBottom(density).toFloat(),
                    d = d,
                )

            fun spOf(px: Float) = with(density) { px.toSp() }

            val pill = state.pill.translate(-origin)

            // Mini player parts, relative to the pill's top.
            fun local(r: Rect) = r.translate(-origin).translate(0f, -pill.top)

            val p = { state.progress.value }
            val showControls by remember { derivedStateOf { state.progress.value > 0.25f } }
            val colors = MaterialTheme.colorScheme
            val lookup = rememberStemfyAlbum(item)
            val cover = rememberStemfyArt(item, lookup)
            val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
            val videoPlaying = state.expanded && panel == null && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
            // The cover video stands still while the player is on its way.
            val settled by remember { derivedStateOf { state.progress.value >= 0.999f } }

            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = lerp(pill.top, 0f, p())
                        shape = StemfySheetShape(pill, state.pillRadius, p())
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
                    StemfyArtImage(cover, Modifier.fillMaxSize().blur(60.dp))
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                    if (showControls) {
                        ColorfulXPlayerBackground(lookup.album, videoPlaying, Modifier.fillMaxSize())
                    }
                }

                // As STEMFY does: the glyph changes on the tap, and the player's word is waited for.
                val actual by player.isPlaying.collectAsStateWithLifecycle()
                var tapped by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(tapped) {
                    if (tapped != null) {
                        delay(1200)
                        tapped = null
                    }
                }
                LaunchedEffect(actual) { if (tapped == actual) tapped = null }
                val playing = tapped ?: actual
                // The cover grows out of the mini player.
                val miniArt = local(state.art)
                val look = rememberStemfyLook()
                val full = look.shape == StemfyCoverShape.FullWidth
                // Full width runs from the top down to the title; the other shapes keep the chosen size.
                val coverRect =
                    if (full) {
                        Rect(0f, 0f, w, maxOf(metrics.titleCenter - 30f * d, 0f))
                    } else {
                        metrics.art.deflate(metrics.art.width * (100 - look.size) / 200f)
                    }
                val coverRadius = if (look.shape == StemfyCoverShape.Rounded) 10f * d else 0f
                // A paused cover draws back, as in STEMFY.
                val rest by animateFloatAsState(
                    targetValue = if (playing || full) 1f else 0.73f,
                    animationSpec =
                        if (LocalReducedMotion.current) snap() else spring(dampingRatio = 0.65f, stiffness = 260f),
                    label = "stemfyRest",
                )
                StemfyCover(
                    art = cover,
                    album = lookup.album,
                    videoPlaying = videoPlaying && settled && playing,
                    modifier =
                        Modifier
                            .at { lerp(miniArt, coverRect, p()) }
                            .graphicsLayer {
                                val scale = lerp(1f, rest, p())
                                scaleX = scale
                                scaleY = scale
                                shape = continuousShape(lerp(state.artRadius, coverRadius, p()).toDp())
                                shadowElevation = if (full) 0f else 16f * d * p() * rest
                                clip = true
                                if (full) compositingStrategy = CompositingStrategy.Offscreen
                            }.drawWithContent {
                                drawContent()
                                // Full width fades into the background at its foot.
                                if (full) {
                                    drawRect(
                                        Brush.verticalGradient(
                                            0.65f to Color.Black,
                                            1f to Color.Black.copy(alpha = 1f - p()),
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                            },
                )

                if (showControls) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((p() - 0.25f) / 0.6f).coerceIn(0f, 1f) }) {
                        StemfyControls(metrics = metrics, onPanel = { panel = it })
                    }
                }

                // Title and artist travel with the cover.
                val at = p()
                val textColor = lerp(colors.onSurface, Color.White, at)
                val subColor = lerp(colors.onSurfaceVariant, Color.White.copy(alpha = 0.65f), at)
                val miniTitle = local(state.title)
                val miniArtist = local(state.artist)
                val miniTitlePx = state.titleSize * d * density.fontScale
                val miniArtistPx = (state.titleSize - 2f) * d * density.fontScale
                val textPx = 20f * d * density.fontScale
                val titleTop = metrics.titleCenter - textPx * 1.3f
                val artistTop = metrics.titleCenter

                fun lineStyle(weight: FontWeight) =
                    TextStyle(
                        fontSize = spOf(textPx),
                        lineHeight = spOf(textPx * 1.3f),
                        fontWeight = weight,
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                    )

                Text(
                    text = item?.mediaMetadata?.title?.toString().orEmpty(),
                    color = textColor,
                    style = lineStyle(FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier.textAt(
                            position = { androidx.compose.ui.geometry.lerp(miniTitle.topLeft, Offset(metrics.side, titleTop), p()) },
                            width = { lerp(miniTitle.width, metrics.textWidth, p()) },
                            scale = { lerp(miniTitlePx / textPx, 1f, p()) },
                        ),
                )
                val hasMiniArtist = state.artist != Rect.Zero
                Text(
                    text = item?.mediaMetadata?.artist?.toString().orEmpty(),
                    color = subColor,
                    style = lineStyle(FontWeight.Normal),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = if (hasMiniArtist) 1f else p() }
                            .textAt(
                                position = {
                                    val start = if (hasMiniArtist) miniArtist.topLeft else miniTitle.bottomLeft
                                    androidx.compose.ui.geometry.lerp(start, Offset(metrics.side, artistTop), p())
                                },
                                width = { lerp(miniTitle.width, metrics.textWidth, p()) },
                                scale = { lerp(miniArtistPx / textPx, 1f, p()) },
                            ),
                )

                // Buttons travel from the mini player to their place.
                val miniPlay = local(state.play)
                val hasMiniNext = state.next != Rect.Zero
                val miniNext = if (hasMiniNext) local(state.next) else miniPlay
                val miniPlayPoint = state.icon * d
                val miniSkipPoint = state.icon * d * state.nextScale
                StemfyTransportButton(
                    glyph = if (playing) StemfyGlyph.Pause else StemfyGlyph.Play,
                    color = textColor,
                    description = stringResource(R.string.mini_play),
                    onClick = {
                        tapped = !playing
                        player.togglePlayPause()
                    },
                    point = { lerp(miniPlayPoint, 44f * d, p()) },
                    modifier = Modifier.at { lerp(miniPlay, metrics.button(w / 2f), p()) },
                )
                StemfyTransportButton(
                    glyph = StemfyGlyph.Next,
                    color = textColor,
                    description = stringResource(R.string.mini_skip),
                    onClick = { player.skipToNext() },
                    point = { lerp(miniSkipPoint, 32f * d, p()) },
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = if (hasMiniNext) 1f else p() }
                            .at { lerp(miniNext, metrics.button(w / 2f + metrics.reach), p()) },
                )
                if (showControls) {
                    StemfyTransportButton(
                        glyph = StemfyGlyph.Previous,
                        color = Color.White,
                        description = stringResource(R.string.stemfy_previous),
                        onClick = { player.skipToPrevious() },
                        point = { 32f * d },
                        modifier =
                            Modifier
                                .graphicsLayer { alpha = ((p() - 0.6f) * 2.5f).coerceIn(0f, 1f) }
                                .at { metrics.button(w / 2f - metrics.reach) },
                    )
                }
            }
        }

        // Lyrics and queue are the app's own screens, over the player.
        if (state.expanded) {
            panel?.let { StemfyPanelScreen(it, onBack = { panel = null }) }
        }
    }
}

internal enum class StemfyPanel { Lyrics, Queue }

@Composable
private fun StemfyPanelScreen(
    panel: StemfyPanel,
    onBack: () -> Unit,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val playing by player.isPlaying.collectAsStateWithLifecycle()
    val haze = rememberHazeState()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (panel) {
            StemfyPanel.Lyrics ->
                FullscreenLyricsSurface(
                    title = item?.mediaMetadata?.title?.toString().orEmpty(),
                    artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
                    artwork = item?.mediaMetadata?.artwork(),
                    hazeState = haze,
                    isPlaying = playing,
                    onBack = onBack,
                    onPlayPauseClick = { player.togglePlayPause() },
                    onPreviousClick = { player.skipToPrevious() },
                    onNextClick = { player.skipToNext() },
                    modifier = Modifier.fillMaxSize(),
                )
            StemfyPanel.Queue ->
                CurrPlaylistPage(
                    onNavigateBack = onBack,
                    navigationIcon = Icons.Rounded.KeyboardArrowDown,
                    navigationContentDescription = stringResource(R.string.stemfy_back),
                    chromeColor = MaterialTheme.colorScheme.surface,
                    contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Vertical),
                    modifier = Modifier.fillMaxSize(),
                    hazeState = haze,
                )
        }
    }
}

/** Where the full player's parts are, in pixels. */
private class StemfyMetrics(
    val d: Float,
    val side: Float,
    val art: Rect,
    val grabberTop: Float,
    val titleCenter: Float,
    val lyricCenter: Float,
    val barCenter: Float,
    val timeCenter: Float,
    val controlCenter: Float,
    val volumeCenter: Float,
    val footerCenter: Float,
    val width: Float,
) {
    /** Room left of the heart and the menu. */
    val textWidth = width - 2f * side - 104f * d

    /** Distance from play to the skip buttons. */
    val reach = minOf(106f * d, width * 0.28f)

    fun button(centerX: Float): Rect {
        val half = 38f * d
        return Rect(centerX - half, controlCenter - half, centerX + half, controlCenter + half)
    }
}

/** Stacked from the bottom up, as STEMFY's player is. The cover takes what is left. */
private fun stemfyMetrics(
    w: Float,
    h: Float,
    top: Float,
    bottom: Float,
    d: Float,
): StemfyMetrics {
    // Short screens close the gaps up.
    val s = (h / (800f * d)).coerceIn(0.75f, 1f) * d
    val side = 24f * d
    val footer = h - bottom - 34f * s
    val volume = footer - 54f * s
    val control = volume - 68f * s
    val time = control - 62f * s
    val bar = time - 22f * s
    val lyric = bar - 30f * s
    val title = lyric - 50f * s
    val grabber = top + 8f * d
    val areaTop = grabber + 28f * s
    val areaBottom = title - 40f * s
    val size = minOf(w - 2f * side, areaBottom - areaTop).coerceAtLeast(0f)
    val artTop = areaTop + (areaBottom - areaTop - size) / 2f
    return StemfyMetrics(
        d = d,
        side = side,
        art = Rect((w - size) / 2f, artTop, (w + size) / 2f, artTop + size),
        grabberTop = grabber,
        titleCenter = title,
        lyricCenter = lyric,
        barCenter = bar,
        timeCenter = time,
        controlCenter = control,
        volumeCenter = volume,
        footerCenter = footer,
        width = w,
    )
}

/** Parts that only exist on the full player. */
@Composable
private fun StemfyControls(
    metrics: StemfyMetrics,
    onPanel: (StemfyPanel) -> Unit,
) {
    val player = LocalPlayerViewModel.current
    val backStack = LocalBackStack.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val liked by player.currentSongIsLike.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    var menu by remember { mutableStateOf(false) }
    var customize by remember { mutableStateOf(false) }
    if (customize) StemfyCustomizeSheet(onDismiss = { customize = false })
    LaunchedEffect(Unit) {
        while (true) {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(200)
        }
    }

    val d = metrics.d
    val side = metrics.side
    val width = metrics.width
    val right = width - side

    fun row(
        left: Float,
        end: Float,
        center: Float,
        height: Float,
    ) = Rect(left, center - height * d / 2f, end, center + height * d / 2f)

    @Composable
    fun GlyphButton(
        centerX: Float,
        centerY: Float,
        icon: ImageVector,
        description: String,
        size: Int = 24,
        onClick: () -> Unit,
    ) {
        Box(
            Modifier
                .at { row(centerX - 24f * d, centerX + 24f * d, centerY, 48f) }
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = Color.White, modifier = Modifier.size(size.dp))
        }
    }

    // Grabber.
    Box(
        Modifier
            .at { Rect(width / 2f - 30f * d, metrics.grabberTop, width / 2f + 30f * d, metrics.grabberTop + 4f * d) }
            .background(Color.White.copy(alpha = 0.4f), CircleShape),
    )

    // Favorite and menu, at the end of the title row.
    GlyphButton(
        centerX = right - 68f * d,
        centerY = metrics.titleCenter,
        icon = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        description = stringResource(R.string.favorite),
        onClick = { player.toggleLikeCurrentSong() },
    )
    GlyphButton(
        centerX = right - 18f * d,
        centerY = metrics.titleCenter,
        icon = Icons.Default.MoreHoriz,
        description = stringResource(R.string.stemfy_more),
        onClick = { menu = true },
    )
    Box(Modifier.at { row(right - 48f * d, right, metrics.titleCenter, 48f) }) {
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.stemfy_customize)) },
                onClick = {
                    menu = false
                    customize = true
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_sleep_timer)) },
                onClick = {
                    menu = false
                    backStack.add(SleepTimerRoute)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.stemfy_lyrics_source)) },
                onClick = {
                    menu = false
                    backStack.add(LyricsSourceRoute)
                },
            )
        }
    }

    StemfyLyricLine(Modifier.at { row(side, right, metrics.lyricCenter, 28f) })

    StemfySeek(metrics)

    // Volume.
    val faint = Color.White.copy(alpha = 0.6f)
    Icon(
        Icons.AutoMirrored.Filled.VolumeDown,
        null,
        tint = faint,
        modifier = Modifier.at { row(side, side + 18f * d, metrics.volumeCenter, 18f) },
    )
    Icon(
        Icons.AutoMirrored.Filled.VolumeUp,
        null,
        tint = faint,
        modifier = Modifier.at { row(right - 18f * d, right, metrics.volumeCenter, 18f) },
    )
    StemfyBar(
        value = (volumeDrag ?: volume.toFloat()) / maxVolume,
        description = stringResource(R.string.stemfy_volume),
        onChange = {
            volumeDrag = it * maxVolume
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVolume).roundToInt(), 0)
        },
        onFinished = {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            volumeDrag = null
        },
        modifier = Modifier.at { row(side + 30f * d, right - 30f * d, metrics.volumeCenter, 32f) },
    )

    // Lyrics, sleep timer, queue.
    GlyphButton(width * 0.2f, metrics.footerCenter, Icons.Rounded.FormatQuote, stringResource(R.string.stemfy_lyrics)) {
        onPanel(StemfyPanel.Lyrics)
    }
    GlyphButton(width * 0.5f, metrics.footerCenter, Icons.Default.Schedule, stringResource(R.string.settings_sleep_timer)) {
        backStack.add(SleepTimerRoute)
    }
    GlyphButton(width * 0.8f, metrics.footerCenter, Icons.AutoMirrored.Filled.PlaylistPlay, stringResource(R.string.stemfy_queue), 28) {
        onPanel(StemfyPanel.Queue)
    }
}

@Composable
private fun StemfyLyricLine(modifier: Modifier) {
    Text(
        text = rememberActiveLyric(),
        fontSize = 15.sp,
        color = Color.White.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.wrapContentHeight(),
    )
}

/** The progress bar and what is under it. */
@Composable
private fun StemfySeek(metrics: StemfyMetrics) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val duration by player.currentDuration.collectAsStateWithLifecycle()
    var position by remember { mutableLongStateOf(player.getCurrentPositionMs()) }
    var seekDrag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(item?.mediaId) {
        while (true) {
            position = player.getCurrentPositionMs()
            delay(200)
        }
    }
    val d = metrics.d
    val side = metrics.side
    val right = metrics.width - side

    fun row(
        left: Float,
        end: Float,
        center: Float,
        height: Float,
    ) = Rect(left, center - height * d / 2f, end, center + height * d / 2f)

    val total = duration.coerceAtLeast(1L).toFloat()
    val shown = (seekDrag ?: position.toFloat()).coerceIn(0f, total)
    StemfyBar(
        value = shown / total,
        description = stringResource(R.string.stemfy_position),
        onChange = { seekDrag = it * total },
        onFinished = {
            seekDrag?.let {
                player.seekTo(it.toLong())
                position = it.toLong()
            }
            seekDrag = null
        },
        modifier = Modifier.at { row(side, right, metrics.barCenter, 32f) },
    )

    val faint = Color.White.copy(alpha = 0.6f)
    Box(Modifier.at { row(side, right, metrics.timeCenter, 22f) }) {
        Text(time(shown.toLong()), fontSize = 12.sp, color = faint, modifier = Modifier.align(Alignment.CenterStart))
        val info = songInfo(item)
        if (info.isNotEmpty()) {
            Text(
                text = info,
                fontSize = 11.sp,
                color = faint,
                maxLines = 1,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .background(Color.White.copy(alpha = 0.12f), continuousShape(5.dp))
                        .padding(horizontal = 6.dp),
            )
        }
        Text(
            "-" + time((duration - shown.toLong()).coerceAtLeast(0L)),
            fontSize = 12.sp,
            color = faint,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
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
private fun LightStatusIcons(
    state: MochyPlayerState,
    enabled: Boolean,
) {
    val view = LocalView.current
    val covering by remember { derivedStateOf { state.progress.value > 0.6f } }
    DisposableEffect(view, covering, enabled) {
        val apply = covering && enabled
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        if (apply) controller?.isAppearanceLightStatusBars = false
        onDispose { if (apply && before != null) controller?.isAppearanceLightStatusBars = before }
    }
}
