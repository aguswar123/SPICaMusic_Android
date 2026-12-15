@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.mainscreen

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/**
 * Progressive Haze blur behind the top bar and the bottom bar of the Main screen UI.
 * Off by default. Listed in the Main screen UI menu, not in AddonRegistry.all.
 */
object HazeBarsAddon : Addon {
    override val id = "main_screen_haze_bars"
    override val titleRes = R.string.hbars_switch
    override val descriptionRes = R.string.hbars_desc
    override val defaultEnabled = false
}

private enum class HazeOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String,
) {
    Blur("blur", R.string.hbars_blur, 0f, 40f, 20f, "dp"),
    Fade("fade", R.string.hbars_fade, 0f, 120f, 48f, "dp"),
    Pos("pos", R.string.hbars_pos, -40f, 60f, 0f, "dp"),
    Tint("tint", R.string.hbars_tint, 0f, 60f, 28f, "%"),
    ;

    private val keyId = id

    fun key(side: String) = stringPreferencesKey("haze_bars_${side}_$keyId")
}

private val LinkKey = stringPreferencesKey("haze_bars_link")
private const val SideTop = "top"
private const val SideBottom = "bottom"
private val MinSolid = 16.dp

@Immutable
internal data class HazeValues(
    val blur: Float,
    val fade: Float,
    val pos: Float,
    val tint: Float,
)

/** Everything the Main screen needs: switch state, the shared Haze state and both value sets. */
@Immutable
internal class HazeBars(
    val active: Boolean,
    val state: HazeState,
    val top: HazeValues,
    val bottom: HazeValues,
)

@Composable
private fun rememberHazeValues(side: String): HazeValues {
    val prefs = koinInject<PreferencesManager>()
    val v =
        HazeOpt.entries.map { opt ->
            val flow = remember(side, opt) { prefs.getFloat(opt.key(side), opt.default) }
            flow.collectAsStateWithLifecycle(initialValue = opt.default).value
        }
    return HazeValues(blur = v[0], fade = v[1], pos = v[2], tint = v[3])
}

@Composable
internal fun rememberHazeBars(): HazeBars {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(HazeBarsAddon) }
    val active by flow.collectAsStateWithLifecycle(initialValue = false)
    val state = rememberHazeState()
    val top = rememberHazeValues(SideTop)
    val bottom = rememberHazeValues(SideBottom)
    return remember(active, state, top, bottom) { HazeBars(active, state, top, bottom) }
}

/** Marks the pages as the picture that the bars blur. No-op while the add-on is off. */
internal fun Modifier.hazeBarsSource(bars: HazeBars): Modifier =
    if (bars.active) hazeSource(bars.state) else this

/**
 * The two blur bands. Drawn above the pages and below the real bars, so icons stay sharp.
 * [topBase] / [bottomBase] are the heights of the bars (top without the status bar).
 */
