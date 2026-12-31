package me.spica27.spicamusic.addons.player

// Layout of STEMFY's redesigned player (GPL-3.0); the open and close motion is from the Mochy style player. See NOTICE.md.

import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.navigation.PlaylistPickerRoute
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.compose.ui.graphics.takeOrElse
import me.spica27.spicamusic.addons.amll.AmllRest
import me.spica27.spicamusic.addons.amll.LocalAmllRest
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import com.kyant.backdrop.Backdrop
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artworkflow.ArtworkFlowPlayerSlot
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.mainscreen.continuousShape
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.player.api.PlayMode
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.LyricsSourceRoute
import me.spica27.spicamusic.ui.navigation.SleepTimerRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsPanel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import me.spica27.spicamusic.ui.player.pages.CurrPlaylistPage
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.widget.LyricsDisplayMode
import org.koin.compose.viewmodel.koinActivityViewModel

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
    alpha: () -> Float = { 1f },
): Modifier =
    layout { measurable, _ ->
        val s = scale()
        val placeable = measurable.measure(Constraints(maxWidth = (width() / s).roundToInt().coerceAtLeast(0)))
        val p = position()
        layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(p.x.roundToInt(), p.y.roundToInt()) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = s
                scaleY = s
                this.alpha = alpha()
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }

