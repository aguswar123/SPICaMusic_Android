package me.spica27.spicamusic.addons.morph.liquid

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Liquid Morph, step 1: the host layer.
 *
 * One host sits at the very top of the app. Later steps draw the open Morph menu here, with the
 * Liquid glass v2 library (Kyant backdrop) as a normal Compose layer, so there is no window overlay.
 * The host also owns a backdrop of the whole app, which is only recorded while a menu is open,
 * so it costs nothing when idle.
 *
 * This step only adds the host. Nothing uses it yet and nothing changes on screen.
 */
@Stable
internal class LiquidMorphHostState(
  /** The whole app, as glass backdrop for the open menu. */
  val backdrop: LayerBackdrop,
) {
  /** True while a menu is open: only then the app is recorded into [backdrop]. */
  var recording by mutableStateOf(false)
}

/** The host of the current composition, or null outside [AddonLiquidMorphHost]. */
internal val LocalLiquidMorphHost = staticCompositionLocalOf<LiquidMorphHostState?> { null }

@Composable
fun AddonLiquidMorphHost(content: @Composable () -> Unit) {
  val backdrop = rememberLayerBackdrop()
  val state = remember(backdrop) { LiquidMorphHostState(backdrop) }
  CompositionLocalProvider(LocalLiquidMorphHost provides state) {
    Box(Modifier.fillMaxSize()) {
      Box(
        Modifier
          .fillMaxSize()
          .then(if (state.recording) Modifier.layerBackdrop(backdrop) else Modifier),
      ) {
        content()
      }
      // Later steps: the open menu is drawn here, above the whole app.
    }
  }
}
