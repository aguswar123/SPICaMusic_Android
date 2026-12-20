package me.spica27.spicamusic.addons.colordodge

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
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
import me.spica27.spicamusic.ui.navigation.ColorDodgeSettingsRoute
import me.spica27.spicamusic.ui.navigation.ColorDodgeSupportRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/** First screen of Color Dodge: the switch plus two lists, Settings and Support. */
@Composable
fun ColorDodgeHubScreen() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val own by manager.addonSwitch(ColorDodgeAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)

    AboutScaffold(title = stringResource(R.string.cdodge_title)) {
        item(key = "switch") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_title),
                subtitle = stringResource(R.string.cdodge_desc),
            ) {
                AboutRow(
                    title = stringResource(R.string.cdodge_enable),
                    subtitle = if (master) null else stringResource(R.string.cdodge_master_off),
                    icon = Icons.Default.Palette,
                    onClick = { scope.launch { manager.setEnabled(ColorDodgeAddon, !own) } },
                    trailingContent = {
                        Switch(
                            checked = own,
                            onCheckedChange = { scope.launch { manager.setEnabled(ColorDodgeAddon, it) } },
                        )
                    },
                )
            }
        }
        item(key = "pages") {
            AboutSectionCard(title = stringResource(R.string.cdodge_hub_pages)) {
                AboutRow(
                    title = stringResource(R.string.cdodge_settings),
                    subtitle = stringResource(R.string.cdodge_settings_desc),
                    icon = Icons.Default.Tune,
                    onClick = { backStack.add(ColorDodgeSettingsRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.cdodge_support),
                    subtitle = stringResource(R.string.cdodge_support_desc),
                    icon = Icons.Default.Extension,
                    onClick = { backStack.add(ColorDodgeSupportRoute) },
                )
            }
        }
    }
}
