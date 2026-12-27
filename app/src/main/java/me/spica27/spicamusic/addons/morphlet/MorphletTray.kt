/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.morphlet.MorphletSpring.Companion.lerp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private enum class MorphletPhase { Dismissed, Presenting, Presented, Dismissing }

private const val OFFSCREEN_SENTINEL = 100000f
private val DarkCardColor = Color(0xFF1C1C1E)

// Drag values from Morphlet, in dp (velocities in dp per second).
private const val DISMISS_THRESHOLD = 120f
private const val FADE_DISTANCE = DISMISS_THRESHOLD * 2.5f
private const val DISMISS_VELOCITY = 1000f
private const val RETURN_VELOCITY = 300f
private const val UPWARD_RESISTANCE = 60f
private const val DOWNWARD_RESISTANCE = 180f

/** State and animations of one tray. */
private class MorphletController {
    var phase by mutableStateOf(MorphletPhase.Dismissed)
        private set
    var translationY by mutableFloatStateOf(OFFSCREEN_SENTINEL)
        private set
    var backdropAlpha by mutableFloatStateOf(0f)
        private set
    var cardAlpha by mutableFloatStateOf(1f)
        private set
    var isDragging = false
        private set

    var content by mutableStateOf<(@Composable ColumnScope.() -> Unit)?>(null)
    var locals by mutableStateOf<CompositionLocalContext?>(null)
    var title by mutableStateOf("")
    var dismissible by mutableStateOf(true)
    var draggable by mutableStateOf(true)
    var fadesOnDrag = true

    /** Pixels per dp. */
    var density = 1f
    var animation: MorphletAnimation = MorphletPreset.Default.animation()
    var onDismissRequest: () -> Unit = {}

    /** Distance that puts the card fully below the screen, or 0 before it is measured. */
    private var offscreenOffset = 0f
    private var wantsOpen = false
    private var spring: MorphletSpring? = null
    private var dragOffset = 0f

    fun canDrag(): Boolean =
        draggable && offscreenOffset > 0f &&
            (phase == MorphletPhase.Presenting || phase == MorphletPhase.Presented)

    fun beginDrag() {
        if (isDragging || !canDrag()) return
        spring?.cancel()
        spring = null
        phase = MorphletPhase.Presented
        isDragging = true
        dragOffset = translationY
    }

    fun dragBy(delta: Float) {
        if (!isDragging || !canDrag()) return
        dragOffset += delta
        applyDragOffset()
    }

    fun endDrag(velocity: Float) {
        if (!isDragging) return
        isDragging = false
        if (dragOffset == 0f || phase != MorphletPhase.Presented) return
        val offset = displayOffset()
        val shouldDismiss =
            dismissible && offset > 0f &&
                (
                    (offset > DISMISS_THRESHOLD * density && velocity > -RETURN_VELOCITY * density) ||
                        velocity > DISMISS_VELOCITY * density
                )
        if (shouldDismiss) {
            wantsOpen = false
            startDismissing(max(0f, velocity))
            onDismissRequest()
        } else {
            snapBack(velocity)
        }
    }

    private fun applyDragOffset() {
        val offset = displayOffset()
        val down = max(0f, offset)
        translationY = offset
        cardAlpha =
            if (dismissible && fadesOnDrag) max(0f, 1f - down / (FADE_DISTANCE * density)) else 1f
        val progress = min(1f, down / max(1f, offscreenOffset))
        backdropAlpha = MorphletDefaults.BACKDROP_OPACITY * (1f - progress)
    }

    private fun displayOffset(): Float =
        when {
            dragOffset < 0f -> -rubberBand(-dragOffset, UPWARD_RESISTANCE * density)
            !dismissible -> rubberBand(dragOffset, DOWNWARD_RESISTANCE * density)
            else -> dragOffset
        }

    private fun rubberBand(
        offset: Float,
        dimension: Float,
    ): Float = (1f - (1f / ((offset * 0.55f / dimension) + 1f))) * dimension

