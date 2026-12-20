package me.spica27.spicamusic.addons.topbar

import me.spica27.spicamusic.addons.core.collectWarm
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.navigation.PopupAnchor
import org.koin.compose.koinInject

/**
 * Top bar of the new main screen: left circle, middle text, right circle. It stays in place and
 * only its content changes with the tab. While it is on, the original page headers are hidden.
 */
object TopBarAddon : Addon {
    override val id = "main_screen_top_bar"
    override val titleRes = R.string.tbar_title
    override val descriptionRes = R.string.tbar_desc
    override val defaultEnabled = true
}

internal enum class TopOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String,
) {
    Height("height", R.string.tbar_height, 40f, 64f, 48f, "dp"),
    Icon("icon", R.string.tbar_icon, 16f, 30f, 24f, "dp"),
    TextSize("text_size", R.string.tbar_text_size, 60f, 300f, 100f, "%"),
    Side("side", R.string.tbar_side, 6f, 28f, 16f, "dp"),
    TopGap("top_gap", R.string.tbar_top_gap, 0f, 24f, 8f, "dp"),
    Gap("gap", R.string.tbar_gap, 4f, 20f, 8f, "dp"),
    Round("round", R.string.tbar_round, 0f, 100f, 100f, "%"),
    Time("time", R.string.tbar_time, 120f, 700f, 320f, "ms"),
    ;

    val key = stringPreferencesKey("top_bar_$id")
}

internal const val AnimFade = "fade"
internal const val AnimSlide = "slide"
internal const val AnimPop = "pop"
internal val TopAnimKey = stringPreferencesKey("top_bar_anim")
internal val TopUpperKey = booleanPreferencesKey("top_bar_upper")

// Last known sizes, so the space under the bar does not jump when a page comes back.
private val lastTopValues = HashMap<TopOpt, Float>()

@Composable
internal fun rememberTopValues(): Map<TopOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return TopOpt.entries.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        val value = flow.collectAsStateWithLifecycle(initialValue = lastTopValues[opt] ?: opt.default).value
        lastTopValues[opt] = value
        value
    }
}

/** Things the top bar tells the original pages to do. Each request is cleared by the page. */
@Stable
class TopBarControls(
    private val view: MutableIntState,
) {
    /** Music page view: 0 = Songs, 1 = Albums, 2 = Artists. */
    var musicView: Int
        get() = view.intValue
        set(value) {
            view.intValue = value
        }

    var searchRequested by mutableStateOf(false)

    /** The Music page tells the bar that its search is open. The bar shows a text field then. */
    var searching by mutableStateOf(false)

    /** Text typed in the bar. The Music page filters its lists with it. */
    var query by mutableStateOf("")

    var closeSearchRequested by mutableStateOf(false)

    /** Right button of the Music tab: open search, or close it when it is open. */
    fun toggleSearch() {
        if (searching) closeSearchRequested = true else searchRequested = true
    }
    var sortRequest by mutableStateOf<PopupAnchor?>(null)
}

/** What the original pages read. [active] false = show the original headers. */
@Immutable
class TopBarHost(
    val ready: Boolean,
    val active: Boolean,
    /** Space the pages keep free under the bar (not counting the status bar). */
    val contentTop: Dp,
    val controls: TopBarControls,
)

val LocalTopBarHost =
    staticCompositionLocalOf { TopBarHost(true, false, 0.dp, TopBarControls(mutableIntStateOf(0))) }

@Composable
fun rememberTopBarHost(viewState: MutableIntState = rememberSaveable { mutableIntStateOf(0) }): TopBarHost {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(TopBarAddon).map<Boolean, Boolean?> { it } }
    val active by flow.collectWarm("warm_top_bar", null)
    val v = rememberTopValues()
    val controls = remember(viewState) { TopBarControls(viewState) }
    val top = (v.getValue(TopOpt.TopGap) + v.getValue(TopOpt.Height) + 8f).dp
    return remember(active, top, controls) { TopBarHost(active != null, active == true, top, controls) }
}
