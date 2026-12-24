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
import java.util.Locale
import kotlin.math.roundToInt

/** Settings of the Album and artist animation. */
@Composable
fun ContainerAnimationScreen() {
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val anim = rememberContainerAnimation()

    fun save(
        key: Preferences.Key<String>,
        value: Float,
    ) {
        scope.launch { prefs.setFloat(key, value) }
    }

    val two = { v: Float -> String.format(Locale.US, "%.2f", v) }
    val times = { v: Float -> String.format(Locale.US, "%.2f", v) + "x" }
    val whole = { v: Float -> v.roundToInt().toString() }

    AboutScaffold(title = stringResource(R.string.anim_container)) {
        item(key = "settings") {
            AboutSectionCard(title = stringResource(R.string.anim_container)) {
                AboutRow(
                    title = stringResource(R.string.anim_container),
                    subtitle = stringResource(R.string.anim_container_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(ContainerOnKey, if (anim.on) 0f else 1f) },
                    trailingContent = {
                        Switch(checked = anim.on, onCheckedChange = { save(ContainerOnKey, if (it) 1f else 0f) })
                    },
                )
                AboutItemDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ContainerSlider(R.string.anim_container_damping, anim.damping, 0.2f..1f, 15, two) { save(ContainerDampingKey, it) }
                    ContainerSlider(R.string.anim_container_stiffness, anim.stiffness, 50f..1500f, 28, whole) { save(ContainerStiffnessKey, it) }
                    Text(stringResource(R.string.anim_container_fade_hint))
                    ContainerSlider(R.string.anim_container_fade_open, anim.fadeOpen, 0.1f..1.5f, 27, times) { save(ContainerFadeOpenKey, it) }
                    ContainerSlider(R.string.anim_container_fade_close, anim.fadeClose, 0.1f..1.5f, 27, times) { save(ContainerFadeCloseKey, it) }
                    ContainerSlider(R.string.anim_container_card_corner, anim.cardCorner, 0f..48f, 47, whole) { save(ContainerCardCornerKey, it) }
                    ContainerSlider(R.string.anim_container_screen_corner, anim.screenCorner, 0f..56f, 55, whole) { save(ContainerScreenCornerKey, it) }
                    ContainerSlider(R.string.anim_container_home_scale, anim.homeScale, 0.8f..1f, 19, two) { save(ContainerHomeScaleKey, it) }
                    ContainerSlider(R.string.anim_container_home_dim, anim.homeDim, 0f..0.9f, 17, two) { save(ContainerHomeDimKey, it) }
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.anim_reset),
                    icon = Icons.Default.Settings,
                    onClick = {
                        save(ContainerDampingKey, ContainerDefaultDamping)
                        save(ContainerStiffnessKey, ContainerDefaultStiffness)
                        save(ContainerFadeOpenKey, ContainerDefaultFadeOpen)
                        save(ContainerFadeCloseKey, ContainerDefaultFadeClose)
                        save(ContainerCardCornerKey, ContainerDefaultCardCorner)
                        save(ContainerScreenCornerKey, ContainerDefaultScreenCorner)
                        save(ContainerHomeScaleKey, ContainerDefaultHomeScale)
                        save(ContainerHomeDimKey, ContainerDefaultHomeDim)
                    },
                )
            }
        }
    }
}

@Composable
private fun ContainerSlider(
    label: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Float) -> String,
    onDone: (Float) -> Unit,
) {
    var drag by remember(value) { mutableStateOf(value) }
    Text("${stringResource(label)}: ${format(drag)}")
    Slider(
        value = drag,
        onValueChange = { drag = it },
        valueRange = range,
        steps = steps,
        onValueChangeFinished = { onDone(drag) },
    )
}
