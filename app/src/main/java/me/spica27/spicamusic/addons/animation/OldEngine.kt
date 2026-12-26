package me.spica27.spicamusic.addons.animation

import androidx.compose.runtime.DisposableEffect
import android.os.Build
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.navigation.ScreenRoute
import kotlin.math.pow

internal val OldEngineOnKey = stringPreferencesKey("old_engine_on")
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

    fun update(active: Boolean, config: OldEngineConfig, newTop: Route?) {
        this.active = active && config.on
        this.config = config
        if (newTop != top) {
            previousTop = top
            top = newTop
        }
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
                    Layer(key) { entry.Content() }
                }
            } else {
                entry
            }
        }

    @Composable
    private fun Layer(
        route: Route,
        content: @Composable () -> Unit,
    ) {
        val transition = LocalNavAnimatedContentScope.current.transition
        val presence =
            transition.animateFloat(
                transitionSpec = {
                    if (front == null) {
                        snap()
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

        // Heavy page parts wait while this is true.
        val arriving by
            remember(transition, presence) {
                derivedStateOf { transition.currentState == EnterExitState.PreEnter && presence.value < 0.995f }
            }

        // Counted for PageMotion while this page is opening or closing with this engine.
        if (front != null && transition.currentState != transition.targetState) {
            DisposableEffect(transition) {
                PageMotion.running++
                onDispose { PageMotion.running-- }
            }
        }

        val moving = front
        // Only drawn while moving, so a resting page looks as it always did.
        val backdrop = MaterialTheme.colorScheme.background
        val effect =
            when (moving) {
                null -> Modifier
                route ->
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

        Box(Modifier.fillMaxSize().then(effect), propagateMinConstraints = true) {
            CompositionLocalProvider(LocalPageArriving provides arriving, content = content)
        }
    }
}

@Composable
internal fun rememberOldEngine(): Triple<OldEngine, Boolean, OldEngineConfig> {
    val engine = remember { OldEngine() }
    val active = rememberMainScreenUiActive() == true
    return Triple(engine, active, rememberOldEngineConfig())
}
