@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.navbar.StableNavigationBars
import me.spica27.spicamusic.addons.core.collectWarm
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
    Blur("blur", R.string.hbars_blur, 0f, 60f, 20f, "dp"),
    Tint("tint", R.string.hbars_tint, 0f, 100f, 55f, "%"),
    Noise("noise", R.string.hbars_noise, 0f, 40f, 10f, "%"),
    Height("height", R.string.hbars_height, -40f, 150f, 0f, "dp"),
    Progressive("progressive", R.string.hbars_progressive, 0f, 1f, 1f, ""),
    Start("start", R.string.hbars_start, 0f, 100f, 40f, "%"),
    End("end", R.string.hbars_end, 0f, 100f, 100f, "%"),
    ;

    private val keyId = id

    fun key(side: String) = stringPreferencesKey("haze_bars_${side}_$keyId")
}

private val LinkKey = stringPreferencesKey("haze_bars_link")
private val QualityKey = stringPreferencesKey("haze_bars_quality")
private val QualityScaleKey = stringPreferencesKey("haze_bars_quality_scale")
private const val QualityHigh = 0
private const val QualityBalanced = 1
private const val QualityPerformance = 2
private const val QualityCustom = 3
private const val DefaultScale = 45f

private const val SideTop = "top"
private const val SideBottom = "bottom"

private fun enabledKey(side: String) = stringPreferencesKey("haze_bars_${side}_enabled")

@Immutable
internal data class HazeValues(
    val enabled: Boolean,
    val blur: Float,
    val tint: Float,
    val noise: Float,
    val height: Float,
    val progressive: Boolean,
    val start: Float,
    val end: Float,
)

/** Everything the Main screen needs: switch state, the shared Haze state and both value sets. */
@Immutable
internal class HazeBars(
    val active: Boolean,
    val state: HazeState,
    val top: HazeValues,
    val bottom: HazeValues,
    val quality: Int,
    val scale: Float,
)

@Composable
private fun rememberHazeValues(side: String): HazeValues {
    val prefs = koinInject<PreferencesManager>()
    val enabled by remember(side) { prefs.getFloat(enabledKey(side), 1f) }.collectWarm(enabledKey(side).name, 1f)
    val v =
        HazeOpt.entries.map { opt ->
            val flow = remember(side, opt) { prefs.getFloat(opt.key(side), opt.default) }
            flow.collectWarm(opt.key(side).name, opt.default).value
        }
    return HazeValues(
        enabled = enabled > 0.5f,
        blur = v[0],
        tint = v[1],
        noise = v[2],
        height = v[3],
        progressive = v[4] > 0.5f,
        start = v[5],
        end = v[6],
    )
}

@Composable
internal fun rememberHazeBars(): HazeBars {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(HazeBarsAddon) }
    val active by flow.collectWarm("warm_haze_bars", false)
    val state = rememberHazeState()
    val top = rememberHazeValues(SideTop)
    val bottom = rememberHazeValues(SideBottom)
    val prefs = koinInject<PreferencesManager>()
    val quality by remember { prefs.getFloat(QualityKey, 0f) }.collectWarm(QualityKey.name, 0f)
    val scale by remember { prefs.getFloat(QualityScaleKey, DefaultScale) }.collectWarm(QualityScaleKey.name, DefaultScale)
    return remember(active, state, top, bottom, quality, scale) {
        HazeBars(active, state, top, bottom, quality.roundToInt(), scale)
    }
}

