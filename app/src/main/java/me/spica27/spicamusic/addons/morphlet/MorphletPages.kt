/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.morphlet.MorphletSpring.Companion.lerp
import kotlin.math.min
import kotlin.math.roundToInt

/** How the content of a tray changes from one page to another. */
internal enum class MorphletTransition { Morph, Slide, Fade, Scale }

private const val MAXIMUM_SHIFT = 100f
private const val SCALED = 0.8f
private const val MORPH_ENTER_SCALE = 1.05f
private const val MORPH_EXIT_SCALE = 0.95f

private class MorphletPagesState<T : Any>(
    first: T,
) {
    var current by mutableStateOf(first)
        private set
    var outgoing by mutableStateOf<T?>(null)
        private set
    var progress by mutableFloatStateOf(1f)
        private set

    /** Height of the page area in pixels, or null until the first page is measured. */
    var height by mutableStateOf<Float?>(null)
        private set

    var animation: MorphletAnimation = MorphletPreset.Default.animation()

    private val measured = mutableMapOf<T, Int>()
    private var target = 0f
    private var heightSpring: MorphletSpring? = null
    private var contentSpring: MorphletSpring? = null

    fun heightOf(page: T): Int = measured[page] ?: 0

    fun onMeasured(
        page: T,
        value: Int,
    ) {
        measured[page] = value
        if (page == current) retarget(value.toFloat())
    }

    fun show(next: T) {
        if (next == current) return
        outgoing = current
        current = next
        progress = 0f
        measured[next]?.let { retarget(it.toFloat()) }
        contentSpring?.cancel()
        contentSpring =
            MorphletSpring.start(
                animation.content,
                onUpdate = { progress = it },
                onEnd = { finished ->
                    if (finished) {
                        outgoing?.let { if (it != current) measured.remove(it) }
                        outgoing = null
                    }
                },
            )
    }

    fun cancel() {
        heightSpring?.cancel()
        contentSpring?.cancel()
    }

    private fun retarget(value: Float) {
        val from = height
        if (from == null) {
            target = value
            height = value
            return
        }
        if (value == target) return
        target = value
        heightSpring?.cancel()
        heightSpring =
            MorphletSpring.start(animation.layout, onUpdate = { height = lerp(from, value, it) })
    }
}

/** Shows [page] and animates the tray's height and content when it changes. */
@Composable
internal fun <T : Any> MorphletPages(
    page: T,
    transition: MorphletTransition,
    animation: MorphletAnimation,
    isBack: (from: T, to: T) -> Boolean,
    content: @Composable (T) -> Unit,
) {
    val state = remember { MorphletPagesState(page) }
    state.animation = animation
    LaunchedEffect(page) { state.show(page) }
    DisposableEffect(state) { onDispose { state.cancel() } }

    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            // The height is read while laying out, so animating it does not recompose the pages.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                val height =
                    (state.height?.roundToInt() ?: placeable.height).coerceIn(0, constraints.maxHeight)
                layout(placeable.width, height) { placeable.place(0, height - placeable.height) }
            },
        contentAlignment = Alignment.BottomStart,
    ) {
        val leaving = state.outgoing
        listOfNotNull(leaving, state.current).forEach { item ->
            key(item) {
                val entering = item == state.current
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { state.onMeasured(item, it.height) }
                        .graphicsLayer {
                            val outgoing = state.outgoing
                            if (outgoing == null) return@graphicsLayer
                            val progress = state.progress
                            val rest = 1f - progress
                            val sign = if (isBack(outgoing, state.current)) -1f else 1f
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = (if (entering) progress else rest).coerceIn(0f, 1f)
                            when (transition) {
                                MorphletTransition.Slide ->
                                    translationX = size.width * sign * (if (entering) rest else -progress)
                                MorphletTransition.Scale -> {
                                    val scale =
                                        if (entering) lerp(SCALED, 1f, progress) else lerp(1f, SCALED, progress)
                                    scaleX = scale
                                    scaleY = scale
                                }
                                MorphletTransition.Morph -> {
                                    val shift =
                                        min(MAXIMUM_SHIFT.dp.toPx(), state.heightOf(state.current) * 0.5f)
                                    translationY = shift * sign * (if (entering) -rest else progress)
                                    val scale =
                                        if (entering) {
                                            lerp(MORPH_ENTER_SCALE, 1f, progress)
                                        } else {
                                            lerp(1f, MORPH_EXIT_SCALE, progress)
                                        }
                                    scaleX = scale
                                    scaleY = scale
                                }
                                MorphletTransition.Fade -> Unit
                            }
                        }
                        // The page on its way out must not take taps.
                        .then(
                            if (entering) {
                                Modifier
                            } else {
                                Modifier.pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            },
                        ),
                ) {
                    content(item)
                }
            }
        }
    }
}
