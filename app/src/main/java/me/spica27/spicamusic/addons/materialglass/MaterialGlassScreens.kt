package me.spica27.spicamusic.addons.materialglass

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.MaterialGlassFabRoute
import me.spica27.spicamusic.ui.navigation.MaterialGlassMergeRoute
import me.spica27.spicamusic.ui.navigation.MaterialGlassRoute
import me.spica27.spicamusic.ui.navigation.MaterialGlassWindowRoute

/** Row in the add-on list. Off: a tap turns it on. On: a tap opens it. */
@Composable
fun MaterialGlassEntryRow() {
    val manager = rememberAddonManager()
    val on by manager.addonSwitch(MaterialGlassAddon)
        .collectAsStateWithLifecycle(initialValue = MaterialGlassAddon.defaultEnabled)
    val scope = rememberCoroutineScope()
    val backStack = LocalBackStack.current
    AboutRow(
        title = stringResource(R.string.material_glass_title),
        subtitle = stringResource(R.string.material_glass_desc),
        icon = Icons.Default.Extension,
        onClick = {
            if (on) {
                backStack.add(MaterialGlassRoute)
            } else {
                scope.launch { manager.setEnabled(MaterialGlassAddon, true) }
            }
        },
        trailingContent = {
            Switch(
                checked = on,
                onCheckedChange = { scope.launch { manager.setEnabled(MaterialGlassAddon, it) } },
            )
        },
    )
}

@Composable
fun MaterialGlassScreen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.material_glass_title)) {
        item(key = "material_glass_list") {
            AboutSectionCard(title = stringResource(R.string.material_glass_header)) {
                AboutRow(
                    title = stringResource(R.string.material_glass_merge_title),
                    subtitle = stringResource(R.string.material_glass_merge_desc),
                    icon = Icons.Default.Extension,
                    onClick = { backStack.add(MaterialGlassMergeRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.material_glass_fab_title),
                    subtitle = stringResource(R.string.material_glass_fab_desc),
                    icon = Icons.Default.Extension,
                    onClick = { backStack.add(MaterialGlassFabRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.window_menu_title),
                    subtitle = stringResource(R.string.window_menu_desc),
                    icon = Icons.Default.Extension,
                    onClick = { backStack.add(MaterialGlassWindowRoute) },
                )
                AboutItemDivider()
                GlassBarRow()
            }
        }
    }
}

/** Switch for the bottom bar's glass back and menu buttons. */
@Composable
private fun GlassBarRow() {
    val manager = rememberAddonManager()
    val on by manager.addonSwitch(GlassBarAddon)
        .collectAsStateWithLifecycle(initialValue = GlassBarAddon.defaultEnabled)
    val scope = rememberCoroutineScope()
    AboutRow(
        title = stringResource(R.string.material_glass_bar_title),
        subtitle = stringResource(R.string.material_glass_bar_desc),
        icon = Icons.Default.Extension,
        onClick = { scope.launch { manager.setEnabled(GlassBarAddon, !on) } },
        trailingContent = {
            Switch(
                checked = on,
                onCheckedChange = { scope.launch { manager.setEnabled(GlassBarAddon, it) } },
            )
        },
    )
}
