package me.spica27.spicamusic.addons.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.core.AddonRegistry
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard

/** The add-on list screen. Shows an empty state until add-ons are registered in [AddonRegistry]. */
@Composable
fun AddonsScreen() {
    val manager = rememberAddonManager()
    val addons = AddonRegistry.all

    AboutScaffold(title = stringResource(R.string.addons_title)) {
        if (addons.isEmpty()) {
            item(key = "addons_empty") { AddonsEmptyState() }
        } else {
            item(key = "addons_list") {
                AboutSectionCard(title = stringResource(R.string.addons_list_header)) {
                    addons.forEachIndexed { index, addon ->
                        if (index > 0) AboutItemDivider()
                        AddonRow(addon = addon, manager = manager)
                    }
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

@Composable
private fun AddonsEmptyState() {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Extension,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.addons_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.addons_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
