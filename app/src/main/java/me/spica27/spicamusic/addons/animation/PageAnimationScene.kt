package me.spica27.spicamusic.addons.animation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilterChip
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

/** All settings of the default page animation. */
@Composable
fun PageAnimationScreen() {
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val open = rememberPageMove(OpenKeys)
    val close = rememberPageMove(CloseKeys)

    fun save(
        key: Preferences.Key<String>,
        value: Float,
    ) {
        scope.launch { prefs.setFloat(key, value) }
    }

    AboutScaffold(title = stringResource(R.string.page_anim_title)) {
        item(key = "open") { MoveCard(R.string.page_anim_opening, OpenKeys, open, ::save) }
        item(key = "close") { MoveCard(R.string.page_anim_closing, CloseKeys, close, ::save) }
    }
}

@Composable
private fun MoveCard(
    title: Int,
    keys: PageMoveKeys,
    move: PageMove,
    save: (Preferences.Key<String>, Float) -> Unit,
) {
    fun flag(on: Boolean) = if (on) 1f else 0f

    AboutSectionCard(title = stringResource(title)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            PageSlider(R.string.page_anim_time, move.time, 50f..1000f, " ms") { save(keys.time, it) }
            PageSlider(R.string.page_anim_offset, move.offset, 0f..100f, " %") { save(keys.offset, it) }
            PageSlider(R.string.page_anim_shift, move.shift, 0f..100f, " %") { save(keys.shift, it) }
            PageSlider(R.string.page_anim_size, move.size, 50f..100f, " %") { save(keys.size, it) }
            PageSlider(R.string.page_anim_fade_time, move.fadeTime, 0f..1000f, " ms") { save(keys.fadeTime, it) }
            Text(stringResource(R.string.page_anim_easing))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    R.string.page_anim_easing_smooth,
                    R.string.page_anim_easing_out,
                    R.string.page_anim_easing_linear,
                    R.string.page_anim_easing_soft,
                ).forEachIndexed { index, label ->
                    FilterChip(
                        selected = move.easing == index,
                        onClick = { save(keys.easing, index.toFloat()) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }
        AboutItemDivider()
        AboutRow(
            title = stringResource(R.string.page_anim_fade_front),
            icon = Icons.Default.Settings,
            onClick = { save(keys.fadeFront, flag(!move.fadeFront)) },
            trailingContent = { Switch(checked = move.fadeFront, onCheckedChange = { save(keys.fadeFront, flag(it)) }) },
        )
        AboutItemDivider()
        AboutRow(
            title = stringResource(R.string.page_anim_fade_behind),
            icon = Icons.Default.Settings,
            onClick = { save(keys.fadeBehind, flag(!move.fadeBehind)) },
            trailingContent = { Switch(checked = move.fadeBehind, onCheckedChange = { save(keys.fadeBehind, flag(it)) }) },
        )
        AboutItemDivider()
        AboutRow(
            title = stringResource(R.string.page_anim_reset),
            icon = Icons.Default.Settings,
            onClick = {
                val d = PageMove()
                save(keys.time, d.time)
                save(keys.easing, d.easing.toFloat())
                save(keys.offset, d.offset)
                save(keys.shift, d.shift)
                save(keys.size, d.size)
                save(keys.fadeTime, d.fadeTime)
                save(keys.fadeFront, flag(d.fadeFront))
                save(keys.fadeBehind, flag(d.fadeBehind))
            },
        )
    }
}

@Composable
private fun PageSlider(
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