    private fun snapBack(velocity: Float) {
        val from = displayOffset()
        val fromAlpha = cardAlpha
        val fromBackdrop = backdropAlpha
        dragOffset = 0f
        val relativeVelocity = if (abs(from) > 1f) -velocity / from else 0f
        spring?.cancel()
        spring =
            MorphletSpring.start(
                animation.drag,
                velocity = relativeVelocity,
                onUpdate = { progress ->
                    translationY = lerp(from, 0f, progress)
                    cardAlpha = lerp(fromAlpha, 1f, progress).coerceIn(0f, 1f)
                    backdropAlpha =
                        lerp(fromBackdrop, MorphletDefaults.BACKDROP_OPACITY, progress).coerceIn(0f, 1f)
                },
            )
    }

    fun open() {
        wantsOpen = true
        if (phase == MorphletPhase.Dismissed) startPresenting()
    }

    fun close() {
        wantsOpen = false
        if (phase == MorphletPhase.Presenting || phase == MorphletPhase.Presented) startDismissing()
    }

    /** Tap outside or Back. */
    fun requestDismiss() {
        if (!dismissible || phase == MorphletPhase.Dismissing) return
        close()
        onDismissRequest()
    }

    fun onCardMeasured(offscreen: Float) {
        val first = offscreenOffset == 0f
        offscreenOffset = offscreen
        if (first && phase == MorphletPhase.Presenting) slideIn()
    }

    /** The caller left the screen: stop at once. */
    fun drop() {
        wantsOpen = false
        spring?.cancel()
        spring = null
        reset()
    }

    private fun reset() {
        phase = MorphletPhase.Dismissed
        translationY = OFFSCREEN_SENTINEL
        backdropAlpha = 0f
        cardAlpha = 1f
        offscreenOffset = 0f
        isDragging = false
        dragOffset = 0f
    }

    private fun startPresenting() {
        phase = MorphletPhase.Presenting
        // Otherwise the card starts the slide once it has been measured.
        if (offscreenOffset > 0f) slideIn()
    }

    private fun slideIn() {
        spring?.cancel()
        val from = offscreenOffset
        translationY = from
        cardAlpha = 1f
        spring =
            MorphletSpring.start(
                animation.present,
                onUpdate = { progress ->
                    translationY = lerp(from, 0f, progress)
                    backdropAlpha = lerp(0f, MorphletDefaults.BACKDROP_OPACITY, progress).coerceIn(0f, 1f)
                },
                onEnd = { finished ->
                    if (finished && phase == MorphletPhase.Presenting) phase = MorphletPhase.Presented
                },
            )
    }

    private fun startDismissing(velocity: Float = 0f) {
        spring?.cancel()
        isDragging = false
        phase = MorphletPhase.Dismissing
        if (translationY >= OFFSCREEN_SENTINEL) {
            finishDismissing()
            return
        }
        val from = translationY
        val to = offscreenOffset
        val fromBackdrop = backdropAlpha
        spring =
            MorphletSpring.start(
                animation.dismiss,
                velocity = velocity / max(1f, to - from),
                onUpdate = { progress ->
                    translationY = lerp(from, to, progress)
                    backdropAlpha = lerp(fromBackdrop, 0f, progress).coerceIn(0f, 1f)
                },
                onEnd = { finished -> if (finished) finishDismissing() },
            )
    }

    private fun finishDismissing() {
        if (phase != MorphletPhase.Dismissing) return
        spring = null
        if (wantsOpen) {
            startPresenting()
        } else {
            reset()
            MorphletOverlay.trays.remove(this)
        }
    }
}

/** The trays on screen, drawn by [MorphletHost] above the whole app. */
private object MorphletOverlay {
    val trays = mutableStateListOf<MorphletController>()
}

/**
 * A floating tray. It is drawn by [MorphletHost], but its content sees the same theme and
 * composition locals as the place where this is called.
 */
@Composable
internal fun MorphletTray(
    open: Boolean,
    onDismissRequest: () -> Unit,
    animation: MorphletAnimation,
    title: String,
    dismissible: Boolean = true,
    draggable: Boolean = true,
    fadeOnDrag: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val controller = remember { MorphletController() }
    val locals = currentCompositionLocalContext
    SideEffect {
        controller.content = content
        controller.locals = locals
        controller.title = title
        controller.dismissible = dismissible
        controller.draggable = draggable
        controller.fadesOnDrag = fadeOnDrag
        controller.animation = animation
        controller.onDismissRequest = onDismissRequest
    }
    LaunchedEffect(open) {
        if (open) {
            if (controller !in MorphletOverlay.trays) MorphletOverlay.trays.add(controller)
            controller.open()
        } else {
            controller.close()
        }
    }
    DisposableEffect(controller) {
        onDispose {
            controller.drop()
            MorphletOverlay.trays.remove(controller)
        }
    }
}

