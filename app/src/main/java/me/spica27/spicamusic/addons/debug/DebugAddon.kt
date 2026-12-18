package me.spica27.spicamusic.addons.debug

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.navigation.DebugHistoryRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/**
 * Floating record button that writes what the app does (timing, CPU, GPU, tab switches) into a
 * text log. Not in AddonRegistry.all because it has its own screen (like Thumbnails).
 */
object DebugAddon : Addon {
    override val id = "debug_recorder"
    override val titleRes = R.string.dbg_title
    override val descriptionRes = R.string.dbg_desc
}

/** Row in the Add-ons list: the switch turns the button on, tapping the row opens the history. */
@Composable
fun DebugEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(DebugAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.dbg_title),
        subtitle = stringResource(R.string.dbg_desc),
        icon = Icons.Default.BugReport,
        onClick = { backStack.add(DebugHistoryRoute) },
        trailingContent = {
            Switch(
                checked = on,
                onCheckedChange = { scope.launch { manager.setEnabled(DebugAddon, it) } },
            )
        },
    )
}
