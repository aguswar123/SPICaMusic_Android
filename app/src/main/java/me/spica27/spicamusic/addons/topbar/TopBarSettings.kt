package me.spica27.spicamusic.addons.topbar

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Settings card of the top bar, shown in the Main screen UI menu. */
@Composable
internal fun TopBarSettingsCard() {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(TopBarAddon).collectAsStateWithLifecycle(initialValue = true)
    val v = rememberTopValues()
    val style by prefs.getString(TopAnimKey, AnimSlide).collectAsStateWithLifecycle(initialValue = AnimSlide)
    val upper by prefs.getBoolean(TopUpperKey, false).collectAsStateWithLifecycle(initialValue = false)

    AboutSectionCard(title = stringResource(R.string.tbar_group)) {
        AboutRow(
            title = stringResource(R.string.tbar_switch),
            subtitle = stringResource(R.string.tbar_desc),
            icon = Icons.Default.Menu,
            onClick = { scope.launch { manager.setEnabled(TopBarAddon, !on) } },
            trailingContent = {
                Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(TopBarAddon, it) } })
            },
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            TopOpt.entries.forEach { opt ->
                key(opt) {
                    var drag by remember { mutableStateOf<Float?>(null) }
                    val value = drag ?: v.getValue(opt)
                    Text("${stringResource(opt.label)}: ${value.roundToInt()} ${opt.unit}")
                    Slider(
                        value = value,
                        onValueChange = { drag = it.roundToInt().toFloat() },
                        valueRange = opt.min..opt.max,
                        onValueChangeFinished = {
                            val end = drag
                            if (end != null) {
                                scope.launch {
                                    prefs.setFloat(opt.key, end)
                                    drag = null
                                }
                            }
                        },
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.tbar_upper))
                Switch(checked = upper, onCheckedChange = { scope.launch { prefs.setBoolean(TopUpperKey, it) } })
            }
            Text(stringResource(R.string.tbar_anim))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    AnimFade to R.string.tbar_anim_fade,
                    AnimSlide to R.string.tbar_anim_slide,
                    AnimPop to R.string.tbar_anim_pop,
                ).forEach { (id, res) ->
                    FilterChip(
                        selected = style == id,
                        onClick = { scope.launch { prefs.setString(TopAnimKey, id) } },
                        label = { Text(stringResource(res)) },
                    )
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        TopOpt.entries.forEach { prefs.setFloat(it.key, it.default) }
                        prefs.setString(TopAnimKey, AnimSlide)
                        prefs.setBoolean(TopUpperKey, false)
                    }
                },
            ) { Text(stringResource(R.string.tbar_reset)) }
        }
    }
}
