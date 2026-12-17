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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/** True while the tab blur is on, so the items inside a page do not rise into place. */
val LocalEntranceOff = staticCompositionLocalOf { false }

internal val TabsOnKey = stringPreferencesKey("tabs_anim_on")
internal val TabsStyleKey = stringPreferencesKey("tabs_anim_style")
internal val TabsBlurKey = stringPreferencesKey("tabs_anim_blur")
internal val TabsTimeKey = stringPreferencesKey("tabs_anim_time")
internal val TabsZoomKey = stringPreferencesKey("tabs_anim_zoom")

internal const val TabsStyleTogether = 0
internal const val TabsStyleOneByOne = 1
internal const val TabsDefaultBlur = 16f
internal const val TabsDefaultTime = 400f
internal const val TabsDefaultZoom = 3f

@Immutable
internal data class TabsAnimation(
    val on: Boolean,
    val style: Int,
    val blur: Float,
    val time: Float,
    val zoom: Float,
)

// Last known values, so a returning screen does not start with the add-on briefly off.
private val lastValues = HashMap<String, Float>()

@Composable
internal fun rememberTabsValue(key: androidx.datastore.preferences.core.Preferences.Key<String>, default: Float): Float {
    val prefs = koinInject<PreferencesManager>()
    val value by remember(key) { prefs.getFloat(key, default) }
        .collectAsStateWithLifecycle(initialValue = lastValues[key.name] ?: default)
    lastValues[key.name] = value
    return value
}

@Composable
internal fun rememberTabsAnimation() =
    TabsAnimation(
        on = rememberTabsValue(TabsOnKey, 0f) > 0.5f,
        style = rememberTabsValue(TabsStyleKey, 0f).toInt(),
        blur = rememberTabsValue(TabsBlurKey, TabsDefaultBlur),
        time = rememberTabsValue(TabsTimeKey, TabsDefaultTime),
        zoom = rememberTabsValue(TabsZoomKey, TabsDefaultZoom),
    )

private class Pages<T>(var to: T) {
    var from: T? = null
    var switched = false
}

private val Ease = CubicBezierEasing(0.22f, 0.8f, 0.24f, 1f)

/**
 * Shows [page]; with the add-on on, the old page blurs away into the new one. The new page is
 * built invisibly for two frames before the motion starts.
 */
@Composable
internal fun <T : Any> BlurTabs(page: T, content: @Composable (T) -> Unit) {
    val anim = rememberTabsAnimation()
    val pages = remember { Pages(page) }
    // True when this screen was shown before: the person is coming back from an artist, album etc.
    var shownBefore by rememberSaveable { mutableStateOf(false) }
    val returning = remember { shownBefore }
    SideEffect { shownBefore = true }
    if (pages.to != page) {
        pages.switched = true
        pages.from = if (anim.on) pages.to else null
        pages.to = page
    }
    val progress = remember(page) { Animatable(if (pages.from == null) 1f else 0f) }
    var finished by remember { mutableIntStateOf(0) }
    LaunchedEffect(page) {
        if (pages.from != null) {
            withFrameNanos {}
            withFrameNanos {}
            progress.animateTo(1f, tween(anim.time.toInt(), easing = LinearEasing))
            pages.from = null
            finished++
        }
    }
    // Read so the old page is removed when the motion ends.
    finished.let {}
    val from = pages.from
    val appOff = LocalEntranceOff.current
    CompositionLocalProvider(LocalEntranceOff provides (appOff || anim.on || (returning && !pages.switched))) {
        Box(Modifier.fillMaxSize()) {
            listOfNotNull(from, pages.to).forEach { shown ->
                // Keyed by name, which stays the same after the app is restarted by the system.
                key((shown as? Enum<*>)?.name ?: shown) {
                    val leaving = shown == from
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val t = progress.value
                            var amount = 0f
                            var visible = 1f
                            if (t < 1f) {
                                // How far this page is from sharp: 0 = sharp, 1 = fully blurred.
                                amount =
                                    if (anim.style == TabsStyleOneByOne) {
                                        if (leaving) (t * 2f).coerceAtMost(1f) else ((1f - t) * 2f).coerceAtMost(1f)
                                    } else {
                                        if (leaving) Ease.transform(t) else 1f - Ease.transform(t)
                                    }
                                visible = 1f - amount
                            }
                            alpha = visible
                            val scale = 1f + amount * anim.zoom / 100f * (if (leaving) 1f else -1f)
                            scaleX = scale
                            scaleY = scale
                            // Same softness as the demo: the Android radius is wider than a CSS blur.
                            val radius = amount * anim.blur.dp.toPx() * 1.73f
                            renderEffect =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5f) {
                                    BlurEffect(radius, radius, TileMode.Clamp)
                                } else {
                                    null
                                }
                        },
                    ) {
                        content(shown)
                    }
                }
            }
        }
    }
}
