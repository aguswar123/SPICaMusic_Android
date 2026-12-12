package me.spica27.spicamusic.addons.morph.liquid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.MorphAddon
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

/** One open-menu request: where the trigger is (window pixels), what to show, what to do on select. */
class MorphLiquidRequest(
    val anchor: Rect,
    val items: List<GlassMenuItemRecord>,
    val tint: Int,
    val onSelect: (String) -> Unit,
)

/** Which menu is open. Shared by every Morph trigger through [LocalMorphLiquid]. */
@Stable
class MorphLiquidController {
    var request by mutableStateOf<MorphLiquidRequest?>(null)
        private set

    fun open(value: MorphLiquidRequest) {
        request = value
    }

    fun close() {
        request = null
    }
}

/**
 * Liquid morph state for the whole app.
 * [rendererOn] = Morph add-on on and "Liquid glass v2 renderer" on (Compose menu).
 * [liquidOn] = also Liquid glass v2 master + "Use on Morph" on (real glass; otherwise a plain fill).
 */
@Stable
class MorphLiquid(
    val controller: MorphLiquidController,
    val backdrop: LayerBackdrop,
    val rendererOn: Boolean,
    val liquidOn: Boolean,
)

val LocalMorphLiquid = staticCompositionLocalOf<MorphLiquid?> { null }

@Composable
fun rememberMorphLiquid(): MorphLiquid {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(MorphAddon) }
    val active by flow.collectAsStateWithLifecycle(initialValue = false)
    val v = rememberGlassValues(listOf(GlassOpt.Enabled, GlassOpt.OnMorph, GlassOpt.MorphV2))
    val controller = remember { MorphLiquidController() }
    val backdrop = rememberLayerBackdrop()
    val renderer = active && v.getValue(GlassOpt.MorphV2) > 0.5f
    val liquid = renderer && v.getValue(GlassOpt.Enabled) > 0.5f && v.getValue(GlassOpt.OnMorph) > 0.5f
    return remember(controller, backdrop, renderer, liquid) { MorphLiquid(controller, backdrop, renderer, liquid) }
}

/** Records the page into the backdrop layer, only while real glass is needed (so no cost otherwise). */
fun Modifier.morphBackdropSource(morph: MorphLiquid): Modifier =
    if (morph.liquidOn) layerBackdrop(morph.backdrop) else this
