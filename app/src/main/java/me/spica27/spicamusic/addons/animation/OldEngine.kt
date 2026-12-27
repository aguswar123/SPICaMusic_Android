package me.spica27.spicamusic.addons.animation

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

internal val OldEngineOnKey = stringPreferencesKey("old_engine_on")
internal val SimpleFadeOnKey = stringPreferencesKey("old_engine_fade_on")
internal val SimpleFadeTimeKey = stringPreferencesKey("old_engine_fade_time")
internal val SimpleFadeZoomKey = stringPreferencesKey("old_engine_fade_zoom")
internal val SimpleFadeBlurOnKey = stringPreferencesKey("old_engine_fade_blur_on")
internal val SimpleFadeBlurKey = stringPreferencesKey("old_engine_fade_blur")

internal val CircleOnKey = stringPreferencesKey("circle_open_on")
internal val CircleSoftKey = stringPreferencesKey("circle_open_soft")
internal val CircleOpenKey = stringPreferencesKey("circle_open_time")
internal val CircleCloseKey = stringPreferencesKey("circle_close_time")
internal val CircleFadeKey = stringPreferencesKey("circle_open_fade")
internal val CircleCloseStyleKey = stringPreferencesKey("circle_close_style")

/** How a page closes: back into its opening spot, into the last touch, or the old page grows. */
internal const val CircleCloseToSpot = 0
internal const val CircleCloseToTouch = 1
internal const val CircleCloseGrow = 2

