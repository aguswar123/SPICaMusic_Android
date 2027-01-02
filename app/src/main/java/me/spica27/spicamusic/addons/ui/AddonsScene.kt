package me.spica27.spicamusic.addons.ui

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
import me.spica27.spicamusic.addons.ai.AiEntryRow
import me.spica27.spicamusic.addons.amll.AmllEntryRow
import me.spica27.spicamusic.addons.storage.StorageEntryRow
import me.spica27.spicamusic.addons.artistsep.ArtistSeparatorEntryRow
import me.spica27.spicamusic.addons.artworkflow.ArtworkFlowEntryRow
import me.spica27.spicamusic.addons.colordodge.ColorDodgeEntryRow
import me.spica27.spicamusic.addons.colorfulx.ColorfulXEntryRow
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.core.AddonRegistry
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.debug.DebugEntryRow
import me.spica27.spicamusic.addons.fonts.FontsEntryRow
import me.spica27.spicamusic.addons.mainscreen.MainScreenUiEntryRow
import me.spica27.spicamusic.addons.morphlet.MorphletEntryRow
import me.spica27.spicamusic.addons.materialglass.MaterialGlassEntryRow
import me.spica27.spicamusic.addons.thumbnails.ThumbnailsEntryRow
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AudioFeaturesRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/** The add-on list screen. Audio features first, then [AddonRegistry]. */
@Composable
fun AddonsScreen() {
    val manager = rememberAddonManager()
    val addons = AddonRegistry.all
    val backStack = LocalBackStack.current

    AboutScaffold(title = stringResource(R.string.addons_title)) {
        item(key = "audio_features") {
            AboutSectionCard(title = stringResource(R.string.addons_list_header)) {
                AboutRow(
                    title = stringResource(R.string.audio_features_title),
                    subtitle = stringResource(R.string.audio_features_desc),
                    icon = Icons.Default.Extension,
                    onClick = { backStack.add(AudioFeaturesRoute) },
                )
                AboutItemDivider()
                MainScreenUiEntryRow()
                AboutItemDivider()
                ThumbnailsEntryRow()
                AboutItemDivider()
                FontsEntryRow()
                AboutItemDivider()
                ArtistSeparatorEntryRow()
                AboutItemDivider()
                ColorDodgeEntryRow()
                AboutItemDivider()
                ColorfulXEntryRow()
                AboutItemDivider()
                ArtworkFlowEntryRow()
                AboutItemDivider()
                MaterialGlassEntryRow()
                AboutItemDivider()
                MorphletEntryRow()
                AboutItemDivider()
                DebugEntryRow()
                AboutItemDivider()
                StorageEntryRow()
                AboutItemDivider()
                AmllEntryRow()
                AboutItemDivider()
                AiEntryRow()
                addons.forEach { addon ->
                    AboutItemDivider()
                    AddonRow(addon = addon, manager = manager)
                }
            }
        }
    }
}

@Composable
private fun AddonRow(
    addon: Addon,
    manager: AddonManager,
) {
    val on by manager.addonSwitch(addon).collectAsStateWithLifecycle(initialValue = addon.defaultEnabled)
    val scope = rememberCoroutineScope()
    AboutRow(
        title = stringResource(addon.titleRes),
        subtitle = stringResource(addon.descriptionRes),
        icon = Icons.Default.Extension,
        onClick = { scope.launch { manager.setEnabled(addon, !on) } },
        trailingContent = {
            Switch(
                checked = on,
                onCheckedChange = { scope.launch { manager.setEnabled(addon, it) } },
            )
        },
    )
}
