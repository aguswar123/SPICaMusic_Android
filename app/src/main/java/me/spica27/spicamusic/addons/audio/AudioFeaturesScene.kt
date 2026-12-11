package me.spica27.spicamusic.addons.audio

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lastwave.app.playback.ClarityPresets
import com.lastwave.app.playback.LoudnessMode
import com.lastwave.app.playback.LoudnessPrefs
import com.lastwave.app.ui.settings.LoudnessModeDialog
import com.lastwave.app.ui.settings.ClarityPresetDialog
import com.lastwave.app.ui.settings.clarityPresetName
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject

@Composable
fun AudioFeaturesScreen() {
    val manager = rememberAddonManager()
    val engineOn by manager.addonSwitch(AudioAddon.ENGINE).collectAsStateWithLifecycle(initialValue = false)

    // null = closed, false = graphic equalizer, true = AutoEQ
    var openAutoEq by remember { mutableStateOf<Boolean?>(null) }
    openAutoEq?.let { LastWaveEqHost(startWithAutoEq = it, onDismiss = { openAutoEq = null }) }

    AboutScaffold(title = stringResource(R.string.audio_features_title)) {
        item(key = "engine") {
            AboutSectionCard(title = stringResource(R.string.audio_group_engine)) {
                SwitchRow(AudioAddon.ENGINE, manager, enabled = true)
            }
        }
        item(key = "sound") {
            AboutSectionCard(title = stringResource(R.string.audio_group_sound)) {
                SwitchRow(AudioAddon.CLARITY, manager, enabled = engineOn)
                AboutItemDivider()
                ClarityPresetRow(enabled = engineOn)
                AboutItemDivider()
                SwitchRow(AudioAddon.EQUALIZER, manager, enabled = engineOn)
                AboutItemDivider()
                OpenRow(R.string.audio_open_eq, enabled = engineOn) { openAutoEq = false }
                AboutItemDivider()
                OpenRow(R.string.audio_peq, enabled = engineOn) { openAutoEq = true }
                AboutItemDivider()
                LoudnessRow(enabled = engineOn)
            }
        }
        item(key = "output") {
            AboutSectionCard(title = stringResource(R.string.audio_group_output)) {
                SwitchRow(AudioAddon.HIRES, manager, enabled = engineOn)
                AboutItemDivider()
                SoonRow(R.string.audio_usb)
                AboutItemDivider()
                SoonRow(R.string.audio_dsd)
            }
        }
        item(key = "playback") {
            AboutSectionCard(title = stringResource(R.string.audio_group_playback)) {
                SoonRow(R.string.audio_automix)
                AboutItemDivider()
                SoonRow(R.string.audio_haptics)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    addon: AudioAddon,
    manager: AddonManager,
    enabled: Boolean,
) {
    val on by manager.addonSwitch(addon).collectAsStateWithLifecycle(initialValue = addon.defaultEnabled)
    val scope = rememberCoroutineScope()
    val toggle: () -> Unit = { scope.launch { manager.setEnabled(addon, !on) } }
    AboutRow(
        title = stringResource(addon.titleRes),
        subtitle = stringResource(addon.descriptionRes),
        icon = Icons.Default.GraphicEq,
        onClick = if (enabled) toggle else null,
        trailingContent = {
            Switch(checked = on, enabled = enabled, onCheckedChange = { toggle() })
        },
    )
}

@Composable
private fun ClarityPresetRow(enabled: Boolean) {
    val context = LocalContext.current.applicationContext
    val flow = remember(context) { context.clarityPreset() }
    val index by flow.collectAsStateWithLifecycle(initialValue = 0)
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    if (open) {
        ClarityPresetDialog(
            currentIndex = index,
            onSelect = { scope.launch { context.setClarityPreset(it) } },
            onDismiss = { open = false },
        )
    }
    AboutRow(
        title = stringResource(R.string.set_clarity_title),
        subtitle =
            if (enabled) {
                clarityPresetName(ClarityPresets.fromIndex(index))
            } else {
                stringResource(R.string.audio_needs_engine)
            },
        icon = Icons.Default.GraphicEq,
        onClick = if (enabled) ({ open = true }) else null,
    )
}

@Composable
private fun LoudnessRow(enabled: Boolean) {
    val preferences: LoudnessPrefs = koinInject()
    val mode by preferences.mode.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    if (open) {
        LoudnessModeDialog(
            current = mode,
            onSelect = { scope.launch { preferences.setMode(it) } },
            onDismiss = { open = false },
        )
    }
    val summary =
        when {
            !enabled -> R.string.audio_needs_engine
            mode == LoudnessMode.TRACK -> R.string.set_loud_row_track
            mode == LoudnessMode.ALBUM -> R.string.set_loud_row_album
            else -> R.string.set_loud_row_off
        }
    AboutRow(
        title = stringResource(R.string.set_loud_title),
        subtitle = stringResource(summary),
        icon = Icons.Default.GraphicEq,
        onClick = if (enabled) ({ open = true }) else null,
    )
}

@Composable
private fun OpenRow(
    titleRes: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AboutRow(
        title = stringResource(titleRes),
        subtitle = stringResource(if (enabled) R.string.audio_tap_to_open else R.string.audio_needs_engine),
        icon = Icons.Default.GraphicEq,
        onClick = if (enabled) onClick else null,
    )
}

@Composable
private fun SoonRow(titleRes: Int) {
    AboutRow(
        title = stringResource(titleRes),
        subtitle = stringResource(R.string.audio_soon),
        icon = Icons.Default.GraphicEq,
        trailingContent = { Switch(checked = false, enabled = false, onCheckedChange = null) },
    )
}
