package me.spica27.spicamusic.addons.animation

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.addons.debug.DebugPageProbe

/**
 * True inside the kept-alive tab pages (Main screen UI). Items inside a page then do not rise,
 * fade or move; the pages read this where they use animateItem / entrance.
 */
val LocalStillPages = staticCompositionLocalOf { false }

/**
 * True for the tab page that is on screen. Hidden pages stay composed, so they read this to
 * stay quiet (no toasts, no top bar requests, no refresh). Default true = original behaviour.
 */
val LocalPageVisible = compositionLocalOf { true }

private class TabState<T>(var to: T) {
    var from: T? = null
}

private val TabEase = CubicBezierEasing(0.22f, 0.8f, 0.24f, 1f)

// The ease has a very long, almost invisible tail. The crossfade is finished when the ease
// reaches this part of its way, so the last frames do not blur a page that is already gone.
private const val EASE_DONE = 0.93f

/** The share of the time (0..1) after which the ease has reached [EASE_DONE]. */
private fun easeDoneFraction(): Float {
    var lo = 0f
    var hi = 1f
    repeat(20) {
        val mid = (lo + hi) / 2f
        if (TabEase.transform(mid) < EASE_DONE) lo = mid else hi = mid
    }
    return hi
}

/**
 * Keeps every tab page that was opened alive. Switching only changes which page is placed:
 * a hidden page is not measured, drawn or touched, and is never rebuilt, so a switch is an
 * instant snap. With "tabs animation" on, only the blur / zoom runs between the two pages.
 */
@Composable
internal fun <T : Enum<T>> KeepAliveTabs(
    page: T,
    all: List<T>,
    animate: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    val anim = rememberTabsAnimation()
    // Inside another kept-alive host (the Music sub-tabs), a hidden outer page keeps its inner ones hidden too.
    val outerVisible = LocalPageVisible.current
    val state = remember { TabState(page) }
    // Pages are built the first time they are opened, then kept.
    val created = remember { HashSet<T>().apply { add(page) } }
    var fresh = false
    if (state.to != page) {
        fresh = created.add(page)
        DebugLog.event("tabs", "switch ${state.to.name} -> ${page.name} newlyBuilt=$fresh tabsAnimation=${anim.on}")
        state.from = if (anim.on && animate) state.to else null
        state.to = page
    }
    val builtNow = fresh
    val progress = remember(page) { Animatable(if (state.from == null) 1f else 0f) }
    var finished by remember { mutableIntStateOf(0) }
    LaunchedEffect(page) {
        if (state.from != null) {
            // A page that is opened for the first time is built invisibly for two frames first.
            if (builtNow) {
                withFrameNanos {}
                withFrameNanos {}
            }
            DebugLog.event("tabs", "animation start ${anim.time.toInt()}ms blur=${anim.blur} zoom=${anim.zoom}")
            // Crossfade: stop as soon as the old page is fully gone. One by one: use all the time.
            val endAt = if (anim.style == TabsStyleOneByOne) 1f else easeDoneFraction()
            progress.animateTo(endAt, tween((anim.time * endAt).toInt(), easing = LinearEasing))
            progress.snapTo(1f)
            DebugLog.event("tabs", "animation end")
            state.from = null
            finished++
        }
    }
    // Read so the old page is hidden when the motion ends.
    finished.let {}
    val from = state.from
    CompositionLocalProvider(LocalEntranceOff provides true, LocalStillPages provides true) {
        Box(Modifier.fillMaxSize()) {
            all.forEach { p ->
                if (p in created) {
                    key(p.name) {
                        val isTarget = p == state.to
                        val leaving = p == from
                        val shown = isTarget || leaving
                        CompositionLocalProvider(LocalPageVisible provides (isTarget && outerVisible)) {
                            Box(
                                Modifier
                                    .layout { measurable, constraints ->
                                        if (shown) {
                                            val placeable = measurable.measure(constraints)
                                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                                        } else {
                                            // Hidden: not measured, drawn or hit-tested.
                                            layout(0, 0) {}
                                        }
                                    }.fillMaxSize()
                                    .graphicsLayer {
                                        val t = progress.value
                                        var amount = 0f
                                        if (t < 1f) {
                                            amount =
                                                if (anim.style == TabsStyleOneByOne) {
                                                    if (leaving) (t * 2f).coerceAtMost(1f) else ((1f - t) * 2f).coerceAtMost(1f)
                                                } else {
                                                    // Scaled so both pages reach their final look exactly at the end.
                                                    val e = (TabEase.transform(t) / EASE_DONE).coerceAtMost(1f)
                                                    if (leaving) e else 1f - e
                                                }
                                        }
                                        alpha = 1f - amount
                                        val scale = 1f + amount * anim.zoom / 100f * (if (leaving) 1f else -1f)
                                        scaleX = scale
                                        scaleY = scale
                                        val radius = amount * anim.blur.dp.toPx() * 1.73f
                                        renderEffect =
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5f) {
                                                BlurEffect(radius, radius, TileMode.Clamp)
                                            } else {
                                                null
                                            }
                                    },
                            ) {
                                DebugPageProbe(p.name, isTarget)
                                content(p)
                            }
                        }
                    }
                }
            }
        }
    }
}
