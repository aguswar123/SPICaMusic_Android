package me.spica27.spicamusic.addons.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Extension
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.settings.SettingsRowFrame
import me.spica27.spicamusic.ui.settings.SettingsSectionCard

/**
 * The "Add-ons" card shown in Settings, just above About.
 * The switch turns the whole add-on system on/off. Tapping the row opens the list (only when on).
 */
@Composable
fun AddonSettingsCard(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val manager = rememberAddonManager()
    val enabled by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()

    SettingsSectionCard(
        title = stringResource(R.string.addons_section_title),
        subtitle = null,
        modifier = modifier,
    ) {
        SettingsRowFrame(
            icon = Icons.Default.Extension,
            highlighted = enabled,
            onClick = { if (enabled) onOpen() },
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.addons_master_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        stringResource(
                            if (enabled) R.string.addons_summary_on else R.string.addons_summary_off,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
            )
            Switch(
                checked = enabled,
                onCheckedChange = { scope.launch { manager.setMasterEnabled(it) } },
                colors =
                    SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
            )
        }
    }
}
