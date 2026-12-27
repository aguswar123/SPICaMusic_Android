package me.spica27.spicamusic.addons.materialglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Sizes of the FAB menu demo. [FabOpt.ItemWidth] at its minimum means "fit the label". */
internal enum class FabOpt(
    id: String,
    val title: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String,
) {
    ButtonSize("button_size", R.string.material_glass_set_button_size, 40f, 80f, 56f, "dp"),
    ButtonRadius("button_radius", R.string.material_glass_set_button_radius, 0f, 40f, 16f, "dp"),
    TextSize("text_size", R.string.material_glass_set_text_size, 11f, 22f, 16f, "sp"),
    IconSize("icon_size", R.string.material_glass_set_icon_size, 10f, 36f, 24f, "dp"),
    ItemWidth("item_width", R.string.material_glass_set_item_width, 96f, 260f, 96f, "dp"),
    ItemHeight("item_height", R.string.material_glass_set_item_height, 28f, 64f, 56f, "dp"),
    ItemGap("item_gap", R.string.material_glass_set_item_gap, 2f, 16f, 4f, "dp"),
    MenuOpacity("menu_opacity", R.string.material_glass_set_menu_opacity, 0f, 100f, 100f, "%"),
    AnimSpeed("anim_speed", R.string.material_glass_set_anim_speed, 50f, 200f, 100f, "%"),
    ;

    val key = stringPreferencesKey("material_glass_fab_$id")
}

@Composable
internal fun rememberFabValues(): Map<FabOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return FabOpt.entries.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm(opt.key.name, opt.default).value.coerceIn(opt.min, opt.max)
    }
}

/** One slider per option. A change applies when the finger lifts. */
@Composable
internal fun FabSettingsPanel(values: Map<FabOpt, Float>, modifier: Modifier = Modifier) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FabOpt.entries.forEach { opt ->
            val saved = values[opt] ?: opt.default
            var drag by remember(opt) { mutableStateOf<Float?>(null) }
            val shown = drag ?: saved
            val label = if (opt == FabOpt.ItemWidth && shown.roundToInt() <= opt.min.roundToInt()) {
                stringResource(R.string.material_glass_set_auto)
            } else {
                "${shown.roundToInt()} ${opt.unit}"
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(opt.title), color = MaterialTheme.colorScheme.onSurface)
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = shown,
                onValueChange = { drag = it },
                valueRange = opt.min..opt.max,
                onValueChangeFinished = {
                    val end = drag ?: return@Slider
                    scope.launch {
                        prefs.setFloat(opt.key, end.roundToInt().toFloat())
                        drag = null
                    }
                },
            )
        }
        TextButton(
            onClick = { scope.launch { FabOpt.entries.forEach { prefs.setFloat(it.key, it.default) } } },
        ) {
            Text(stringResource(R.string.material_glass_set_reset))
        }
    }
}
