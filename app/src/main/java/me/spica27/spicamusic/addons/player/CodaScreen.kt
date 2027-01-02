// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout and behaviour follow Coda, written in Compose.
package me.spica27.spicamusic.addons.player

import me.spica27.spicamusic.addons.colorfulx.ColorfulXPlayerSlot
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.takeOrElse
import android.os.Build
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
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
import androidx.compose.runtime.movableContentOf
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
import me.spica27.spicamusic.addons.amll.LocalAmllBlendedOutside
import me.spica27.spicamusic.addons.amll.amllBlend
import me.spica27.spicamusic.addons.amll.rememberCodaAmllBlend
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

/**
 * Stemfy's open and close: the card grows out of the mini player's pill, whose words and buttons
 * fade on it while the player's own background comes in. The cover lies above this layer.
 */
@Composable
internal fun CodaBackground(
    state: MochyPlayerState,
    glassBackdrop: LayerBackdrop?,
    titleSource: LayerBackdrop? = null,
) {
    if (!state.visible) return
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val artwork = item?.mediaMetadata?.artwork()
    val reduced = LocalReducedMotion.current
    val p = { if (reduced) 1f else state.progress.value }
    val colors = MaterialTheme.colorScheme
    val screenCorner = rememberPlayerCornerPx()
    // The corners stay until the card has filled the screen, then melt away.
    val arrived by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    LaunchedEffect(arrived) { if (!arrived) state.squared = false }
    val rounded =
        animateFloatAsState(
            if (arrived) 0f else 1f,
            tween(140),
            label = "codaCorner",
            finishedListener = { state.squared = it == 0f },
        )
    val glass = !reduced && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val anchors = state.anchors()
        val pill = anchors.pill

        // Mini player parts, relative to the pill's top.
        fun local(r: Rect) = r.translate(0f, -pill.top)

        val cardInSheet = { playerCardRect(pill, w, h, p()) }
        val cardCorner = { playerCardCorner(state.pillRadius, pill.height, screenCorner, p(), rounded.value) }
        val sheetY = { lerp(pill.top, 0f, p()) }
        if (glass && glassBackdrop != null) {
            PlayerCardGlass(
                backdrop = glassBackdrop,
                rect = { cardInSheet().translate(0f, sheetY()) },
                corner = cardCorner,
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
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = playerGradientAlpha(p())
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }.then(
                        if (titleSource != null && glass && rememberCodaFlag(CodaTitleGlassKey)) {
                            Modifier.layerBackdrop(titleSource)
                        } else {
                            Modifier
                        },
                    ).background(Color(0xFF141416)),
            ) {
                val onScreen by remember(state) { derivedStateOf { state.progress.value > 0.01f } }
                ArtworkFlowPlayerSlot(player = player, visible = true, darkByDefault = true, modifier = Modifier.fillMaxSize()) {
                    ColorfulXPlayerSlot(player = player, onScreen = onScreen, modifier = Modifier.fillMaxSize()) {
                        AudioCover(artwork, Modifier.fillMaxSize().blur(64.dp))
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
                    }
                }
            }
            if (!reduced) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .placedWhen { state.progress.value < 0.7f }
                        .graphicsLayer {
                            alpha = 1f - playerSmooth(state.progress.value / 0.7f)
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
        }
    }
}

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
    val arrived by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    val reduced = LocalReducedMotion.current
    val screenCorner = rememberPlayerCornerPx()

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

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val pill = state.anchors().pill
                val progress = if (reduced) 1f else state.progress.value
                translationY = lerp(pill.top, 0f, progress)
                alpha = (state.progress.value / 0.45f).coerceIn(0f, 1f)
                val corner =
                    playerCardCorner(state.pillRadius, pill.height, screenCorner, progress, if (arrived) 0f else 1f)
                shape = PlayerSheetShape(pill, progress, corner)
                clip = true
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }.onGloballyPositioned { card = it }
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
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val sidePadding = rememberCoda(CodaSidePadding).dp
                val titleSize = rememberCoda(CodaTitleSize)
                val artistSize = rememberCoda(CodaArtistSize)
                // Both lines at 1.4 of their size, never lower than the buttons beside them.
                val textHeight = with(LocalDensity.current) { ((titleSize + artistSize) * 1.4f).sp.toDp() }
                val rowHeight = maxOf(60.dp, textHeight)
                val headerCover = rememberCoda(CodaHeaderCover).dp
                val headerMove = rememberCoda(CodaHeaderMove).dp
                val headerTitle = rememberCoda(CodaHeaderTitleSize)
                val headerArtist = rememberCoda(CodaHeaderArtistSize)
                val headerText = with(LocalDensity.current) { ((headerTitle + headerArtist) * 1.4f).sp.toDp() }
                val headerHeight = maxOf(headerCover, headerText, 44.dp)
                // The header keeps its last look while it fades out.
                var lyricsHeader by remember { mutableStateOf(true) }
                SideEffect { if (page != CodaPage.Cover) lyricsHeader = page == CodaPage.Lyrics }
                val singerHeader = rememberCodaFlag(CodaSingersKey) && lyricsHeader
                val singers = if (singerHeader) rememberCodaSingers() else emptyList()
                val fab = remember { CodaFab() }
                val titleGlass =
                    stage.titleGlass?.takeIf {
                        singerHeader && rememberCodaFlag(CodaTitleGlassKey) &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    }
                SideEffect { fab.glass = titleGlass }
                // One menu button for both headers, so its open sheet survives the switch.
                val headerMore =
                    remember {
                        movableContentOf { size: Dp, iconSize: Dp -> CodaMoreButton(size = size, iconSize = iconSize, fab = fab) }
                    }
                val singerTop = 12.dp + headerMove
                val singerButton = rememberCoda(CodaButtonSize).dp
                val fullCard = maxWidth
                val singerCluster =
                    codaCluster(
                        singers.size,
                        singerButton,
                        fullCard,
                        rememberCoda(CodaSingerCoverSize),
                        rememberCoda(CodaSingerArtistSize),
                        rememberCoda(CodaSingerStyle),
                        rememberCoda(CodaSingerArcSpacing),
                        rememberCoda(CodaSingerArcCurve),
                        rememberCoda(CodaSingerStackSpacing),
                    )
                val corner0 = area.topLeft
                with(LocalDensity.current) {
                    val left = corner0.x + 24.dp.toPx()
                    val top = corner0.y + (20.dp + headerMove + (headerHeight - headerCover) / 2).toPx()
                    val thumb = Rect(left, top, left + headerCover.toPx(), top + headerCover.toPx())
                    val side = singerCluster.cover.toPx()
                    val middle = corner0.x + (fullCard.toPx() - side) / 2f
                    val down = corner0.y + (singerTop + singerCluster.top - singerCluster.cover / 2).toPx()
                    val round = Rect(middle, down, middle + side, down + side)
                    SideEffect {
                        stage.thumb = if (singerHeader) round else thumb
                        stage.circle = singerHeader
                    }
                }
                val layout =
                    CodaLayout(
                        maxWidth,
                        maxHeight,
                        rememberCoda(CodaTitleMove).dp,
                        rememberCoda(CodaProgressMove).dp,
                        rememberCoda(CodaVolumeMove).dp,
                        titleHalf = maxOf(textHeight / 2 - 11.dp, 10.dp),
                        rowHeight = rowHeight,
                        lyricsMove = rememberCoda(CodaLyricsProgressMove).dp,
                        playFromTag = rememberCoda(CodaPlayFromTag) == 1,
                    )
                val autoHide = !rememberCodaFlag(CodaNoAutoHideKey)
                // 0 on the player page, 1 with the lyrics open.
                val inLyrics by animateFloatAsState(
                    if (page == CodaPage.Lyrics) 1f else 0f,
                    tween(300),
                    label = "codaInLyrics",
                )
                val lower = layout.below
                val partsOnPlayer = rememberCodaFlag(CodaPartsPlayerKey)
                val partsInLyrics = rememberCodaFlag(CodaPartsLyricsKey)
                // The lyrics give the row its room too.
                val lyricsLower = layout.lyricsBelow + if (partsInLyrics) 31.dp else 0.dp
                val fullWidth = maxWidth
                var controls by remember { mutableStateOf(true) }
                var held by remember { mutableStateOf(false) }
                var touches by remember { mutableIntStateOf(0) }
                LaunchedEffect(page, controls, held, touches, autoHide) {
                    if (page != CodaPage.Lyrics || !autoHide) {
                        controls = true
                    } else if (controls && !held) {
                        delay(3000)
                        controls = false
                    }
                }
                // Pages are stacked and only drawn differently, so nothing changes size on the way.
                val onCover = page == CodaPage.Cover
                val hidden = page == CodaPage.Lyrics && !controls
                val cover by animateFloatAsState(
                    if (onCover) 1f else 0f,
                    if (onCover) tween(220, 70) else tween(240),
                    label = "codaCoverPage",
                )
                val header by animateFloatAsState(
                    if (onCover) 0f else 1f,
                    if (onCover) tween(240) else tween(400, 80),
                    label = "codaTitle",
                )

                Box(Modifier.fillMaxSize().onGloballyPositioned { box = it }) {
                    Column(Modifier.fillMaxSize()) {
                        if (singerHeader) {
                            CodaSingerHeader(
                                singers,
                                buttonSize = rememberCoda(CodaButtonSize).dp,
                                iconSize = rememberCoda(CodaIconSize).dp,
                                circleOpacity = rememberCoda(CodaCircle) / 100f,
                                cluster = singerCluster,
                                glass = titleGlass,
                                more = headerMore,
                                modifier = Modifier.padding(top = singerTop).graphicsLayer { codaShow(header) },
                            )
                        } else {
                            Row(
                                Modifier
                                    .padding(start = 24.dp, end = sidePadding, top = 20.dp + headerMove)
                                    .height(headerHeight)
                                    .graphicsLayer { codaShow(header) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(Modifier.size(headerCover))
                                CodaTitleRow(
                                    headerTitle,
                                    headerArtist,
                                    Modifier.padding(start = 12.dp),
                                    heartOnly = lyricsHeader,
                                    more = headerMore,
                                    lead = 24.dp + headerCover + 12.dp,
                                    trail = sidePadding,
                                    align =
                                        when (if (lyricsHeader) rememberCoda(CodaHeaderAlign) else 0) {
                                            1 -> Alignment.CenterHorizontally
                                            2 -> Alignment.End
                                            else -> Alignment.Start
                                        },
                                )
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
                            // Stemfy's motion. Closed, nothing of lyrics or queue exists or runs.
                            // Full names: the column's own AnimatedVisibility cannot be called in here.
                            androidx.compose.animation.AnimatedVisibility(
                                visible = page == CodaPage.Lyrics,
                                enter = fadeIn(tween(300, 120)) + scaleIn(tween(300, 120), initialScale = 0.96f),
                                exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.96f),
                            ) {
                                CodaPanel(
                                    CodaPage.Lyrics,
                                    Modifier.fillMaxSize(),
                                    hidden = hidden,
                                    below = lyricsLower,
                                    onTouch = { down, tapped ->
                                        held = down
                                        if (tapped && autoHide) controls = !controls
                                        if (!down) touches++
                                    },
                                ) { page = CodaPage.Cover }
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = page == CodaPage.Queue,
                                enter = fadeIn(tween(300, 120)),
                                exit = fadeOut(tween(160)),
                            ) {
                                CodaPanel(
                                    CodaPage.Queue,
                                    Modifier.fillMaxSize(),
                                    hidden = false,
                                    below = lower,
                                    onTouch = { _, _ -> },
                                ) { page = CodaPage.Cover }
                            }
                        }
                    }

                    // Over everything on the page, so its items can be touched anywhere.
                    CodaFabMenu(fab)

                    // CodaCover draws the picture; it only has to be told where.
                    val corner = area.topLeft
                    val place =
                        with(LocalDensity.current) {
                            val size = layout.coverSize.toPx()
                            val left = (fullWidth.toPx() - size) / 2f
                            val top = layout.coverTop.toPx()
                            Rect(left, top, left + size, top + size)
                        }
                    // The tall cover starts at the very top of the screen, above the status bar.
                    val tall = rememberCoda(CodaCoverMode) == 1
                    val wide = with(LocalDensity.current) { fullWidth.toPx() }
                    val titleEdge = with(LocalDensity.current) { layout.titleTop.toPx() }
                    SideEffect {
                        stage.big = if (tall) Rect(0f, 0f, wide, wide * 4f / 3f) else place.translate(corner)
                        stage.touchBottom = corner.y + titleEdge
                    }
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            codaShow(cover)
                            translationY = -300.dp.toPx() * (1f - cover)
                        },
                    ) {
                        CodaTitleRow(
                            titleSize,
                            artistSize,
                            Modifier.offset(y = layout.titleTop).height(rowHeight).padding(horizontal = sidePadding),
                        )
                    }

                    // Shown, the controls keep touches from the lyrics behind them.
                    if (!hidden) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(if (page == CodaPage.Lyrics) lyricsLower else lower)
                                .pointerInput(Unit) { detectTapGestures {} },
                        )
                    }
                    // Song parts, just above the progress bar and moving with it.
                    if (page != CodaPage.Queue && ((partsOnPlayer && inLyrics < 1f) || (partsInLyrics && inLyrics > 0f))) {
                        val seekTop = layout.progressTop + (layout.lyricsProgressTop - layout.progressTop) * inLyrics
                        val seen =
                            (if (partsOnPlayer) 1f - inLyrics else 0f) + (if (partsInLyrics) inLyrics else 0f)
                        CodaPartRow(
                            padding = sidePadding,
                            modifier =
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .widthIn(max = 484.dp)
                                    // The bar's line is 10.5 below its touch box; the pills end 10 above it.
                                    .offset(y = seekTop - 20.5.dp)
                                    .graphicsLayer { alpha = seen }
                                    .codaLeave(hidden, 195.dp, showDelay = 0, hideDelay = 100),
                        )
                    }
                    // The rows leave one a little after another.
                    Box(Modifier.align(Alignment.TopCenter).widthIn(max = 484.dp).fillMaxSize().padding(horizontal = sidePadding)) {
                        Column(
                            Modifier
                                .offset(y = layout.progressTop + (layout.lyricsProgressTop - layout.progressTop) * inLyrics)
                                .codaLeave(hidden, 180.dp, showDelay = 25, hideDelay = 75),
                        ) {
                            // In lyrics the artists take the place of the sound quality.
                            CodaSeek(artists = page == CodaPage.Lyrics && rememberCoda(CodaArtistPillsLyrics) == 1)
                        }
                        Box(
                            Modifier
                                .offset(y = layout.playTop + (layout.lyricsPlayTop - layout.playTop) * inLyrics)
                                .codaLeave(hidden, 165.dp, showDelay = 50, hideDelay = 50),
                        ) {
                            CodaTransport()
                        }
                        // Volume and icons sink and fade away for the lyrics.
                        Box(
                            Modifier
                                .offset(y = layout.volumeTop)
                                .graphicsLayer {
                                    translationY = 60.dp.toPx() * inLyrics
                                    translationX = if (inLyrics >= 0.999f) size.width * 3f else 0f
                                    alpha = 1f - inLyrics
                                }.codaLeave(hidden, 148.dp, showDelay = 75, hideDelay = 25),
                        ) {
                            CodaVolume(state)
                        }
                        Box(
                            Modifier
                                .offset(y = layout.iconsTop)
                                .graphicsLayer {
                                    translationY = 60.dp.toPx() * inLyrics
                                    translationX = if (inLyrics >= 0.999f) size.width * 3f else 0f
                                    alpha = 1f - inLyrics
                                }.codaLeave(hidden, 128.dp, showDelay = 100, hideDelay = 0),
                        ) {
                            CodaBottomRow(page) { page = if (page == it) CodaPage.Cover else it }
                        }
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
private fun CodaTitleRow(
    titleSize: Int,
    artistSize: Int,
    modifier: Modifier,
    heartOnly: Boolean = false,
    // In the header: what lies to the left and the right edge's padding, so that a centred
    // title sits in the screen's middle.
    lead: Dp = 0.dp,
    trail: Dp = 0.dp,
    align: Alignment.Horizontal = Alignment.Start,
    more: (@Composable (Dp, Dp) -> Unit)? = null,
) {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val liked by player.currentSongIsLike.collectAsStateWithLifecycle()
    val backStack = LocalBackStack.current
    val songs = koinInject<ISongRepository>()
    val scope = rememberCoroutineScope()
    val hidden = rememberCodaPlaylistHidden()
    val addToPlaylist: () -> Unit = {
        val id = item?.mediaId?.toLongOrNull()
        if (id != null) {
            scope.launch { songs.getSongByMediaStoreId(id)?.let { backStack.add(PlaylistPickerRoute(song = it)) } }
        }
    }
    // One set of sizes for the player page and the header.
    val buttonSize = rememberCoda(CodaButtonSize).dp
    val iconSize = rememberCoda(CodaIconSize).dp
    val gap = rememberCoda(CodaButtonGap).dp
    val opacity = rememberCoda(CodaCircle) / 100f
    val plate = Modifier.background(LocalPlayerInk.current.copy(alpha = opacity), CircleShape)
    val centred = align == Alignment.CenterHorizontally && heartOnly
    val right = trail + buttonSize * 2 + gap
    // With no circle to see, the dots themselves line up with the progress bar's end.
    val inset = if (opacity == 0f) (buttonSize - iconSize * 2 / 3) / 2 else 0.dp
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).padding(
                start = if (centred) (right - lead).coerceAtLeast(0.dp) else 0.dp,
                end = if (centred) (lead - right).coerceAtLeast(0.dp) else 0.dp,
            ),
            horizontalAlignment = align,
        ) {
            Text(
                item?.mediaMetadata?.title?.toString().orEmpty(),
                style = TextStyle(LocalPlayerInk.current, titleSize.sp, FontWeight.SemiBold, lineHeight = (titleSize * 1.4f).sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CodaArtistLine(item?.mediaMetadata?.artist?.toString().orEmpty(), TextStyle(LocalPlayerInk.current.copy(alpha = 0.62f), artistSize.sp, lineHeight = (artistSize * 1.4f).sp))
        }
        Row(Modifier.offset(x = inset), verticalAlignment = Alignment.CenterVertically) {
            if (!hidden && !heartOnly) {
                CodaIconButton(
                    Icons.AutoMirrored.Rounded.PlaylistAdd,
                    stringResource(R.string.coda_add_to_playlist),
                    plate,
                    size = buttonSize,
                    iconSize = iconSize,
                    onClick = addToPlaylist,
                )
                Spacer(Modifier.width(gap))
            }
            CodaIconButton(
                if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                stringResource(R.string.favorite),
                plate,
                tint = if (liked) Color(0xFFFF3B30) else LocalPlayerInk.current,
                size = buttonSize,
                iconSize = iconSize,
                onClick = { player.toggleLikeCurrentSong() },
            )
            Spacer(Modifier.width(gap))
            if (more != null) more(buttonSize, iconSize) else CodaMoreButton(size = buttonSize, iconSize = iconSize)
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
    val translated = !rememberCodaFlag(CodaNoTranslationKey)
    val romanized = !rememberCodaFlag(CodaNoRomanKey)
    val items = state.displayed?.items.orEmpty()
    val lines = remember(translated, romanized) { { all: List<LyricItem> -> all.codaVariants(translated, romanized) } }
    val touch by rememberUpdatedState(onTouch)
    val away by animateFloatAsState(if (hidden) 1f else 0f, tween(240), label = "codaRoom")
    val under by rememberUpdatedState(below)
    val blend = rememberCodaAmllBlend()
    val fadeStart = rememberCoda(CodaFadeStart).dp
    val fadeEnd = rememberCoda(CodaFadeEnd).dp
    val ink = LocalPlayerInk.current
    MaterialTheme(colorScheme = darkColorScheme(primary = ink, onPrimary = Color.Black, onSurface = ink)) {
        CompositionLocalProvider(
            LocalContentColor provides ink,
            LocalEmbeddedLyrics provides true,
            LocalAmllBlendedOutside provides true,
        ) {
            Box(modifier) {
                if (page == CodaPage.Lyrics) {
                    LyricsPanel(
                        // Watches the finger without taking the touch from the lyrics.
                        modifier =
                            Modifier
                                .fillMaxSize()
                                // Before the layer below, so the blend sees the player's background.
                                .amllBlend(blend)
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    // Gone above the start, whole below the end.
                                    if (fadeStart > 0.dp || fadeEnd > 0.dp) {
                                        drawRect(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black),
                                                startY = fadeStart.toPx(),
                                                endY = maxOf(fadeEnd.toPx(), fadeStart.toPx() + 1f),
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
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
private fun CodaSeek(artists: Boolean) {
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
    val ink = LocalPlayerInk.current
    val faint = TextStyle(ink.copy(alpha = 0.6f), 12.sp)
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
        val cast = if (artists) rememberCodaCast() else null
        if (cast != null && cast.singers.isNotEmpty()) {
            // The times keep their room on both sides.
            CodaArtistPills(cast, Modifier.align(Alignment.Center).padding(horizontal = 44.dp))
        } else if (tag.isNotEmpty()) {
            Row(
                Modifier
                    .align(Alignment.Center)
                    .height(21.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.06f))
                    .border(1.dp, ink.copy(alpha = 0.22f), CircleShape)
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
                            drawPath(wave, ink.copy(alpha = 0.7f), style = Stroke(1.dp.toPx()))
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
    val faint = LocalPlayerInk.current.copy(alpha = 0.6f)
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