/**
 * Scrolls tray content only when it is taller than the card. While it fits, swipes stay with the
 * tray, so it can also be pulled upwards.
 */
@Composable
internal fun Modifier.morphletScroll(): Modifier {
    val state = rememberScrollState()
    return verticalScroll(state, enabled = state.canScrollForward || state.canScrollBackward)
}

/** Lets a scrolling list inside the tray hand the swipe over to the tray when it is at its top. */
private class MorphletScrollConnection(
    private val controller: MorphletController,
) : NestedScrollConnection {
    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (!controller.isDragging || source != NestedScrollSource.UserInput) return Offset.Zero
        controller.dragBy(available.y)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f || !controller.canDrag()) {
            return Offset.Zero
        }
        controller.beginDrag()
        controller.dragBy(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!controller.isDragging) return Velocity.Zero
        controller.endDrag(available.y)
        return available
    }
}

/** Placed once at the root of the app, after everything it must cover. */
@Composable
internal fun MorphletHost() {
    MorphletOverlay.trays.forEach { controller ->
        key(controller) { MorphletWindow(controller) }
    }
}

@Composable
private fun MorphletWindow(controller: MorphletController) {
    val locals = controller.locals ?: return
    val content = controller.content ?: return
    val active =
        controller.phase == MorphletPhase.Presenting || controller.phase == MorphletPhase.Presented

    BackHandler(enabled = active) { controller.requestDismiss() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        SideEffect { controller.density = density.density }
        val scrollConnection = remember(controller) { MorphletScrollConnection(controller) }
        val dragState = rememberDraggableState { delta -> controller.dragBy(delta) }
        val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val navigationBottom = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
        val keyboard = with(density) { WindowInsets.ime.getBottom(density).toDp() }
        // Morphlet uses 16dp. A tall 3-button navigation bar would cover the card, so stay above it.
        val bottomGap =
            if (keyboard > 0.dp) {
                keyboard + MorphletDefaults.BOTTOM_OFFSET.dp
            } else {
                max(MorphletDefaults.BOTTOM_OFFSET, navigationBottom.value).dp
            }
        val width =
            min(maxWidth.value - MorphletDefaults.HORIZONTAL_INSET * 2, MorphletDefaults.MAX_WIDTH).coerceAtLeast(0f).dp
        val maxCardHeight =
            (maxHeight - statusTop - MorphletDefaults.TOP_INSET.dp - bottomGap).coerceAtLeast(0.dp)

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = controller.backdropAlpha }
                .background(Color.Black)
                // While it closes, touches go to the app again.
                .then(
                    if (active) {
                        Modifier.pointerInput(controller) { detectTapGestures { controller.requestDismiss() } }
                    } else {
                        Modifier
                    },
                ),
        )

        val colors = MaterialTheme.colorScheme
        val dark = colors.background.luminance() < 0.5f
        val cardColor = if (dark) DarkCardColor else Color.White
        val shape = remember { MorphletSquircleShape(MorphletDefaults.CORNER_RADIUS.dp, MorphletDefaults.CORNER_SMOOTHING) }
        // The gestures sit on a box that does not move, so finger positions stay steady.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomGap)
                .width(width)
                .heightIn(max = maxCardHeight)
                .onSizeChanged { size ->
                    val extra = with(density) { (bottomGap + 8.dp).toPx() }
                    controller.onCardMeasured(max(1f, size.height + extra))
                }.nestedScroll(scrollConnection)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    enabled = active && controller.draggable,
                    onDragStarted = { controller.beginDrag() },
                    onDragStopped = { velocity -> controller.endDrag(velocity) },
                ),
        ) {
            Box(
                Modifier
                    .graphicsLayer {
                        translationY = controller.translationY
                        alpha = controller.cardAlpha
                    }.background(cardColor, shape)
                    .clip(shape)
                    // Taps on the card must not reach the backdrop.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .semantics { paneTitle = controller.title },
            ) {
                CompositionLocalProvider(locals) {
                    CompositionLocalProvider(LocalContentColor provides if (dark) Color.White else Color(0xFF1C1C1E)) {
                        Column { content() }
                    }
                }
            }
        }
    }
}
