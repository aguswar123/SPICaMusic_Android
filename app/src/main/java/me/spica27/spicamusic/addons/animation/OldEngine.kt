package me.spica27.spicamusic.addons.animation

import android.os.Build
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.addons.mainscreen.placedIf
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.ui.home.HomeScreen
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.navigation.ScreenRoute
import kotlin.math.pow

internal val OldEngineOnKey = stringPreferencesKey("old_engine_on")
internal val SimpleFadeOnKey = stringPreferencesKey("old_engine_fade_on")
internal val SimpleFadeOpenKey = stringPreferencesKey("old_engine_fade_open")
internal val SimpleFadeCloseKey = stringPreferencesKey("old_engine_fade_close")
internal val OldEngineStiffnessKey = stringPreferencesKey("old_engine_stiffness")
internal val OldEngineDampingKey = stringPreferencesKey("old_engine_damping")
internal val OldEngineStartKey = stringPreferencesKey("old_engine_start")
internal val OldEngineCornerKey = stringPreferencesKey("old_engine_corner")
internal val OldEngineShadowKey = stringPreferencesKey("old_engine_shadow")
internal val OldEngineBehindKey = stringPreferencesKey("old_engine_behind")
internal val OldEngineShiftKey = stringPreferencesKey("old_engine_shift")
internal val OldEngineBlurOnKey = stringPreferencesKey("old_engine_blur_on")
internal val OldEngineBlurKey = stringPreferencesKey("old_engine_blur")

/** Defaults are the values of the old navkit engine. */
internal data class OldEngineConfig(
    val on: Boolean = true,
    val stiffness: Float = 300f,
    val damping: Float = 100f,
    val start: Float = 50f,
    val corner: Float = 28f,
    val shadow: Float = 20f,
    // The old code set 74 % here but then overwrote it, so the screen behind never shrank.
    val behind: Float = 100f,
    val shift: Float = 6f,
    val blurOn: Boolean = true,
    val blur: Float = 24f,
    // Simple fade: both pages only change transparency; the values above are then not used.
    val fade: Boolean = true,
    val fadeOpen: Float = 180f,
    val fadeClose: Float = 140f,
)

@Composable
internal fun rememberOldEngineConfig(): OldEngineConfig {
    val d = OldEngineConfig()
    return OldEngineConfig(
        on = rememberTabsValue(OldEngineOnKey, 1f) > 0.5f,
        stiffness = rememberTabsValue(OldEngineStiffnessKey, d.stiffness),
        damping = rememberTabsValue(OldEngineDampingKey, d.damping),
        start = rememberTabsValue(OldEngineStartKey, d.start),
        corner = rememberTabsValue(OldEngineCornerKey, d.corner),
        shadow = rememberTabsValue(OldEngineShadowKey, d.shadow),
        behind = rememberTabsValue(OldEngineBehindKey, d.behind),
        shift = rememberTabsValue(OldEngineShiftKey, d.shift),
        blurOn = rememberTabsValue(OldEngineBlurOnKey, 1f) > 0.5f,
        blur = rememberTabsValue(OldEngineBlurKey, d.blur),
        fade = rememberTabsValue(SimpleFadeOnKey, 1f) > 0.5f,
        fadeOpen = rememberTabsValue(SimpleFadeOpenKey, d.fadeOpen),
        fadeClose = rememberTabsValue(SimpleFadeCloseKey, d.fadeClose),
    )
}

/**
 * The old stack transition for every full page, on Navigation3.
 * NavDisplay only keeps both pages alive; every visual is drawn by [Layer].
 */
internal class OldEngine {
    private var config by mutableStateOf(OldEngineConfig())
    private var active = false

    /** The page that is opening or closing, or null when this engine is not used. */
    private var front by mutableStateOf<Route?>(null)
    private var top: Route? = null
    private var closing = false
    private var previousTop: Route? = null

    // The home page is kept outside NavDisplay, which would throw it away while another page
    // covers it. Its Navigation entry stays empty and only hands over the animation.
    private var hosting by mutableStateOf(false)
    private var homeEffect by mutableStateOf<Modifier?>(null)
    private var homePresence by mutableStateOf<State<Float>?>(null)

    fun update(active: Boolean, config: OldEngineConfig, newTop: Route?) {
        this.active = active && config.on
        this.config = config
        hosting = this.active
        if (newTop != top) {
            previousTop = top
            top = newTop
            // Debug recorder hook: marks where an open or close animation starts.
            DebugLog.event("nav", "page ${newTop?.javaClass?.simpleName}")
        }
    }

    fun forward(): ContentTransform? {
        closing = false
        return start(top)
    }

    fun back(): ContentTransform? {
        closing = true
        return start(previousTop)
    }

    fun predictiveBack(): ContentTransform? {
        closing = true
        return start(top)
    }

    private fun start(route: Route?): ContentTransform? {
        front = route.takeIf { active }
        return if (front == null) null else EnterTransition.None togetherWith ExitTransition.None
    }

