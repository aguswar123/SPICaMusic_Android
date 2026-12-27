/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.morphlet.MorphletSpring.Companion.lerp
import kotlin.math.max
import kotlin.math.min

private enum class MorphletPhase { Dismissed, Presenting, Presented, Dismissing }

private const val OFFSCREEN_SENTINEL = 100000f
private val DarkCardColor = Color(0xFF1C1C1E)

/** State and animations of one tray. */
private class MorphletController {
    var phase by mutableStateOf(MorphletPhase.Dismissed)
        private set
    var translationY by mutableFloatStateOf(OFFSCREEN_SENTINEL)
        private set
    var backdropAlpha by mutableFloatStateOf(0f)
        private set

    var content by mutableStateOf<(@Composable ColumnScope.() -> Unit)?>(null)
    var locals by mutableStateOf<CompositionLocalContext?>(null)
    var title by mutableStateOf("")
    var dismissible by mutableStateOf(true)
    var animation: MorphletAnimation = MorphletPreset.Default.animation()
    var onDismissRequest: () -> Unit = {}

    /** Distance that puts the card fully below the screen, or 0 before it is measured. */
    private var offscreenOffset = 0f
    private var wantsOpen = false
    private var spring: MorphletSpring? = null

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
        offscreenOffset = 0f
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

    private fun startDismissing() {
        spring?.cancel()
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val controller = remember { MorphletController() }
    val locals = currentCompositionLocalContext
    SideEffect {
        controller.content = content
        controller.locals = locals
        controller.title = title
        controller.dismissible = dismissible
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
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomGap)
                .width(width)
                .heightIn(max = maxCardHeight)
                .onSizeChanged { size ->
                    val extra = with(density) { (bottomGap + 8.dp).toPx() }
                    controller.onCardMeasured(max(1f, size.height + extra))
                }.graphicsLayer { translationY = controller.translationY }
                .background(cardColor, shape)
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
