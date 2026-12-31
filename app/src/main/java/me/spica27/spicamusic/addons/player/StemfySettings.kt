package me.spica27.spicamusic.addons.player

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

internal enum class StemfyCoverShape(
    @StringRes val label: Int,
) {
    Rounded(R.string.stemfy_shape_rounded),
    Square(R.string.stemfy_shape_square),
    FullWidth(R.string.stemfy_shape_full),
}

/** "Hide the controls" while the lyrics are open. */
internal enum class StemfyHide(
    @StringRes val label: Int,
) {
    Off(R.string.stemfy_hide_off),
    Everything(R.string.stemfy_hide_everything),
    KeepTitle(R.string.stemfy_hide_keep_title),
}

/** [size] is the cover's width in percent of the room it has. */
internal data class StemfyLook(
    val shape: StemfyCoverShape = StemfyCoverShape.Rounded,
    val size: Int = 100,
    val lyricLine: Boolean = true,
    val hide: StemfyHide = StemfyHide.Off,
    val volume: Boolean = true,
    val quality: Boolean = true,
    val chorus: Boolean = true,
    val shuffle: Boolean = true,
    val repeat: Boolean = true,
    val tint: Boolean = false,
    val coda: Boolean = false,
)

private val ShapeKey = intPreferencesKey("stemfy_cover_shape")
private val SizeKey = intPreferencesKey("stemfy_cover_size")
private val LyricLineKey = intPreferencesKey("stemfy_lyric_line")
private val HideKey = intPreferencesKey("stemfy_hide_controls")
private val VolumeKey = intPreferencesKey("stemfy_volume")
private val QualityKey = intPreferencesKey("stemfy_quality")
private val ChorusKey = intPreferencesKey("stemfy_chorus")
private val ShuffleKey = intPreferencesKey("stemfy_shuffle")
private val RepeatKey = intPreferencesKey("stemfy_repeat")
private val TintKey = intPreferencesKey("stemfy_tint")
private val CodaKey = intPreferencesKey("player_style_coda")

@Composable
private fun rememberSwitch(
    prefs: PreferencesManager,
    key: Preferences.Key<Int>,
    default: Int,
): Boolean {
    val flow = remember(prefs, key) { prefs.getInt(key, default) }
    val value by flow.collectWarm(key.name, default)
    return value == 1
}

@Composable
internal fun rememberStemfyLook(): StemfyLook {
    val prefs = koinInject<PreferencesManager>()
    val shapeFlow = remember(prefs) { prefs.getInt(ShapeKey, 0) }
    val sizeFlow = remember(prefs) { prefs.getInt(SizeKey, 100) }
    val shape by shapeFlow.collectWarm(ShapeKey.name, 0)
    val size by sizeFlow.collectWarm(SizeKey.name, 100)
    val lineFlow = remember(prefs) { prefs.getInt(LyricLineKey, 1) }
    val hideFlow = remember(prefs) { prefs.getInt(HideKey, 0) }
    val line by lineFlow.collectWarm(LyricLineKey.name, 1)
    val hide by hideFlow.collectWarm(HideKey.name, 0)
    return StemfyLook(
        shape = StemfyCoverShape.entries.getOrElse(shape) { StemfyCoverShape.Rounded },
        size = size.coerceIn(70, 100),
        lyricLine = line == 1,
        hide = StemfyHide.entries.getOrElse(hide) { StemfyHide.Off },
        volume = rememberSwitch(prefs, VolumeKey, 1),
        quality = rememberSwitch(prefs, QualityKey, 1),
        chorus = rememberSwitch(prefs, ChorusKey, 1),
        shuffle = rememberSwitch(prefs, ShuffleKey, 1),
        repeat = rememberSwitch(prefs, RepeatKey, 1),
        tint = rememberSwitch(prefs, TintKey, 0),
        coda = rememberSwitch(prefs, CodaKey, 0),
    )
}

/** A sheet over the player, so every change is seen at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StemfyCustomizeSheet(onDismiss: () -> Unit) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val look = rememberStemfyLook()
    ModalBottomSheet(onDismissRequest = onDismiss, scrimColor = Color.Black.copy(alpha = 0.1f)) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.stemfy_customize), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.coda_player_style), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false, true).forEach { coda ->
                    FilterChip(
                        selected = look.coda == coda,
                        onClick = { scope.launch { prefs.setInt(CodaKey, if (coda) 1 else 0) } },
                        label = { Text(stringResource(if (coda) R.string.coda_style_coda else R.string.coda_style_stemfy)) },
                    )
                }
            }
            if (look.coda) Text(stringResource(R.string.coda_style_note), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.stemfy_cover_shape), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StemfyCoverShape.entries.forEach { shape ->
                    FilterChip(
                        selected = look.shape == shape,
                        onClick = { scope.launch { prefs.setInt(ShapeKey, shape.ordinal) } },
                        label = { Text(stringResource(shape.label)) },
                    )
                }
            }
            if (look.shape != StemfyCoverShape.FullWidth) {
                Text(stringResource(R.string.stemfy_cover_size, look.size), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = look.size.toFloat(),
                    onValueChange = {
                        val next = (it / 5f).roundToInt() * 5
                        if (next != look.size) scope.launch { prefs.setInt(SizeKey, next) }
                    },
                    valueRange = 70f..100f,
                    steps = 5,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.stemfy_lyric_line),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = look.lyricLine,
                    onCheckedChange = { on -> scope.launch { prefs.setInt(LyricLineKey, if (on) 1 else 0) } },
                )
            }
            SettingSwitch(R.string.stemfy_volume_slider, look.volume) { on -> scope.launch { prefs.setInt(VolumeKey, if (on) 1 else 0) } }
            SettingSwitch(R.string.stemfy_quality, look.quality) { on -> scope.launch { prefs.setInt(QualityKey, if (on) 1 else 0) } }
            SettingSwitch(R.string.stemfy_chorus, look.chorus) { on -> scope.launch { prefs.setInt(ChorusKey, if (on) 1 else 0) } }
            SettingSwitch(R.string.stemfy_shuffle, look.shuffle) { on -> scope.launch { prefs.setInt(ShuffleKey, if (on) 1 else 0) } }
            SettingSwitch(R.string.stemfy_repeat, look.repeat) { on -> scope.launch { prefs.setInt(RepeatKey, if (on) 1 else 0) } }
            SettingSwitch(R.string.stemfy_tint, look.tint) { on -> scope.launch { prefs.setInt(TintKey, if (on) 1 else 0) } }
            PlayerCornerSetting()
            Text(stringResource(R.string.stemfy_hide_controls), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StemfyHide.entries.forEach { hide ->
                    FilterChip(
                        selected = look.hide == hide,
                        onClick = { scope.launch { prefs.setInt(HideKey, hide.ordinal) } },
                        label = { Text(stringResource(hide.label)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    @StringRes label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
