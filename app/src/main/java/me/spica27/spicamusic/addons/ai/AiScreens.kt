package me.spica27.spicamusic.addons.ai

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AiRoute
import me.spica27.spicamusic.ui.navigation.AutoMixRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/** Row in the Add-ons list. Opens the AI menu. */
@Composable
fun AiEntryRow() {
    val backStack = LocalBackStack.current
    AboutRow(
        title = stringResource(R.string.ai_title),
        subtitle = stringResource(R.string.ai_desc),
        icon = Icons.Default.AutoAwesome,
        onClick = { backStack.add(AiRoute) },
    )
}

/** The AI menu. */
@Composable
fun AiScreen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.ai_title)) {
        item(key = "list") {
            AboutSectionCard(title = stringResource(R.string.ai_title)) {
                AboutRow(
                    title = stringResource(R.string.automix_title),
                    subtitle = stringResource(R.string.automix_desc),
                    icon = Icons.Default.AutoAwesome,
                    onClick = { backStack.add(AutoMixRoute) },
                )
            }
        }
    }
}

/** The AutoMix page: for now only its switch. */
@Composable
fun AutoMixScreen() {
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(AutoMixAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutScaffold(title = stringResource(R.string.automix_title)) {
        item(key = "switch") {
            AboutSectionCard(title = stringResource(R.string.automix_title)) {
                AboutRow(
                    title = stringResource(R.string.automix_title),
                    subtitle = stringResource(R.string.automix_switch_desc),
                    icon = Icons.Default.AutoAwesome,
                    onClick = { scope.launch { manager.setEnabled(AutoMixAddon, !on) } },
                    trailingContent = {
                        Switch(
                            checked = on,
                            onCheckedChange = { scope.launch { manager.setEnabled(AutoMixAddon, it) } },
                        )
                    },
                )
            }
        }
    }
}
