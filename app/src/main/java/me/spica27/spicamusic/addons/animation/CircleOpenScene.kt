package me.spica27.spicamusic.addons.animation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.RadioButton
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

/** Settings of the circle open animation. */
@Composable
fun CircleOpenScreen() {
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val config = rememberOldEngineConfig()

    fun save(key: Preferences.Key<String>, value: Float) {
        scope.launch { prefs.setFloat(key, value) }
    }

    fun flag(on: Boolean) = if (on) 1f else 0f

    AboutScaffold(title = stringResource(R.string.circle_open_title)) {
        item(key = "settings") {
            AboutSectionCard(title = stringResource(R.string.circle_open_title)) {
                AboutRow(
                    title = stringResource(R.string.circle_open_title),
                    subtitle = stringResource(R.string.circle_open_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(CircleOnKey, flag(!config.circle)) },
                    trailingContent = {
                        Switch(checked = config.circle, onCheckedChange = { save(CircleOnKey, flag(it)) })
                    },
                )
                AboutItemDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OldSlider(R.string.circle_open_soft, config.circleSoft, 0f..200f, " dp") { save(CircleSoftKey, it) }
                    OldSlider(R.string.circle_open_time, config.circleOpen, 150f..700f, " ms") { save(CircleOpenKey, it) }
                    OldSlider(R.string.circle_close_time, config.circleClose, 150f..700f, " ms") { save(CircleCloseKey, it) }
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.circle_open_fade),
                    subtitle = stringResource(R.string.circle_open_fade_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(CircleFadeKey, flag(!config.circleFade)) },
                    trailingContent = {
                        Switch(checked = config.circleFade, onCheckedChange = { save(CircleFadeKey, flag(it)) })
                    },
                )
                AboutItemDivider()
                listOf(
                    Triple(CircleCloseToSpot, R.string.circle_close_spot, R.string.circle_close_spot_desc),
                    Triple(CircleCloseToTouch, R.string.circle_close_touch, R.string.circle_close_touch_desc),
                    Triple(CircleCloseGrow, R.string.circle_close_grow, R.string.circle_close_grow_desc),
                ).forEach { (style, title, desc) ->
                    AboutRow(
                        title = stringResource(title),
                        subtitle = stringResource(desc),
                        icon = Icons.Default.Settings,
                        onClick = { save(CircleCloseStyleKey, style.toFloat()) },
                        trailingContent = {
                            RadioButton(
                                selected = config.circleCloseStyle == style,
                                onClick = { save(CircleCloseStyleKey, style.toFloat()) },
                            )
                        },
                    )
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.circle_open_reset),
                    icon = Icons.Default.Settings,
                    onClick = {
                        val d = OldEngineConfig()
                        save(CircleSoftKey, d.circleSoft)
                        save(CircleOpenKey, d.circleOpen)
                        save(CircleCloseKey, d.circleClose)
                        save(CircleFadeKey, flag(d.circleFade))
                        save(CircleCloseStyleKey, d.circleCloseStyle.toFloat())
                    },
                )
            }
        }
    }
}