@Composable
internal fun StemfyPlayerOverlay(
    state: MochyPlayerState,
    glassBackdrop: Backdrop? = null,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val shown = state.visible
    val duration = rememberPlayerDuration()
    val ride = rememberCoverRide()
    SideEffect {
        state.durationMs = duration
        state.ride = ride
    }
    // Built ahead once there is a song, and kept while hidden.
    val ready = rememberPreloadReady()
    if (!shown && (!ready || item == null)) return
    LaunchedEffect(item == null) { if (item == null) state.close() }
    var queue by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf(false) }
    LaunchedEffect(state.expanded) {
        if (!state.expanded) {
            queue = false
            lyrics = false
        }
    }
    // STEMFY's lyrics: after a rest without a touch, everything but the lines fades.
    var alone by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    // A page opened from a menu would be hidden under the player, so the player makes way.
    val route = LocalBackStack.current.lastScreenOrNull()
    val openedOn = remember(state.expanded) { route }
    LaunchedEffect(route) { if (state.expanded && route != openedOn) state.close() }

    // Added only on opening, so that they come before the back handlers of the pages behind.
    if (state.expanded) {
        BackHandler { state.close() }
        BackHandler(enabled = lyrics) { lyrics = false }
        BackHandler(enabled = queue) { queue = false }
    }
    if (shown) LightStatusIcons(state, enabled = true)

    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .placedWhen { state.visible }
            .onGloballyPositioned { origin = it.positionInRoot() },
    ) {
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
            val look = rememberStemfyLook()
            val metrics =
                (if (look.coda) ::codaMetrics else ::stemfyMetrics)(
                    w,
                    h,
                    WindowInsets.statusBars.getTop(density).toFloat(),
                    WindowInsets.navigationBars.getBottom(density).toFloat(),
                    d,
                )

            fun spOf(px: Float) = with(density) { px.toSp() }

            // Hidden, the mini player's moves (as the bars hide) are not followed.
            val anchors = if (shown) state.anchors() else Snapshot.withoutReadObservation { state.anchors() }
            val pill = anchors.pill.translate(-origin)

            // Mini player parts, relative to the pill's top.
            fun local(r: Rect) = r.translate(-origin).translate(0f, -pill.top)

            val reduced = LocalReducedMotion.current
            // Where the parts are on the way. With reduced motion nothing travels; the player dissolves.
            val p = { if (reduced) 1f else state.progress.value }
            val colors = MaterialTheme.colorScheme
            val baseStyle = MaterialTheme.typography.titleMedium
            val artistStyle = MaterialTheme.typography.bodyMedium
            val lookup = rememberStemfyAlbum(item)
            val cover = rememberStemfyArt(item, lookup)

            val screenCorner = rememberPlayerCornerPx()
            // The corners stay until the card has filled the screen, then melt away.
            val arrived by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
            LaunchedEffect(arrived) { if (!arrived) state.squared = false }
            val rounded =
                animateFloatAsState(
                    if (arrived) 0f else 1f,
                    tween(140),
                    label = "cardCorner",
                    finishedListener = { state.squared = it == 0f },
                )
            // The card's place, on the screen and inside the moving sheet.
            val cardInSheet = { playerCardRect(pill, w, h, p()) }
            val cardCorner = {
                playerCardCorner(state.pillRadius, pill.height, screenCorner, p(), rounded.value)
            }
            val sheetY = { lerp(pill.top, 0f, p()) }
            val glass = !reduced && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            if (glass && glassBackdrop != null) {
                // Under the sheet, and moved by layout, so that the glass knows where it is.
                PlayerCardGlass(
                    backdrop = glassBackdrop,
                    rect = { cardInSheet().translate(0f, sheetY()) },
                    corner = cardCorner,
                    // Gone by half way.
                    visible = { state.progress.value < 0.5f },
                    tint = state.barTint.takeOrElse { colors.surface },
                )
            }
            val solid = !glass || glassBackdrop == null

            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = sheetY()
                        alpha = if (reduced) state.progress.value.coerceIn(0f, 1f) else 1f
                        shape = PlayerSheetShape(pill, p(), cardCorner())
                        clip = true
                    }.then(
                        if (solid) {
                            Modifier.background(state.barColor.takeOrElse { colors.surfaceContainerHigh })
                        } else {
                            Modifier
                        },
                    ),
            ) {
                // A soft gradient from the cover behind everything.
                // ColorfulX (ColorfulXPlayerBackground) is off here until the animation is fixed.
                val flowOnScreen by remember(state) { derivedStateOf { state.progress.value > 0.01f } }
                ArtworkFlowPlayerSlot(
                    player = player,
                    visible = flowOnScreen,
                    // This player has white text, so "App" theme means dark here.
                    darkByDefault = true,
                    modifier =
                        Modifier.fillMaxSize().graphicsLayer {
                            alpha = playerGradientAlpha(p())
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                ) {
                    PlayerCoverGradient(
                        cover,
                        Modifier.fillMaxSize().graphicsLayer {
                            alpha = playerGradientAlpha(p())
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                    )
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
                val miniArt = local(anchors.art)
                val full = !look.coda && look.shape == StemfyCoverShape.FullWidth
                // Full width runs from the top down to the title; the other shapes keep the chosen size.
                val coverRect =
                    if (full) {
                        Rect(0f, 0f, w, maxOf(metrics.titleCenter - 30f * d, 0f))
                    } else if (look.coda) {
                        metrics.art
                    } else {
                        metrics.art.deflate(metrics.art.width * (100 - look.size) / 200f)
                    }
                val coverRadius =
                    when {
                        look.coda -> 12f * d
                        look.shape == StemfyCoverShape.Rounded -> 10f * d
                        else -> 0f
                    }
                // A paused cover draws back, as in STEMFY.
                val settle by animateFloatAsState(
                    targetValue = if (playing || full) 1f else 0.73f,
                    animationSpec =
                        if (LocalReducedMotion.current || !shown) snap() else spring(dampingRatio = 0.65f, stiffness = 260f),
                    label = "stemfyRest",
                )
                val rest = settle
                // An album's video is drawn by StemfyVideoCover, in this same place.
                SideEffect {
                    state.coverRect = coverRect.translate(origin)
                    state.coverRadius = coverRadius
                    state.coverRest = rest
                    state.coverFull = full
                }
                val open by animateFloatAsState(
                    targetValue = if (lyrics || queue) 1f else 0f,
                    animationSpec =
                        if (reduced || !state.expanded) snap() else spring(dampingRatio = 0.86f, stiffness = 320f),
                    label = "stemfyLyrics",
                )
                val gone by animateFloatAsState(
                    targetValue = if (alone) 1f else 0f,
                    animationSpec = tween(if (alone) 500 else 180),
                    label = "stemfyAlone",
                )
                val actualPlaying by player.isPlaying.collectAsStateWithLifecycle()
                LaunchedEffect(lyrics, look.hide, actualPlaying, held, touches, busy) {
                    if (!lyrics || look.hide == StemfyHide.Off || !actualPlaying) {
                        alone = false
                    } else if (!held && !busy && !alone) {
                        delay(4000)
                        alone = true
                    }
                }
                val thumbTop = metrics.grabberTop + 34f * d
                val thumb = Rect(metrics.side, thumbTop, metrics.side + 72f * d, thumbTop + 72f * d)
                val flies = !state.hasVideo && !full
                // What leaves with the controls: the thumbnail and title too, unless the title is kept.
                val rowGone = if (look.hide == StemfyHide.Everything) gone else 0f
                SideEffect { state.coverFade = 1f - open }
                // Read here, so that every change reaches the shared cover.
                val inHeader = lyrics || queue
                val thumbAlpha = 1f - rowGone
                SideEffect {
                    state.codaHeader = inHeader
                    state.codaThumb = thumb.translate(origin)
                    state.codaThumbAlpha = thumbAlpha
                    state.codaBack = {
                        lyrics = false
                        queue = false
                    }
                }
                if (!look.coda && !state.hasVideo) {
                    // How far the cover is on its way. With lyrics up it is already small.
                    val coverAt = {
                        lerp(state.coverProgress(miniArt.bottom, coverRect.bottom, pill.top, p()), p().coerceIn(0f, 1f), open)
                    }
                    // Where the cover is now.
                    val coverNow = {
                        val big = lerp(miniArt, coverRect, coverAt())
                        if (flies) lerp(big, thumb, open) else big
                    }
                    StemfyArtImage(
                        cover,
                        modifier =
                            Modifier
                                .zIndex(if (flies && open > 0f) 1f else 0f)
                                // Laid out once at full size, then only moved and scaled. Full width
                                // changes its proportions on the way, so it is still measured.
                                .at { if (full) coverNow() else coverRect }
                                .graphicsLayer {
                                    val move = if (flies) open else 0f
                                    var fit = 1f
                                    var dx = 0f
                                    var dy = 0f
                                    if (!full && coverRect.width > 0f) {
                                        val now = coverNow()
                                        fit = (now.width / coverRect.width).coerceAtLeast(0.01f)
                                        dx = now.center.x - coverRect.center.x
                                        dy += now.center.y - coverRect.center.y
                                    }
                                    translationX = dx
                                    translationY = dy
                                    val scale = fit * lerp(lerp(1f, rest, coverAt()), 1f, move)
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = if (flies) 1f - rowGone else 1f - open
                                    val corner = lerp(state.artRadius, coverRadius, coverAt())
                                    // Divided, as the scale shrinks the corner with the picture.
                                    val local = (lerp(corner, 8f * d, move).coerceAtLeast(0f) / fit).toDp()
                                    // The same smooth corner all the way, as the animated cover has.
                                    shape = continuousShape(local)
                                    shadowElevation = if (full) 0f else 16f * d * coverAt() * rest * (1f - rowGone)
                                    clip = true
                                    if (full) compositingStrategy = CompositingStrategy.Offscreen
                                }.drawWithContent {
                                    drawContent()
                                    // Full width fades into the background at its foot.
                                    if (full) {
                                        drawRect(
                                            Brush.verticalGradient(
                                                0.65f to Color.Black,
                                                1f to Color.Black.copy(alpha = (1f - coverAt()).coerceIn(0f, 1f)),
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                },
                    )
                }
                if (!look.coda && !flies && open > 0f) {
                    StemfyArtImage(
                        cover,
                        modifier =
                            Modifier.zIndex(1f).at { thumb }.graphicsLayer {
                                alpha = open * (1f - rowGone)
                                shape = continuousShape((8f * d).toDp())
                                clip = true
                            },
                    )
                }

                val title = item?.mediaMetadata?.title?.toString().orEmpty()
                val artist = item?.mediaMetadata?.artist?.toString().orEmpty()

                // The mini player's words and buttons ride the sheet's top edge and are soon gone.
                if (!reduced) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            // Kept built, and taken off the screen once it has faded.
                            .placedWhen { state.progress.value < 0.7f }
                            .graphicsLayer {
                                alpha = 1f - playerSmooth(state.progress.value / 0.7f)
                                // Faded draw by draw: no screen-sized buffer on every frame.
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            },
                    ) {
                        if (solid) PlayerCardOutline(state, cardInSheet, cardCorner)
                        // The real mini player's own words and buttons, so their look never changes.
                        MiniPicture(state.titlePicture) { local(anchors.title).topLeft }
                        MiniPicture(state.playPicture) { local(anchors.play).topLeft }
                        if (anchors.next != Rect.Zero) {
                            MiniPicture(state.nextPicture) { local(anchors.next).topLeft }
                        }
                    }
                }

                // The player rides on the card's top edge and fades in.
                CompositionLocalProvider(LocalPlayerLive provides shown) {
                    Box(
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                held = true
                                var moved = false
                                try {
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if ((pointer.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                            moved = true
                                        }
                                        // Alone, a tap above or below where the lines were only wakes.
                                        val outside =
                                            down.position.y < metrics.grabberTop + 126f * d ||
                                                down.position.y > metrics.barCenter - 14f * d
                                        if (!pointer.pressed && !moved && alone && outside) {
                                            pointer.consume()
                                            alone = false
                                        }
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    held = false
                                    touches++
                                }
                            }
                        }.graphicsLayer {
                            // Full size from the start: it only rides up with the card and fades in.
                            alpha = (state.progress.value / 0.45f).coerceIn(0f, 1f)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                    ) {
                        val titleY = lerp(metrics.titleCenter, thumb.center.y, open)
                        val rowAlpha = 1f - rowGone
                        val restAlpha = 1f - gone
                        StemfyControls(
                            metrics = metrics,
                            titleY = titleY,
                            rowAlpha = rowAlpha,
                            restAlpha = restAlpha,
                            lyricsOpen = lyrics,
                            queueOpen = queue,
                            look = look,
                            accent = if (look.tint) rememberStemfyAccent(cover.bitmap) else Color.White,
                            // The small line fades with the move, back only as the lyrics are nearly gone.
                            lyricLine = !look.coda && look.lyricLine && open < 0.4f && !queue,
                            lyricAlpha = ((0.4f - open) / 0.4f).coerceIn(0f, 1f),
                            onBusy = { busy = it },
                            onLyrics = {
                                lyrics = !lyrics
                                queue = false
                            },
                            onQueue = {
                                queue = !queue
                                lyrics = false
                            },
                        )

                        val textPx = 20f * d * density.fontScale

                        fun lineStyle(weight: FontWeight) =
                            TextStyle(
                                fontSize = spOf(textPx),
                                lineHeight = spOf(textPx * 1.3f),
                                fontWeight = weight,
                                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                            )

                        // Starts to show only once the mini player's words are gone, so never both.
                        val textAlpha = { ((p() - 0.7f) / 0.25f).coerceIn(0f, 1f) * rowAlpha }
                        // Beside the thumbnail the two lines are smaller, as STEMFY's are.
                        val small = lerp(1f, 0.85f, open)
                        val textX = metrics.side + 83f * d * open
                        val textWidth = metrics.textWidth - 83f * d * open

                        Text(
                            text = title,
                            color = Color.White,
                            style = lineStyle(FontWeight.SemiBold).withRowFont(FontRole.SongTitle, baseStyle.fontFamily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier.textAt(
                                    { Offset(textX, titleY - textPx * 1.3f * small) },
                                    { textWidth },
                                    { small },
                                    textAlpha,
                                ),
                        )
                        if (look.coda) {
                            CodaArtists(
                                artists = artist,
                                color = Color.White.copy(alpha = 0.62f),
                                style = lineStyle(FontWeight.Normal).withRowFont(FontRole.SongArtist, artistStyle.fontFamily),
                                modifier = Modifier.textAt({ Offset(textX, titleY) }, { textWidth }, { small }, textAlpha),
                            )
                        } else {
                            Text(
                                text = artist,
                                color = Color.White.copy(alpha = 0.65f),
                                style = lineStyle(FontWeight.Normal).withRowFont(FontRole.SongArtist, artistStyle.fontFamily),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.textAt({ Offset(textX, titleY) }, { textWidth }, { small }, textAlpha),
                            )
                        }

                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = restAlpha }) {
                            // First, so that previous and next win where they are close.
                            if (!look.coda) StemfyModes(
                                metrics = metrics,
                                shuffle = look.shuffle,
                                repeat = look.repeat,
                                accent = if (look.tint) rememberStemfyAccent(cover.bitmap) else Color.White,
                            )
                            StemfyTransportButton(
                                glyph = StemfyGlyph.Previous,
                                color = Color.White,
                                description = stringResource(R.string.stemfy_previous),
                                onClick = { player.skipToPrevious() },
                                point = { (if (look.coda) 28f else 32f) * d },
                                coda = look.coda,
                                modifier = Modifier.at { metrics.button(w / 2f - metrics.reachFor(look.coda)) },
                            )
                            StemfyTransportButton(
                                glyph = if (playing) StemfyGlyph.Pause else StemfyGlyph.Play,
                                color = Color.White,
                                description = stringResource(R.string.mini_play),
                                onClick = {
                                    tapped = !playing
                                    player.togglePlayPause()
                                },
                                point = { (if (look.coda) 40f else 44f) * d },
                                coda = look.coda,
                                modifier = Modifier.at { metrics.button(w / 2f) },
                            )
                            StemfyTransportButton(
                                glyph = StemfyGlyph.Next,
                                color = Color.White,
                                description = stringResource(R.string.mini_skip),
                                onClick = { player.skipToNext() },
                                point = { (if (look.coda) 28f else 32f) * d },
                                coda = look.coda,
                                modifier = Modifier.at { metrics.button(w / 2f + metrics.reachFor(look.coda)) },
                            )
                        }

                        // A tap on the thumbnail brings the cover back.
                        if ((lyrics || queue) && rowGone == 0f) {
                            Box(
                                Modifier.at { thumb }.clickable(
                                    onClickLabel = stringResource(R.string.stemfy_back),
                                ) {
                                    lyrics = false
                                    queue = false
                                },
                            )
                        }

                        // Last, so that alone the lines lie over the faded controls and nothing under takes a touch.
                        val stage = Rect(0f, thumb.bottom + 20f * d, w, metrics.barCenter - 14f * d)
                        val aloneStage =
                            Rect(
                                0f,
                                if (look.hide == StemfyHide.Everything) metrics.grabberTop else stage.top,
                                w,
                                h - WindowInsets.navigationBars.getBottom(density) - 8f * d,
                            )
                        Box(Modifier.at { lerp(stage, aloneStage, gone) }) {
                            AnimatedVisibility(
                                visible = queue,
                                enter = fadeIn(tween(300, delayMillis = 120)),
                                exit = fadeOut(tween(160)),
                            ) {
                                StemfyQueue(onClose = { queue = false }, modifier = Modifier.fillMaxSize())
                            }
                            AnimatedVisibility(
                                visible = lyrics,
                                enter =
                                    fadeIn(tween(300, delayMillis = 120)) +
                                        scaleIn(tween(300, delayMillis = 120), initialScale = if (reduced) 1f else 0.96f),
                                exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = if (reduced) 1f else 0.96f),
                            ) {
                                // Add-on hook: AMLL lyrics stay in place while the controls hide.
                                CompositionLocalProvider(
                                    LocalAmllRest provides { AmllRest(stage.height, (aloneStage.top - stage.top) * gone) },
                                ) {
                                    StemfyLyrics(
                                        onScroll = { onward -> alone = onward && actualPlaying && look.hide != StemfyHide.Off },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

    }
}

/** The app's own queue, with all it can do, in the lyrics' place. */
@Composable
private fun StemfyQueue(
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val haze = rememberHazeState()
    Box(modifier.clipToBounds()) {
        MaterialTheme(
            colorScheme = darkColorScheme(primary = Color.White, onPrimary = Color.Black),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                CurrPlaylistPage(
                    onNavigateBack = onClose,
                    navigationIcon = Icons.Rounded.KeyboardArrowDown,
                    navigationContentDescription = stringResource(R.string.stemfy_back),
                    chromeColor = Color.Black,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier.fillMaxSize(),
                    hazeState = haze,
                )
            }
        }
    }
}

/** Shuffle and repeat. The app has one play mode, so turning one on turns the other off. */
@Composable
private fun StemfyModes(
    metrics: StemfyMetrics,
    shuffle: Boolean,
    repeat: Boolean,
    accent: Color,
) {
    val player = LocalPlayerViewModel.current
    val mode by player.playMode.collectAsStateWithLifecycle()
    val d = metrics.d

    fun place(centerX: Float) =
        Rect(centerX - 24f * d, metrics.controlCenter - 24f * d, centerX + 24f * d, metrics.controlCenter + 24f * d)

    @Composable
    fun Mode(
        centerX: Float,
        icon: ImageVector,
        label: String,
        on: Boolean,
        onClick: () -> Unit,
    ) {
        Box(
            Modifier.at { place(centerX) }.clip(CircleShape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            me.spica27.spicamusic.addons.icons.Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (on) accent else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
    if (shuffle) {
        Mode(metrics.side + 12f * d, Icons.Rounded.Shuffle, stringResource(R.string.stemfy_shuffle), mode == PlayMode.SHUFFLE) {
            player.setPlayMode(if (mode == PlayMode.SHUFFLE) PlayMode.LOOP else PlayMode.SHUFFLE)
        }
    }
    if (repeat) {
        val one = mode == PlayMode.LIST
        Mode(
            metrics.width - metrics.side - 12f * d,
            if (one) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            stringResource(R.string.stemfy_repeat),
            mode != PlayMode.SHUFFLE,
        ) {
            player.setPlayMode(if (mode == PlayMode.LOOP) PlayMode.LIST else PlayMode.LOOP)
        }
    }
}

/** Where the full player's parts are, in pixels. */
internal class StemfyMetrics(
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
    val extraActions: Float = 0f,
) {
    /** Room left of the heart and the menu. */
    val textWidth = width - 2f * side - 104f * d - extraActions

    /** Distance from play to the skip buttons. */
    val reach = minOf(106f * d, width * 0.28f)

    /** Coda keeps five equal places and uses the middle three. */
    fun reachFor(coda: Boolean) = if (coda) (width - 2f * side) / 5f else reach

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
    titleY: Float,
    rowAlpha: Float,
    restAlpha: Float,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    look: StemfyLook,
    accent: Color,
    lyricLine: Boolean,
    lyricAlpha: Float,
    onBusy: (Boolean) -> Unit,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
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
    // The heart changes on the tap, and the library's word is waited for.
    var tappedLike by remember(item?.mediaId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(tappedLike) {
        if (tappedLike != null) {
            delay(1500)
            tappedLike = null
        }
    }
    LaunchedEffect(liked) { if (tappedLike == liked) tappedLike = null }
    val heart = tappedLike ?: liked
    val haptic = LocalHapticFeedback.current
    val songs = koinInject<ISongRepository>()
    val scope = rememberCoroutineScope()
    val mode by player.playMode.collectAsStateWithLifecycle()
    val live = LocalPlayerLive.current
    // Menus are windows of their own, so they are shut when the player is.
    LaunchedEffect(live) {
        if (!live) {
            menu = false
            customize = false
        }
    }
    if (customize) StemfyCustomizeSheet(onDismiss = { customize = false })
    LaunchedEffect(menu, customize) { onBusy(menu || customize) }
    LaunchedEffect(live) {
        do {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(200)
        } while (live)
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
        icon: StemfyIconKind,
        description: String,
        size: Int = 24,
        tint: Color = Color.White,
        onClick: () -> Unit,
    ) {
        Box(
            Modifier
                .at { row(centerX - 24f * d, centerX + 24f * d, centerY, 48f) }
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            StemfyIcon(icon, description, Modifier.size(size.dp), tint)
        }
    }

    // The grabber, the heart and the menu: the top row, which "Keep the title" leaves up.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = rowAlpha }) {
        // Grabber.
        Box(
            Modifier
                .at { Rect(width / 2f - 30f * d, metrics.grabberTop, width / 2f + 30f * d, metrics.grabberTop + 4f * d) }
                .background(Color.White.copy(alpha = 0.4f), CircleShape),
        )

        // Favorite and menu, at the end of the title row.
        val like = {
            tappedLike = !heart
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            player.toggleLikeCurrentSong()
        }
        if (look.coda) {
            CodaButton(
                right - 60f * d,
                titleY,
                if (heart) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                stringResource(R.string.favorite),
                d,
                tint = if (heart) Color(0xFFFF3B30) else Color.White,
                onClick = like,
            )
            CodaButton(
                right - 106f * d,
                titleY,
                Icons.AutoMirrored.Rounded.PlaylistAdd,
                stringResource(R.string.coda_add_to_playlist),
                d,
            ) {
                val id = item?.mediaId?.toLongOrNull()
                if (id != null) {
                    scope.launch {
                        songs.getSongByMediaStoreId(id)?.let { backStack.add(PlaylistPickerRoute(song = it)) }
                    }
                }
            }
        } else {
            GlyphButton(
                centerX = right - 68f * d,
                centerY = titleY,
                icon = if (heart) StemfyIconKind.Added else StemfyIconKind.Add,
                description = stringResource(R.string.favorite),
                tint = if (heart) accent else Color.White,
                onClick = like,
            )
        }
        GlyphButton(
            centerX = right - 18f * d,
            centerY = titleY,
            icon = StemfyIconKind.More,
            description = stringResource(R.string.stemfy_more),
            onClick = { menu = true },
        )
        Box(Modifier.at { row(right - 48f * d, right, titleY, 48f) }) {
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
    }

    Box(Modifier.fillMaxSize().graphicsLayer { alpha = restAlpha }) {
        if (lyricLine && live) {
            StemfyLyricLine(
                Modifier.at { row(side, right, metrics.lyricCenter, 28f) }.graphicsLayer { alpha = lyricAlpha },
            )
        }

        StemfySeek(metrics, quality = look.quality, chorus = look.chorus, coda = look.coda)

        if (look.volume) {
            // Volume.
            val faint = Color.White.copy(alpha = 0.6f)
            StemfyIcon(
                StemfyIconKind.VolumeLow,
                null,
                Modifier.at { row(side, side + 18f * d, metrics.volumeCenter, 18f) },
                faint,
            )
            StemfyIcon(
                StemfyIconKind.VolumeHigh,
                null,
                Modifier.at { row(right - 18f * d, right, metrics.volumeCenter, 18f) },
                faint,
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
                coda = look.coda,
            )
        }

        // Lyrics, sleep timer, queue. Coda style has the play mode before them.
        fun slot(i: Int) = side + (width - 2f * side) * (2 * i + 1) / 8f
        val lyricsX = if (look.coda) slot(1) else width * 0.2f
        val sleepX = if (look.coda) slot(2) else width * 0.5f
        val queueX = if (look.coda) slot(3) else width * 0.8f
        if (lyricsOpen || queueOpen) {
            val lit = if (lyricsOpen) lyricsX else queueX
            Box(
                Modifier
                    .at { row(lit - 22f * d, lit + 22f * d, metrics.footerCenter, 44f) }
                    .background(Color.White.copy(alpha = 0.18f), CircleShape),
            )
        }
        if (look.coda) {
            val on = mode != PlayMode.LOOP
            if (on) {
                Box(
                    Modifier
                        .at { row(slot(0) - 20f * d, slot(0) + 20f * d, metrics.footerCenter, 36f) }
                        .background(Color.White.copy(alpha = 0.14f), continuousShape(8.dp)),
                )
            }
            CodaButton(slot(0), metrics.footerCenter, codaModeIcon(mode), stringResource(R.string.coda_play_mode), d) {
                player.setPlayMode(
                    when (mode) {
                        PlayMode.LOOP -> PlayMode.LIST
                        PlayMode.LIST -> PlayMode.SHUFFLE
                        else -> PlayMode.LOOP
                    },
                )
            }
        }
        GlyphButton(lyricsX, metrics.footerCenter, StemfyIconKind.Lyrics, stringResource(R.string.stemfy_lyrics), onClick = onLyrics)
        GlyphButton(sleepX, metrics.footerCenter, StemfyIconKind.Sleep, stringResource(R.string.settings_sleep_timer)) {
            backStack.add(SleepTimerRoute)
        }
        GlyphButton(queueX, metrics.footerCenter, StemfyIconKind.Queue, stringResource(R.string.stemfy_queue)) {
            onQueue()
        }
    }
}

/** A title row or footer button. Its icon follows the Icons add-on. */
@Composable
private fun CodaButton(
    centerX: Float,
    centerY: Float,
    icon: ImageVector,
    description: String,
    d: Float,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .at { Rect(centerX - 23f * d, centerY - 24f * d, centerX + 23f * d, centerY + 24f * d) }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        me.spica27.spicamusic.addons.icons.Icon(icon, description, Modifier.size(24.dp), tint)
    }
}

/** The app's lyrics, always light on the player's background. [onScroll] tells which way a finger went. */
@Composable
private fun StemfyLyrics(
    onScroll: (onward: Boolean) -> Unit,
    modifier: Modifier,
) {
    val scrolled by rememberUpdatedState(onScroll)
    val watch =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source == NestedScrollSource.UserInput && abs(available.y) > 2f) scrolled(available.y < 0f)
                    return Offset.Zero
                }
            }
        }
    Box(modifier.clipToBounds().nestedScroll(watch)) {
        MaterialTheme(
            colorScheme = darkColorScheme(primary = Color.White),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalEmbeddedLyrics provides true) {
                LyricsPanel(modifier = Modifier.fillMaxSize(), displayMode = LyricsDisplayMode.Compact)
            }
        }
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
private fun StemfySeek(
    metrics: StemfyMetrics,
    quality: Boolean,
    chorus: Boolean,
    coda: Boolean,
) {
    val lyricsViewModel: LyricsViewModel = koinActivityViewModel()
    val lyricsState by lyricsViewModel.uiState.collectAsStateWithLifecycle()
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val duration by player.currentDuration.collectAsStateWithLifecycle()
    var position by remember { mutableLongStateOf(player.getCurrentPositionMs()) }
    var seekDrag by remember { mutableStateOf<Float?>(null) }
    val live = LocalPlayerLive.current
    LaunchedEffect(item?.mediaId, live) {
        do {
            position = player.getCurrentPositionMs()
            delay(200)
        } while (live)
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
        coda = coda,
        marks =
            remember(chorus, lyricsState.displayed, lyricsState.lyricsOffsetMs, duration) {
                val shownLyrics = lyricsState.displayed
                if (chorus && shownLyrics?.isSynced == true) {
                    chorusRanges(shownLyrics.items, lyricsState.lyricsOffsetMs, duration)
                } else {
                    emptyList()
                }
            },
    )

    val faint = Color.White.copy(alpha = 0.6f)
    Box(Modifier.at { row(side, right, metrics.timeCenter, 22f) }) {
        Text(time(shown.toLong()), fontSize = 12.sp, color = faint, modifier = Modifier.align(Alignment.CenterStart))
        val info = songInfo(item)
        if (quality && info.isNotEmpty()) {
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