@Composable
internal fun HazeBarLayers(
    bars: HazeBars,
    topBase: Dp,
    bottomBase: Dp,
) {
    if (!bars.active) return
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val chrome = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize()) {
        HazeBand(bars.state, bars.top, chrome, statusTop + topBase, true, Modifier.align(Alignment.TopCenter))
        HazeBand(bars.state, bars.bottom, chrome, maxOf(bottomBase, navBottom), false, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun HazeBand(
    state: HazeState,
    v: HazeValues,
    chrome: Color,
    base: Dp,
    top: Boolean,
    modifier: Modifier,
) {
    // Position only widens or narrows the blur. The band always starts at the screen edge.
    val solid = maxOf(base + v.pos.dp, MinSolid)
    val fade = v.fade.dp
    val density = LocalDensity.current
    val solidPx = with(density) { solid.toPx() }
    val fadePx = with(density) { fade.toPx() }
    // One single Haze layer. Full blur on the solid part, then one smooth fade to nothing.
    val style =
        remember(v.blur, v.tint, chrome, top, solidPx, fadePx) {
            val gradient =
                when {
                    fadePx <= 0f -> null
                    top ->
                        HazeProgressive.verticalGradient(
                            startY = solidPx,
                            endY = solidPx + fadePx,
                            startIntensity = 1f,
                            endIntensity = 0f,
                        )
                    else ->
                        HazeProgressive.verticalGradient(
                            startY = 0f,
                            endY = fadePx,
                            startIntensity = 0f,
                            endIntensity = 1f,
                        )
                }
            bandStyle(v.blur, v.tint, chrome, gradient)
        }
    Box(
        modifier
            .fillMaxWidth()
            .height(solid + fade)
            .hazeBlur(
                input = HazeInput.Sources(state),
                style = style,
                performanceMode = HazePerformanceMode.Balanced,
            ),
    )
}

private fun bandStyle(
    blur: Float,
    tint: Float,
    chrome: Color,
    prog: HazeProgressive?,
): HazeBlurStyle =
    HazeBlurStyle {
        blurRadius(blur.coerceAtLeast(1f).dp)
        noiseFactor(0f)
        backgroundColor(Color.Transparent)
        colorEffects(listOf(HazeColorEffect.tint(chrome.copy(alpha = tint / 100f))))
        fallbackColorEffect(HazeColorEffect.tint(chrome.copy(alpha = 0.8f)))
        if (prog != null) progressive(prog)
    }

/** Settings card in the Main screen UI menu: switch, link, and sliders for each bar. */
@Composable
internal fun HazeBarsSettingsCard() {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(HazeBarsAddon).collectAsStateWithLifecycle(initialValue = false)
    val link by prefs.getFloat(LinkKey, 0f).collectAsStateWithLifecycle(initialValue = 0f)
    val linked = link > 0.5f
    val top = rememberHazeValues(SideTop)
    val bottom = rememberHazeValues(SideBottom)

    fun HazeValues.of(opt: HazeOpt) =
        when (opt) {
            HazeOpt.Blur -> blur
            HazeOpt.Fade -> fade
            HazeOpt.Pos -> pos
            HazeOpt.Tint -> tint
        }

    AboutSectionCard(title = stringResource(R.string.hbars_group)) {
        AboutRow(
            title = stringResource(R.string.hbars_switch),
            subtitle = stringResource(R.string.hbars_desc),
            icon = Icons.Default.Menu,
            onClick = { scope.launch { manager.setEnabled(HazeBarsAddon, !on) } },
            trailingContent = {
                Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(HazeBarsAddon, it) } })
            },
        )
        AboutRow(
            title = stringResource(R.string.hbars_link),
            subtitle = stringResource(R.string.hbars_link_desc),
            icon = Icons.Default.Menu,
            onClick = {
                scope.launch {
                    prefs.setFloat(LinkKey, if (linked) 0f else 1f)
                    if (!linked) HazeOpt.entries.forEach { prefs.setFloat(it.key(SideBottom), top.of(it)) }
                }
            },
            trailingContent = {
                Switch(
                    checked = linked,
                    onCheckedChange = { c ->
                        scope.launch {
                            prefs.setFloat(LinkKey, if (c) 1f else 0f)
                            if (c) HazeOpt.entries.forEach { prefs.setFloat(it.key(SideBottom), top.of(it)) }
                        }
                    },
                )
            },
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            listOf(SideTop to top, SideBottom to bottom).forEach { (side, values) ->
                Text(
                    stringResource(if (side == SideTop) R.string.hbars_top else R.string.hbars_bottom),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
                HazeOpt.entries.forEach { opt ->
                    key(side, opt) {
                        var drag by remember { mutableStateOf<Float?>(null) }
                        val value = drag ?: values.of(opt)
                        Text("${stringResource(opt.label)}: ${value.roundToInt()} ${opt.unit}")
                        Slider(
                            value = value,
                            onValueChange = { drag = it.roundToInt().toFloat() },
                            valueRange = opt.min..opt.max,
                            onValueChangeFinished = {
                                val end = drag
                                if (end != null) {
                                    scope.launch {
                                        prefs.setFloat(opt.key(side), end)
                                        if (linked) {
                                            prefs.setFloat(opt.key(if (side == SideTop) SideBottom else SideTop), end)
                                        }
                                        drag = null
                                    }
                                }
                            },
                        )
                    }
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        listOf(SideTop, SideBottom).forEach { s ->
                            HazeOpt.entries.forEach { prefs.setFloat(it.key(s), it.default) }
                        }
                    }
                },
            ) { Text(stringResource(R.string.hbars_reset)) }
        }
    }
}
