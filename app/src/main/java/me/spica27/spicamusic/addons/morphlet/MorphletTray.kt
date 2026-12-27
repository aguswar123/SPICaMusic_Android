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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineScope
import me.spica27.spicamusic.addons.morphlet.MorphletSpring.Companion.lerp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
private class MorphletController(
    private val scope: CoroutineScope,
) {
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

    // Morph state. A null frame means the card has its normal place and size.
    var frame by mutableStateOf<Rect?>(null)
        private set
    var frameRadius by mutableFloatStateOf(0f)
        private set
    var coverColor by mutableStateOf(Color.Transparent)
        private set
    var coverAlpha by mutableFloatStateOf(0f)
        private set
    var snapshot by mutableStateOf<MorphletOrigin?>(null)
        private set
    var snapshotAlpha by mutableFloatStateOf(0f)
        private set
    var handingOff by mutableStateOf(false)
        private set
    var handOffAlpha by mutableFloatStateOf(1f)
        private set
    private var isMorphing by mutableStateOf(false)

    var origin: MorphletOrigin? = null
    var cardColor = Color.White

    /** The card's normal place inside the overlay. */
    var cardRect = Rect.Zero
        private set
    private var overlayPosition = Offset.Zero
    private var morphedOrigin: MorphletOrigin? = null
    private val effectSprings = mutableListOf<MorphletSpring>()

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
        draggable && !isMorphing && offscreenOffset > 0f &&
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
                scope,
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

    fun onCardPlaced(
        rect: Rect,
        overlay: Offset,
        offscreen: Float,
    ) {
        val first = offscreenOffset == 0f
        cardRect = rect
        overlayPosition = overlay
        offscreenOffset = offscreen
        if (first && phase == MorphletPhase.Presenting) enter()
    }

    /** The caller left the screen: stop at once. */
    fun drop() {
        wantsOpen = false
        cancelAnimations()
        reset()
    }

    private fun reset() {
        clearMorph()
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
        if (offscreenOffset > 0f) enter()
    }

    private fun enter() {
        val from = origin
        val bounds = from?.boundsIn(overlayPosition)
        if (from != null && bounds != null) morphIn(from, bounds) else slideIn()
    }

    private fun morphIn(
        from: MorphletOrigin,
        bounds: Rect,
    ) {
        cancelAnimations()
        val originRadius = radiusOf(from, bounds)
        val originColor = from.color.compositeOver(cardColor)
        isMorphing = true
        morphedOrigin = from
        from.alpha = 1f
        from.hidden = true
        snapshot = from
        snapshotAlpha = 1f
        coverColor = originColor
        coverAlpha = 1f
        frame = bounds
        frameRadius = originRadius
        translationY = 0f
        cardAlpha = 1f
        backdropAlpha = 0f

        val targetRadius = MorphletDefaults.CORNER_RADIUS * density
        spring =
            MorphletSpring.start(
                scope,
                animation.morph,
                onUpdate = { progress ->
                    frame = lerp(bounds, cardRect, progress)
                    frameRadius = max(0f, lerp(originRadius, targetRadius, progress))
                },
                onEnd = { finished -> if (finished) endMorphIn() },
            )
        effectSprings +=
            MorphletSpring.start(
                scope,
                animation.morph,
                onUpdate = { progress ->
                    backdropAlpha = lerp(0f, MorphletDefaults.BACKDROP_OPACITY, progress).coerceIn(0f, 1f)
                },
            )
        effectSprings +=
            MorphletSpring.start(
                scope,
                response(0.18f),
                onUpdate = { progress -> snapshotAlpha = (1f - progress).coerceIn(0f, 1f) },
            )
        effectSprings +=
            MorphletSpring.start(
                scope,
                response(0.32f),
                delayMillis = 40,
                onUpdate = { progress ->
                    coverColor = lerp(originColor, cardColor, progress.coerceIn(0f, 1f))
                    coverAlpha = (1f - progress).coerceIn(0f, 1f)
                },
            )
    }

    private fun endMorphIn() {
        if (!isMorphing || phase != MorphletPhase.Presenting) return
        isMorphing = false
        frame = null
        snapshot = null
        phase = MorphletPhase.Presented
    }

    /** Folds the card back into the item it came from. */
    private fun morphOut(
        into: MorphletOrigin,
        bounds: Rect,
    ) {
        val from = frame ?: cardRect
        val fromRadius = if (frame != null) frameRadius else MorphletDefaults.CORNER_RADIUS * density
        val fromBackdrop = backdropAlpha
        val surface = cardColor
        val originColor = into.color.compositeOver(surface)
        val originRadius = radiusOf(into, bounds)
        val morph = animation.morph.withoutBounce()
        isMorphing = true
        translationY = 0f
        cardAlpha = 1f
        frame = from
        frameRadius = fromRadius
        snapshot = into
        snapshotAlpha = 0f
        coverColor = surface
        coverAlpha = 0f

        spring =
            MorphletSpring.start(
                scope,
                morph,
                onUpdate = { progress ->
                    frame = lerp(from, bounds, progress)
                    frameRadius = max(0f, lerp(fromRadius, originRadius, progress))
                },
                onEnd = { finished -> if (finished) handOff() },
            )
        effectSprings +=
            MorphletSpring.start(
                scope,
                morph,
                onUpdate = { progress -> backdropAlpha = lerp(fromBackdrop, 0f, progress).coerceIn(0f, 1f) },
            )
        effectSprings +=
            MorphletSpring.start(
                scope,
                response(0.22f),
                onUpdate = { progress ->
                    coverColor = lerp(surface, originColor, progress.coerceIn(0f, 1f))
                    coverAlpha = progress.coerceIn(0f, 1f)
                },
            )
        effectSprings +=
            MorphletSpring.start(
                scope,
                response(0.25f),
                delayMillis = 100,
                onUpdate = { progress -> snapshotAlpha = progress.coerceIn(0f, 1f) },
            )
    }

    /** The card sits exactly on the item: show the item and fade the card off it. */
    private fun handOff() {
        if (phase != MorphletPhase.Dismissing) return
        morphedOrigin?.show()
        handingOff = true
        spring =
            MorphletSpring.start(
                scope,
                response(0.2f),
                onUpdate = { progress -> handOffAlpha = (1f - progress).coerceIn(0f, 1f) },
                onEnd = { finished -> if (finished) finishDismissing() },
            )
    }

    private fun response(seconds: Float) = MorphletSpringConfig.fromResponse(seconds, 1f)

    private fun radiusOf(
        item: MorphletOrigin,
        bounds: Rect,
    ): Float = min(item.cornerRadius.value * density, min(bounds.width, bounds.height) / 2f)

    private fun cancelAnimations() {
        spring?.cancel()
        spring = null
        effectSprings.forEach { it.cancel() }
        effectSprings.clear()
    }

    private fun clearMorph() {
        morphedOrigin?.show()
        morphedOrigin = null
        isMorphing = false
        frame = null
        snapshot = null
        coverAlpha = 0f
        handingOff = false
        handOffAlpha = 1f
    }

    private fun slideIn() {
        cancelAnimations()
        val from = offscreenOffset
        translationY = from
        cardAlpha = 1f
        spring =
            MorphletSpring.start(
                scope,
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
        cancelAnimations()
        isDragging = false
        isMorphing = false
        phase = MorphletPhase.Dismissing
        if (translationY >= OFFSCREEN_SENTINEL) {
            finishDismissing()
            return
        }
        val into = morphedOrigin
        val bounds = into?.boundsIn(overlayPosition)
        // A card that was dragged away slides out; otherwise it folds back into its item.
        if (into != null && bounds != null && abs(translationY) < 1f) {
            morphOut(into, bounds)
            return
        }
        frame = null
        snapshot = null
        coverAlpha = 0f
        val hidden = into?.takeIf { it.hidden }
        hidden?.alpha = 0f
        hidden?.hidden = false
        val from = translationY
        val to = offscreenOffset
        val fromBackdrop = backdropAlpha
        spring =
            MorphletSpring.start(
                scope,
                animation.dismiss,
                velocity = velocity / max(1f, to - from),
                onUpdate = { progress ->
                    translationY = lerp(from, to, progress)
                    backdropAlpha = lerp(fromBackdrop, 0f, progress).coerceIn(0f, 1f)
                    hidden?.alpha = progress.coerceIn(0f, 1f)
                },
                onEnd = { finished -> if (finished) finishDismissing() },
            )
    }

    private fun finishDismissing() {
        if (phase != MorphletPhase.Dismissing) return
        cancelAnimations()
        clearMorph()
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
    origin: MorphletOrigin? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val controller = remember { MorphletController(scope) }
    val locals = currentCompositionLocalContext
    SideEffect {
        controller.content = content
        controller.locals = locals
        controller.title = title
        controller.dismissible = dismissible
        controller.draggable = draggable
        controller.fadesOnDrag = fadeOnDrag
        controller.animation = animation
        controller.origin = origin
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

private fun Rect.snapped() =
    Rect(
        left.roundToInt().toFloat(),
        top.roundToInt().toFloat(),
        right.roundToInt().toFloat(),
        bottom.roundToInt().toFloat(),
    )

/**
 * Draws the card, its content and, while morphing, the copy of the item it came from. While
 * morphing, the card's frame moves and the content stays anchored to the frame's bottom centre.
 */
private fun ContentDrawScope.drawCard(
    controller: MorphletController,
    cardColor: Color,
) {
    val morphFrame = controller.frame
    val cardRect = controller.cardRect
    // Whole pixels, so text does not shimmer while a spring settles.
    val frame = morphFrame?.translate(-cardRect.left, -cardRect.top)?.snapped() ?: Rect(Offset.Zero, size)
    val radius =
        if (morphFrame != null) controller.frameRadius.toDp() else MorphletDefaults.CORNER_RADIUS.dp
    val outline =
        MorphletSquircleShape(radius, MorphletDefaults.CORNER_SMOOTHING)
            .createOutline(frame.size, layoutDirection, this)
    val path = (outline as Outline.Generic).path
    if (morphFrame == null) {
        drawPath(path, cardColor)
        drawContent()
        return
    }
    val handingOff = controller.handingOff
    // Fading off the item: draw only what matches it, or the tray content would show through.
    val fade = if (handingOff) controller.handOffAlpha else 1f
    translate(frame.left, frame.top) {
        if (!handingOff) drawPath(path, cardColor)
        clipPath(path) {
            val contentX = ((frame.width - this@drawCard.size.width) / 2f).roundToInt().toFloat()
            translate(contentX, frame.height - this@drawCard.size.height) {
                if (!handingOff) this@drawCard.drawContent()
            }
            if (controller.coverAlpha > 0f) {
                drawPath(path, controller.coverColor, alpha = controller.coverAlpha * fade)
            }
            val item = controller.snapshot
            val alpha = controller.snapshotAlpha * fade
            if (item != null && alpha > 0f && !item.released && !item.layer.isReleased) {
                val width = item.layer.size.width.toFloat()
                val height = item.layer.size.height.toFloat()
                translate(((frame.width - width) / 2f).roundToInt().toFloat(), frame.height - height) {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(0f, 0f, width, height), Paint().apply { this.alpha = alpha })
                        drawLayer(item.layer)
                        canvas.restore()
                    }
                }
            }
        }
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
    // Derived, so the tray is not recomposed when the opening animation ends.
    val active by remember(controller) {
        derivedStateOf {
            controller.phase == MorphletPhase.Presenting || controller.phase == MorphletPhase.Presented
        }
    }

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
                .drawBehind { drawRect(Color.Black, alpha = controller.backdropAlpha.coerceIn(0f, 1f)) }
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
        SideEffect { controller.cardColor = cardColor }
        val cardShape =
            remember { MorphletSquircleShape(MorphletDefaults.CORNER_RADIUS.dp, MorphletDefaults.CORNER_SMOOTHING) }
        // The gestures sit on a box that does not move, so finger positions stay steady.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomGap)
                .width(width)
                .heightIn(max = maxCardHeight)
                .onGloballyPositioned { coordinates ->
                    val overlay = coordinates.parentLayoutCoordinates ?: return@onGloballyPositioned
                    val overlayPosition = overlay.positionInRoot()
                    val rect = Rect(coordinates.positionInRoot() - overlayPosition, coordinates.size.toSize())
                    val extra = with(density) { 8.dp.toPx() }
                    controller.onCardPlaced(rect, overlayPosition, max(1f, overlay.size.height - rect.top + extra))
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
                        translationY = controller.translationY.roundToInt().toFloat()
                        alpha = controller.cardAlpha
                    }.drawWithContent { drawCard(controller, cardColor) }
                    // The content has its own layer, so moving the card does not redraw it.
                    .graphicsLayer {
                        // While morphing, drawCard clips to the moving frame instead.
                        clip = controller.frame == null
                        shape = cardShape
                    }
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
