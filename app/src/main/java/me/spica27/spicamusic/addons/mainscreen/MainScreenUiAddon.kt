package me.spica27.spicamusic.addons.mainscreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager

/**
 * Replaces the whole original home screen (tabs, bottom bar, mini player) with a blank
 * canvas and a floating settings button. Not listed in AddonRegistry.all because it has
 * its own menu screen (like Audio features).
 */
object MainScreenUiAddon : Addon {
    override val id = "main_screen_ui"
    override val titleRes = R.string.main_ui_title
    override val descriptionRes = R.string.main_ui_desc
}

internal val FabXKey = stringPreferencesKey("main_ui_fab_x")
internal val FabYKey = stringPreferencesKey("main_ui_fab_y")

/**
 * true = add-on active, false = off, null = not loaded yet (show a blank frame instead of
 * flashing the original home).
 */
@Composable
fun rememberMainScreenUiActive(): Boolean? {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(MainScreenUiAddon).map<Boolean, Boolean?> { it } }
    val state by flow.collectAsStateWithLifecycle(initialValue = null)
    return state
}

/** Hook target for HomeScene.kt. [ready] false = just a blank frame. */
@Composable
fun MainScreenUiHome(ready: Boolean) {
    if (!ready) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    } else {
        MainScreenUiCanvas()
    }
}
