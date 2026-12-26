package me.spica27.spicamusic.addons.animation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Settings of the open/close animation. */
@Composable
fun OldEngineScreen() {
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val config = rememberOldEngineConfig()

    fun save(key: Preferences.Key<String>, value: Float) {
        scope.launch { prefs.setFloat(key, value) }
    }

    fun flag(on: Boolean) = if (on) 1f else 0f

    AboutScaffold(title = stringResource(R.string.old_engine_title)) {
        item(key = "simple_fade") {
            AboutSectionCard(title = stringResource(R.string.simple_fade_title)) {
                AboutRow(
                    title = stringResource(R.string.simple_fade_title),
                    subtitle = stringResource(R.string.simple_fade_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(SimpleFadeOnKey, flag(!config.fade)) },
                    trailingContent = {
                        Switch(checked = config.fade, onCheckedChange = { save(SimpleFadeOnKey, flag(it)) })
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.simple_fade_blur_on),
                    subtitle = stringResource(R.string.simple_fade_blur_on_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(SimpleFadeBlurOnKey, flag(!config.fadeBlurOn)) },
                    trailingContent = {
                        Switch(checked = config.fadeBlurOn, onCheckedChange = { save(SimpleFadeBlurOnKey, flag(it)) })
                    },
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OldSlider(R.string.simple_fade_blur, config.fadeBlur, 1f..40f, "") { save(SimpleFadeBlurKey, it) }
                    OldSlider(R.string.simple_fade_time, config.fadeTime, 120f..700f, " ms") { save(SimpleFadeTimeKey, it) }
                    OldSlider(R.string.simple_fade_zoom, config.fadeZoom, 0f..8f, " %") { save(SimpleFadeZoomKey, it) }
                }
            }
        }

        item(key = "settings") {
            AboutSectionCard(title = stringResource(R.string.old_engine_title)) {
                AboutRow(
                    title = stringResource(R.string.old_engine_title),
                    subtitle = stringResource(R.string.old_engine_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(OldEngineOnKey, flag(!config.on)) },
                    trailingContent = {
                        Switch(checked = config.on, onCheckedChange = { save(OldEngineOnKey, flag(it)) })
                    },
                )
                AboutItemDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OldSlider(R.string.old_engine_stiffness, config.stiffness, 50f..1000f, "") { save(OldEngineStiffnessKey, it) }
                    OldSlider(R.string.old_engine_damping, config.damping, 50f..100f, " %") { save(OldEngineDampingKey, it) }
                    OldSlider(R.string.old_engine_start, config.start, 30f..100f, " %") { save(OldEngineStartKey, it) }
                    OldSlider(R.string.old_engine_corner, config.corner, 0f..48f, " dp") { save(OldEngineCornerKey, it) }
                    OldSlider(R.string.old_engine_shadow, config.shadow, 0f..40f, "") { save(OldEngineShadowKey, it) }
                    OldSlider(R.string.old_engine_behind, config.behind, 60f..100f, " %") { save(OldEngineBehindKey, it) }
                    OldSlider(R.string.old_engine_shift, config.shift, 0f..30f, " %") { save(OldEngineShiftKey, it) }
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.old_engine_blur_on),
                    subtitle = stringResource(R.string.old_engine_blur_on_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(OldEngineBlurOnKey, flag(!config.blurOn)) },
                    trailingContent = {
                        Switch(checked = config.blurOn, onCheckedChange = { save(OldEngineBlurOnKey, flag(it)) })
                    },
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OldSlider(R.string.old_engine_blur, config.blur, 0f..40f, " dp") { save(OldEngineBlurKey, it) }
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.old_engine_reset),
                    icon = Icons.Default.Settings,
                    onClick = {
                        val d = OldEngineConfig()
                        save(OldEngineStiffnessKey, d.stiffness)
                        save(OldEngineDampingKey, d.damping)
                        save(OldEngineStartKey, d.start)
                        save(OldEngineCornerKey, d.corner)
                        save(OldEngineShadowKey, d.shadow)
                        save(OldEngineBehindKey, d.behind)
                        save(OldEngineShiftKey, d.shift)
                        save(OldEngineBlurOnKey, flag(d.blurOn))
                        save(OldEngineBlurKey, d.blur)
                        save(SimpleFadeTimeKey, d.fadeTime)
                        save(SimpleFadeZoomKey, d.fadeZoom)
                        save(SimpleFadeBlurOnKey, flag(d.fadeBlurOn))
                        save(SimpleFadeBlurKey, d.fadeBlur)
                    },
                )
            }
        }
    }
}

@Composable
internal fun OldSlider(
    label: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onDone: (Float) -> Unit,
) {
    var drag by remember(value) { mutableStateOf(value) }
    Text("${stringResource(label)}: ${drag.roundToInt()}$unit")
    Slider(
        value = drag,
        onValueChange = { drag = it.roundToInt().toFloat() },
        valueRange = range,
        onValueChangeFinished = { onDone(drag) },
    )
}
