package me.spica27.spicamusic.addons.audio

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.combine
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard

@Composable
fun rememberCppEqActive(): Boolean {
    val manager = rememberAddonManager()
    val flow =
        remember(manager) {
            combine(
                manager.isActive(AudioAddon.ENGINE),
                manager.isActive(AudioAddon.EQUALIZER),
            ) { engine, equalizer -> engine && equalizer }
        }
    val active by flow.collectAsStateWithLifecycle(initialValue = false)
    return active
}

@Composable
fun LastWaveEqCard() {
    var open by remember { mutableStateOf(false) }
    if (open) LastWaveEqHost(startWithAutoEq = false, onDismiss = { open = false })
    AboutSectionCard(title = stringResource(R.string.audio_effects_section_equalizer)) {
        AboutRow(
            title = stringResource(R.string.audio_open_eq),
            subtitle = stringResource(R.string.audio_tap_to_open),
            icon = Icons.Default.GraphicEq,
            onClick = { open = true },
        )
    }
}
