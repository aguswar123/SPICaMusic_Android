package me.spica27.spicamusic.addons.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lastwave.app.data.local.EQ_MAX_GAIN_DB
import com.lastwave.app.data.local.EqualizerPreferences
import com.lastwave.app.data.local.EqualizerPresets
import com.lastwave.app.data.local.EqualizerSettings
import com.lastwave.app.ui.settings.EqualizerSheet
import com.lastwave.app.ui.settings.autoeq.AutoEqDialog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.spica27.spicamusic.engine.EngineSwitch
import org.koin.compose.viewmodel.koinViewModel

/** The equalizer part of LastWave's SettingsViewModel. */
class LastWaveEqViewModel(
    private val preferences: EqualizerPreferences,
) : ViewModel() {
    val equalizer =
        preferences.settings.stateIn(viewModelScope, SharingStarted.Eagerly, EqualizerSettings())

    fun setEnabled(enabled: Boolean) {
        EngineSwitch.state = EngineSwitch.state.copy(eqEnabled = enabled)
        save { preferences.setEnabled(enabled) }
    }

    fun applyPreset(name: String) {
        val preset =
            EqualizerPresets.byName(name)
                ?: equalizer.value.userPresets.firstOrNull { it.name == name }
                ?: return
        save { preferences.applyPreset(preset) }
    }

    /** Heard while dragging, saved on release. */
    fun previewBand(
        band: Int,
        gainDb: Float,
    ) {
        val gains = EngineSwitch.state.eqGains.toMutableList()
        if (band !in gains.indices || !gainDb.isFinite()) return
        gains[band] = gainDb.coerceIn(-EQ_MAX_GAIN_DB, EQ_MAX_GAIN_DB)
        EngineSwitch.state = EngineSwitch.state.copy(eqGains = gains)
    }

    fun setBand(
        band: Int,
        gainDb: Float,
    ) {
        previewBand(band, gainDb)
        save { preferences.setBandGain(band, gainDb) }
    }

    fun savePreset(name: String) = save { preferences.saveUserPreset(name) }

    fun renamePreset(
        oldName: String,
        newName: String,
    ) = save { preferences.renameUserPreset(oldName, newName) }

    fun deletePreset(name: String) = save { preferences.deleteUserPreset(name) }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() } }
    }
}

/** LastWave's two equalizer screens and the switching between them. */
@Composable
fun LastWaveEqHost(
    startWithAutoEq: Boolean,
    onDismiss: () -> Unit,
) {
    val viewModel: LastWaveEqViewModel = koinViewModel()
    val eq by viewModel.equalizer.collectAsStateWithLifecycle()
    var autoEq by rememberSaveable { mutableStateOf(startWithAutoEq) }

    if (autoEq) {
        AutoEqDialog(onDismiss = onDismiss, onOpenGraphicEq = { autoEq = false })
    } else {
        EqualizerSheet(
            eq = eq,
            onDismiss = onDismiss,
            onSetEnabled = viewModel::setEnabled,
            onPickPreset = viewModel::applyPreset,
            onBandPreview = viewModel::previewBand,
            onBandChange = viewModel::setBand,
            onOpenAutoEq = { autoEq = true },
            onSavePreset = viewModel::savePreset,
            onRenamePreset = viewModel::renamePreset,
            onDeletePreset = viewModel::deletePreset,
        )
    }
}