private val CircleEase = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/** The curve of the tabs animation. */
private val FadeEase = CubicBezierEasing(0.22f, 0.8f, 0.24f, 1f)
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
    // Fade and blur, like the tabs animation; the values above are then not used.
    val fade: Boolean = true,
    val fadeTime: Float = 400f,
    val fadeZoom: Float = 3f,
    val fadeBlurOn: Boolean = false,
    val fadeBlur: Float = 16f,
    // Circle open: a page grows out of the tap. While on, it replaces the styles above.
    val circle: Boolean = false,
    val circleSoft: Float = 60f,
    val circleOpen: Float = 350f,
    val circleClose: Float = 300f,
    val circleFade: Boolean = true,
    val circleCloseStyle: Int = CircleCloseToSpot,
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
        fadeTime = rememberTabsValue(SimpleFadeTimeKey, d.fadeTime),
        fadeZoom = rememberTabsValue(SimpleFadeZoomKey, d.fadeZoom),
        fadeBlurOn = rememberTabsValue(SimpleFadeBlurOnKey, 0f) > 0.5f,
        fadeBlur = rememberTabsValue(SimpleFadeBlurKey, d.fadeBlur),
        circle = rememberTabsValue(CircleOnKey, 0f) > 0.5f,
        circleSoft = rememberTabsValue(CircleSoftKey, d.circleSoft),
        circleOpen = rememberTabsValue(CircleOpenKey, d.circleOpen),
        circleClose = rememberTabsValue(CircleCloseKey, d.circleClose),
        circleFade = rememberTabsValue(CircleFadeKey, 1f) > 0.5f,
        circleCloseStyle = rememberTabsValue(CircleCloseStyleKey, 0f).toInt(),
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
    private var previousTop: Route? = null

    // Where the last finger went down, and for each open page the spot it grew from.
    private var lastTap = Offset.Unspecified

    // The newest finger position (also while moving and lifting), and the one kept for closing.
    private var lastTouch = Offset.Unspecified
    private var closeSpot = Offset.Unspecified
    private var lastTouchTime = 0L
    private var lastDownAtEdge = false
    private var lastDepth = 0
    private val origins = mutableMapOf<Route, Offset>()

    /** Watches taps without using them up. Put it on a Box around the whole screen, bars too. */
    val tapTracker: Modifier =
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.firstOrNull { it.changedToDownIgnoreConsumed() }?.let {
                        lastTap = it.position
                        // A finger that lands on a side edge is usually the system back swipe.
                        val edge = 32.dp.toPx()
                        lastDownAtEdge = it.position.x < edge || it.position.x > size.width - edge
                    }
                    event.changes.firstOrNull()?.let {
                        lastTouch = it.position
                        lastTouchTime = SystemClock.uptimeMillis()
                    }
                }
            }
        }

    // The home page is kept outside NavDisplay, which would throw it away while another page
    // covers it. Its Navigation entry stays empty and only hands over the animation.
    private var hosting by mutableStateOf(false)
    private var homeEffect by mutableStateOf<Modifier?>(null)
    private var homePresence by mutableStateOf<State<Float>?>(null)

    fun update(active: Boolean, config: OldEngineConfig, newTop: Route?, depth: Int) {
        this.active = active && (config.on || config.circle)
        this.config = config
        hosting = this.active
        if (newTop != top) {
            previousTop = top
            top = newTop
            // A shorter stack means going back. Anything else opens a page from the last tap.
            if (depth < lastDepth) {
                // A back swipe, or no recent touch (navigation bar buttons), has no spot of its
                // own: it stays unspecified and the Back button is used.
                val real = !lastDownAtEdge && SystemClock.uptimeMillis() - lastTouchTime < 600L
                closeSpot = if (real) lastTouch else Offset.Unspecified
            } else if (newTop != null) {
                origins[newTop] = lastTap
            }
            // Debug recorder hook: marks where an open or close animation starts.
            DebugLog.event("nav", "page ${newTop?.javaClass?.simpleName}")
        }
        lastDepth = depth
    }

    fun forward(): ContentTransform? = start(top)

    fun back(): ContentTransform? = start(previousTop)

    fun predictiveBack(): ContentTransform? = start(top)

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
                    } else if (config.circle) {
                        val time = if (front == top) config.circleOpen else config.circleClose
                        tween(durationMillis = time.toInt(), easing = CircleEase)
                    } else if (config.fade) {
                        // Linear here: the curve is applied where the page is drawn.
                        tween(durationMillis = config.fadeTime.toInt(), easing = LinearEasing)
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
                // The page shows through a growing circle; its soft rim fades out.
                config.circle && moving == route ->
                    Modifier
                        .graphicsLayer {
                            val p = presence.value.coerceIn(0f, 1f)
                            // With the growing style, the closing page only gets a hole.
                            val hole =
                                transition.targetState != EnterExitState.Visible &&
                                    config.circleCloseStyle == CircleCloseGrow
                            alpha = if (config.circleFade && !hole) (p * 2.5f).coerceAtMost(1f) else 1f
                            if (p < 1f) compositingStrategy = CompositingStrategy.Offscreen
                        }.drawWithContent {
                            val p = presence.value.coerceIn(0f, 1f)
                            drawContent()
                            if (p < 1f) {
                                // Read from this page's own transition: it is leaving or arriving.
                                val closing = transition.targetState != EnterExitState.Visible
                                // The previous page growing over this one looks the same as a
                                // growing hole here, with that page underneath.
                                val hole = closing && config.circleCloseStyle == CircleCloseGrow
                                val tap =
                                    if (closing && config.circleCloseStyle != CircleCloseToSpot) {
                                        when {
                                            closeSpot != Offset.Unspecified -> closeSpot
                                            BackButtonSpot.center != Offset.Unspecified -> BackButtonSpot.center
                                            // No bottom bar: the Back arrow at the top left.
                                            else -> Offset(32.dp.toPx(), 56.dp.toPx())
                                        }
                                    } else {
                                        origins[route] ?: Offset.Unspecified
                                    }
                                val at = if (tap == Offset.Unspecified) center else tap
                                val far = hypot(max(at.x, size.width - at.x), max(at.y, size.height - at.y))
                                val soft = config.circleSoft.dp.toPx()
                                val grown = if (hole) 1f - p else p
                                val outer = grown * (far + soft)
                                val radius = outer + 1f
                                val solid = (max(0f, outer - soft) / radius).coerceIn(0f, 1f)
                                val strength =
                                    if (hole && config.circleFade) (grown * 2.5f).coerceAtMost(1f) else 1f
                                val inside = Color.Black.copy(alpha = strength)
                                drawRect(
                                    brush =
                                        Brush.radialGradient(
                                            0f to inside,
                                            solid to inside,
                                            1f to Color.Transparent,
                                            center = at,
                                            radius = radius,
                                        ),
                                    blendMode = if (hole) BlendMode.DstOut else BlendMode.DstIn,
                                )
                            }
                        }
                // The page behind the circle stays as it is.
                config.circle -> Modifier
                // Both pages together: the old one fades and grows, the new one fades in.
                config.fade ->
                    Modifier.graphicsLayer {
                        val p = presence.value.coerceIn(0f, 1f)
                        val leaving = transition.targetState != EnterExitState.Visible
                        // How far this page is from its resting look: 0 = sharp and solid.
                        val amount = if (leaving) FadeEase.transform(1f - p) else 1f - FadeEase.transform(p)
                        alpha = 1f - amount
                        val scale = 1f + amount * config.fadeZoom / 100f * (if (leaving) 1f else -1f)
                        scaleX = scale
                        scaleY = scale
                        val radius = amount * config.fadeBlur.dp.toPx() * 1.73f
                        if (config.fadeBlurOn && radius > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                        } else {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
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