    fun wrap(base: (Route) -> NavEntry<Route>): (Route) -> NavEntry<Route> =
        { key ->
            val entry = base(key)
            if (key is ScreenRoute) {
                NavEntry<Route>(key = key, contentKey = entry.contentKey, metadata = entry.metadata) {
                    if (key is HomeRoute && hosting) {
                        Layer(key, hosted = true) {}
                    } else {
                        Layer(key) { entry.Content() }
                    }
                }
            } else {
                entry
            }
        }

    @Composable
    private fun Layer(
        route: Route,
        hosted: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        val transition = LocalNavAnimatedContentScope.current.transition
        val presence =
            transition.animateFloat(
                transitionSpec = {
                    if (front == null) {
                        snap()
                    } else if (config.fade) {
                        tween(
                            durationMillis = (if (closing) config.fadeClose else config.fadeOpen).toInt(),
                            easing = if (closing) FastOutLinearInEasing else LinearOutSlowInEasing,
                        )
                    } else {
                        spring(
                            dampingRatio = config.damping / 100f,
                            stiffness = config.stiffness,
                            visibilityThreshold = 0.0005f,
                        )
                    }
                },
                label = "oldEngine",
            ) { if (it == EnterExitState.Visible) 1f else 0f }

        val moving = front
        // Only drawn while moving, so a resting page looks as it always did.
        val backdrop = MaterialTheme.colorScheme.background
        val effect =
            when {
                moving == null ->
                    Modifier.drawBehind {
                        if (transition.currentState != transition.targetState) drawRect(backdrop)
                    }
                // One transparency value per page, applied to its saved GPU picture.
                config.fade ->
                    Modifier.graphicsLayer {
                        alpha = presence.value.coerceIn(0f, 1f)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                moving == route ->
                    Modifier
                        .graphicsLayer {
                            val enter = presence.value
                            translationX = (1f - enter) * size.width
                            if (enter > 0f) {
                                val start = config.start / 100f
                                val scale = start + (1f - start) * enter
                                scaleX = scale
                                scaleY = scale
                                val radius = (config.corner * (1f - enter.pow(8))).coerceAtLeast(0f)
                                shape = RoundedCornerShape(radius.dp)
                                clip = enter < 1f
                                shadowElevation = (config.shadow * (1f - enter)).coerceAtLeast(0f)
                            }
                        }.drawBehind { if (presence.value < 1f) drawRect(backdrop) }
                else ->
                    Modifier.graphicsLayer {
                        val ahead = (1f - presence.value).coerceIn(0f, 1f)
                        val scale = 1f - (1f - config.behind / 100f) * ahead
                        scaleX = scale
                        scaleY = scale
                        translationX = -ahead * size.width * config.shift / 100f
                        val sigma = ahead * density * config.blur
                        if (config.blurOn && sigma > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = BlurEffect(sigma, sigma, TileMode.Clamp)
                        }
                    }
            }

        if (hosted) {
            DisposableEffect(presence) {
                homePresence = presence
                onDispose {
                    if (homePresence === presence) {
                        homePresence = null
                        homeEffect = null
                    }
                }
            }
            SideEffect { homeEffect = effect }
            Box(Modifier.fillMaxSize())
        } else {
            // The inner layer sits under the moving one: while the page moves, it is one saved
            // GPU picture, redrawn only when something on the page changes.
            Box(
                Modifier
                    .fillMaxSize()
                    .then(effect)
                    .graphicsLayer {
                        val p = presence.value
                        compositingStrategy =
                            if (p > 0f && p < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    },
                propagateMinConstraints = true,
            ) { content() }
        }
    }

    /**
     * The home page that stays alive. Put it in the same Box as NavDisplay, before it.
     * Under the pages while one opens or closes, on top (for touches) when home is at rest,
     * and not drawn at all while another page covers it.
     */
    @Composable
    fun HostedHome(atHome: Boolean) {
        if (!hosting) return
        var covered by remember { mutableStateOf(false) }
        if (!atHome) covered = true
        val settled by
            remember(atHome) {
                derivedStateOf { atHome && (homePresence?.value ?: if (covered) 0f else 1f) >= 1f }
            }
        if (settled && covered) SideEffect { covered = false }
        val entryAlive by remember { derivedStateOf { homePresence != null } }
        Box(
            Modifier
                .zIndex(if (settled) 1f else -1f)
                .fillMaxSize()
                .placedIf(settled || entryAlive)
                .then(homeEffect ?: Modifier)
                // Same saved picture for the home while it is under a moving page.
                .graphicsLayer {
                    compositingStrategy = if (settled) CompositingStrategy.Auto else CompositingStrategy.Offscreen
                },
            propagateMinConstraints = true,
        ) { HomeScreen() }
    }
}

@Composable
internal fun rememberOldEngine(): Triple<OldEngine, Boolean, OldEngineConfig> {
    val engine = remember { OldEngine() }
    val active = rememberMainScreenUiActive() == true
    return Triple(engine, active, rememberOldEngineConfig())
}