/** The Haze quality setting (Quality, Balanced, Performance or Custom resolution) as a Haze mode, for other screens that blur with this engine. */
@Composable
internal fun rememberHazeQualityMode(): HazePerformanceMode {
    val prefs = koinInject<PreferencesManager>()
    val quality by remember { prefs.getFloat(QualityKey, 0f) }.collectWarm(QualityKey.name, 0f)
    val scale by remember { prefs.getFloat(QualityScaleKey, DefaultScale) }.collectWarm(QualityScaleKey.name, DefaultScale)
    return when (quality.roundToInt()) {
        QualityBalanced -> HazePerformanceMode.Balanced
        QualityPerformance -> HazePerformanceMode.Performance
        QualityCustom -> HazePerformanceMode.Fixed(scale / 100f)
        else -> HazePerformanceMode.Quality
    }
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
    drawTop: Boolean = true,
    drawBottom: Boolean = true,
) {
    if (!bars.active) return
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = StableNavigationBars.asPaddingValues().calculateBottomPadding()
    val chrome = MaterialTheme.colorScheme.background
    val mode =
        when (bars.quality) {
            QualityBalanced -> HazePerformanceMode.Balanced
            QualityPerformance -> HazePerformanceMode.Performance
            QualityCustom -> HazePerformanceMode.Fixed(bars.scale / 100f)
            else -> HazePerformanceMode.Quality
        }
    Box(Modifier.fillMaxSize()) {
        if (drawTop && bars.top.enabled) {
            HazeBand(bars.state, bars.top, chrome, statusTop + topBase, true, mode, Modifier.align(Alignment.TopCenter))
        }
        if (drawBottom && bars.bottom.enabled) {
            HazeBand(bars.state, bars.bottom, chrome, maxOf(bottomBase, navBottom), false, mode, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** One single Haze layer. Height only makes the band taller or shorter, it never moves it. */
@Composable
internal fun HazeBand(
    state: HazeState,
    v: HazeValues,
    chrome: Color,
    base: Dp,
    top: Boolean,
    mode: HazePerformanceMode,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val heightPx = with(density) { base.toPx() } + v.height * density.density
    if (heightPx <= 0f) return
    val style =
        remember(v, chrome, top, heightPx) {
            val gradient =
                if (!v.progressive) {
                    null
                } else if (top) {
                    // Start and end are counted from the top edge.
                    val full = heightPx * v.start / 100f
                    val none = heightPx * v.end / 100f
                    HazeProgressive.verticalGradient(
                        easing = LinearEasing,
                        startY = full,
                        startIntensity = 1f,
                        endY = if (none > full) none else full + 1f,
                        endIntensity = 0f,
                    )
                } else {
                    // Start and end are counted from the bottom edge, Haze counts from the top.
                    val full = heightPx * (1f - v.start / 100f)
                    val none = heightPx * (1f - v.end / 100f)
                    HazeProgressive.verticalGradient(
                        easing = LinearEasing,
                        startY = none,
                        startIntensity = 0f,
                        endY = if (full > none) full else none + 1f,
                        endIntensity = 1f,
                    )
                }
            bandStyle(v.blur, v.tint, v.noise, chrome, gradient)
        }
    Box(
        modifier
            .fillMaxWidth()
            .height(with(density) { heightPx.toDp() })
            .hazeBlur(
                input = HazeInput.Sources(state),
                style = style,
                performanceMode = mode,
            ),
    )
}

private fun bandStyle(
    blur: Float,
    tint: Float,
    noise: Float,
    chrome: Color,
    prog: HazeProgressive?,
): HazeBlurStyle =
    HazeBlurStyle {
        blurRadius(blur.coerceAtLeast(1f).dp)
        noiseFactor(noise / 100f)
        backgroundColor(Color.Transparent)
        colorEffects(listOf(HazeColorEffect.tint(chrome.copy(alpha = tint / 100f))))
        fallbackColorEffect(HazeColorEffect.tint(chrome.copy(alpha = 0.8f)))
        if (prog != null) progressive(prog)
    }

/** Settings card in the Main screen UI menu: switches, link, and the same sliders for each bar. */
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
    val quality by remember { prefs.getFloat(QualityKey, 0f) }.collectWarm(QualityKey.name, 0f)
    val scale by remember { prefs.getFloat(QualityScaleKey, DefaultScale) }.collectWarm(QualityScaleKey.name, DefaultScale)

    fun HazeValues.of(opt: HazeOpt) =
        when (opt) {
            HazeOpt.Blur -> blur
            HazeOpt.Tint -> tint
            HazeOpt.Noise -> noise
            HazeOpt.Height -> height
            HazeOpt.Progressive -> if (progressive) 1f else 0f
            HazeOpt.Start -> start
            HazeOpt.End -> end
        }

    suspend fun copyTopToBottom() {
        HazeOpt.entries.forEach { prefs.setFloat(it.key(SideBottom), top.of(it)) }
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
                    if (!linked) copyTopToBottom()
                }
            },
            trailingContent = {
                Switch(
                    checked = linked,
                    onCheckedChange = { c ->
                        scope.launch {
                            prefs.setFloat(LinkKey, if (c) 1f else 0f)
                            if (c) copyTopToBottom()
                        }
                    },
                )
            },
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.hbars_quality), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    QualityHigh to R.string.hbars_quality_high,
                    QualityBalanced to R.string.hbars_quality_balanced,
                    QualityPerformance to R.string.hbars_quality_performance,
                    QualityCustom to R.string.hbars_quality_custom,
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = quality.roundToInt() == id,
                        onClick = { scope.launch { prefs.setFloat(QualityKey, id.toFloat()) } },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            if (quality.roundToInt() == QualityCustom) {
                var drag by remember { mutableStateOf<Float?>(null) }
                val value = drag ?: scale
                Text("${stringResource(R.string.hbars_quality_scale)}: ${value.roundToInt()} %")
                Slider(
                    value = value,
                    onValueChange = { drag = it.roundToInt().toFloat() },
                    valueRange = 10f..100f,
                    onValueChangeFinished = {
                        val end = drag
                        if (end != null) {
                            scope.launch {
                                prefs.setFloat(QualityScaleKey, end)
                                drag = null
                            }
                        }
                    },
                )
            }
            listOf(SideTop to top, SideBottom to bottom).forEach { (side, values) ->
                val other = if (side == SideTop) SideBottom else SideTop
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(if (side == SideTop) R.string.hbars_enabled_top else R.string.hbars_enabled_bottom),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = values.enabled,
                        onCheckedChange = { c -> scope.launch { prefs.setFloat(enabledKey(side), if (c) 1f else 0f) } },
                    )
                }
                HazeOpt.entries.forEach { opt ->
                    if ((opt == HazeOpt.Start || opt == HazeOpt.End) && !values.progressive) return@forEach
                    key(side, opt) {
                        if (opt == HazeOpt.Progressive) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(opt.label), modifier = Modifier.weight(1f))
                                Switch(
                                    checked = values.progressive,
                                    onCheckedChange = { c ->
                                        scope.launch {
                                            val x = if (c) 1f else 0f
                                            prefs.setFloat(opt.key(side), x)
                                            if (linked) prefs.setFloat(opt.key(other), x)
                                        }
                                    },
                                )
                            }
                        } else {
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
                                            if (linked) prefs.setFloat(opt.key(other), end)
                                            drag = null
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        prefs.setFloat(QualityKey, 0f)
                        prefs.setFloat(QualityScaleKey, DefaultScale)
                        listOf(SideTop, SideBottom).forEach { s ->
                            prefs.setFloat(enabledKey(s), 1f)
                            HazeOpt.entries.forEach { prefs.setFloat(it.key(s), it.default) }
                        }
                    }
                },
            ) { Text(stringResource(R.string.hbars_reset)) }
        }
    }
}
