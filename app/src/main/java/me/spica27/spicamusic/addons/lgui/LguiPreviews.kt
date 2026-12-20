package me.spica27.spicamusic.addons.lgui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.lgui.ios27.Ios27ActionButton
import me.spica27.spicamusic.addons.lgui.ios27.Ios27DisclosureIndicator
import me.spica27.spicamusic.addons.lgui.ios27.Ios27DragIndicator
import me.spica27.spicamusic.addons.lgui.ios27.Ios27IconTile
import me.spica27.spicamusic.addons.lgui.ios27.Ios27ListDivider
import me.spica27.spicamusic.addons.lgui.ios27.Ios27ListRow
import me.spica27.spicamusic.addons.lgui.ios27.Ios27ListSection
import me.spica27.spicamusic.addons.lgui.ios27.Ios27PageHeader
import me.spica27.spicamusic.addons.lgui.ios27.Ios27SliderRow
import me.spica27.spicamusic.addons.lgui.ios27.Ios27StepperRow
import me.spica27.spicamusic.addons.lgui.ios27.Ios27SwitchRow
import me.spica27.spicamusic.addons.lgui.ios27.Ios27TextFieldRow
import me.spica27.spicamusic.addons.lgui.ios27.ListeningMode
import me.spica27.spicamusic.addons.lgui.ios27.ListeningModeSelector
import me.spica27.spicamusic.addons.lgui.ios27.Ios27SectionEmphasis
import me.spica27.spicamusic.addons.lgui.ios27.Ios27Tokens
import me.spica27.spicamusic.addons.lgui.ios27.LocalIos27Colors

/** Live preview content of a part. Runs inside an Ios27Frame (page colored box). */
@Composable
internal fun ColumnScope.LguiPreviewContent(part: LguiPart) {
    when (part) {
        LguiPart.ListRows -> ListRowsPreview()
        LguiPart.PageHeader -> PageHeaderPreview()
        LguiPart.IconTile -> IconTilePreview()
        LguiPart.InteractiveRows -> InteractiveRowsPreview()
        LguiPart.ListeningMode -> ListeningModePreview()
        else -> Unit
    }
}

private fun tile(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
): @Composable () -> Unit =
    {
        Ios27IconTile(color) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }

@Composable
private fun ListRowsPreview() {
    val c = LocalIos27Colors.current
    Ios27ListSection(
        title = stringResource(R.string.lgui_pv_section_nested),
        footer = stringResource(R.string.lgui_pv_footer),
    ) {
        Ios27ListRow(
            title = stringResource(R.string.lgui_pv_general),
            subtitle = stringResource(R.string.lgui_pv_general_sub),
            leading = tile(c.blue, Icons.Default.Settings),
            onClick = {},
        )
        Ios27ListDivider(startInset = Ios27Tokens.SeparatorInsetWithIcon)
        Ios27ListRow(
            title = stringResource(R.string.lgui_pv_sound),
            detail = stringResource(R.string.lgui_pv_on),
            leading = tile(c.red, Icons.Default.MusicNote),
            onClick = {},
        )
        Ios27ListDivider(startInset = Ios27Tokens.SeparatorInsetWithIcon)
        Ios27ListRow(
            title = stringResource(R.string.lgui_pv_privacy),
            detail = stringResource(R.string.lgui_pv_off),
            leading = tile(c.green, Icons.Default.Lock),
            onClick = {},
        )
        Ios27ListDivider(startInset = Ios27Tokens.SeparatorInsetWithIcon)
        Ios27ListRow(
            title = stringResource(R.string.lgui_pv_disabled),
            leading = tile(c.orange, Icons.Default.Palette),
            onClick = {},
            enabled = false,
        )
    }
    Ios27ListSection(
        title = stringResource(R.string.lgui_pv_section_prominent),
        emphasis = Ios27SectionEmphasis.Prominent,
    ) {
        Ios27ListRow(title = stringResource(R.string.lgui_pv_no_arrow), detail = stringResource(R.string.lgui_pv_detail))
        Ios27ListDivider()
        Ios27ListRow(title = stringResource(R.string.lgui_pv_about), onClick = {})
    }
    Ios27ListSection(
        title = stringResource(R.string.lgui_pv_section_extra),
        emphasis = Ios27SectionEmphasis.ExtraProminent,
    ) {
        Ios27ListRow(title = stringResource(R.string.lgui_pv_about), onClick = {})
    }
}

@Composable
private fun PageHeaderPreview() {
    Ios27PageHeader(
        title = stringResource(R.string.lgui_pv_header_title),
        subtitle = stringResource(R.string.lgui_pv_header_sub),
    )
    Ios27PageHeader(
        title = stringResource(R.string.lgui_pv_header_compact),
        compact = true,
    )
}

@Composable
private fun IconTilePreview() {
    val c = LocalIos27Colors.current
    Ios27ListSection(title = stringResource(R.string.lgui_pv_tiles)) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ios27IconTile(c.blue) { Icon(Icons.Default.Settings, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            Ios27IconTile(c.green) { Icon(Icons.Default.Lock, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            Ios27IconTile(c.orange) { Icon(Icons.Default.Palette, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            Ios27IconTile(c.red, tall = true) { Icon(Icons.Default.Headphones, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
            Ios27IconTile(c.blue, tall = true) { Icon(Icons.Default.Info, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
        }
    }
    Ios27ListSection(title = stringResource(R.string.lgui_pv_indicators)) {
        Ios27ListRow(
            title = stringResource(R.string.lgui_pv_arrow),
            trailing = { Ios27DisclosureIndicator() },
            disclosure = false,
        )
        Ios27ListDivider()
        Ios27ListRow(
            title = stringResource(R.string.lgui_pv_drag),
            trailing = { Ios27DragIndicator() },
            disclosure = false,
        )
    }
    Ios27ListSection(title = stringResource(R.string.lgui_pv_action)) {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            Ios27ActionButton(label = stringResource(R.string.lgui_pv_action_label), onClick = {})
        }
    }
}

@Composable
private fun InteractiveRowsPreview() {
    val c = LocalIos27Colors.current
    var shuffle by remember { mutableStateOf(true) }
    var repeatOne by remember { mutableStateOf(false) }
    var volume by remember { mutableStateOf(0.6f) }
    var crossfade by remember { mutableStateOf(4) }
    var name by remember { mutableStateOf("") }
    Ios27ListSection(
        title = stringResource(R.string.lgui_pv_switches),
        footer = stringResource(R.string.lgui_pv_glass_note),
    ) {
        Ios27SwitchRow(
            label = stringResource(R.string.lgui_pv_shuffle),
            subtitle = stringResource(R.string.lgui_pv_shuffle_sub),
            checked = shuffle,
            onCheckedChange = { shuffle = it },
        )
        Ios27ListDivider()
        Ios27SwitchRow(
            label = stringResource(R.string.lgui_pv_repeat),
            detail = stringResource(if (repeatOne) R.string.lgui_pv_on else R.string.lgui_pv_off),
            checked = repeatOne,
            onCheckedChange = { repeatOne = it },
        )
    }
    Ios27ListSection(title = stringResource(R.string.lgui_pv_slider)) {
        Ios27SliderRow(
            label = stringResource(R.string.lgui_pv_volume),
            value = volume,
            onValueChange = { volume = it },
            valueText = stringResource(R.string.lgui_pv_percent, (volume * 100).toInt()),
            leading = {
                Icon(Icons.Default.MusicOff, null, tint = c.secondaryLabel, modifier = Modifier.size(20.dp))
            },
            trailing = {
                Icon(Icons.Default.MusicNote, null, tint = c.secondaryLabel, modifier = Modifier.size(20.dp))
            },
        )
    }
    Ios27ListSection(title = stringResource(R.string.lgui_pv_stepper)) {
        Ios27StepperRow(
            label = stringResource(R.string.lgui_pv_crossfade),
            value = crossfade,
            onValueChange = { crossfade = it },
            range = 0..12,
            valueText = stringResource(R.string.lgui_pv_seconds, crossfade),
        )
    }
    Ios27ListSection(title = stringResource(R.string.lgui_pv_field)) {
        Ios27TextFieldRow(
            label = stringResource(R.string.lgui_pv_name),
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(R.string.lgui_pv_name_hint),
        )
    }
}

@Composable
private fun ListeningModePreview() {
    var mode by remember { mutableStateOf(ListeningMode.Adaptive) }
    var enabled by remember { mutableStateOf(true) }
    ListeningModeSelector(
        selectedMode = mode,
        onModeSelected = { mode = it },
        title = stringResource(R.string.lgui_lm_title),
        enabled = enabled,
        modifier = Modifier.padding(vertical = 8.dp),
    )
    Ios27ListSection {
        Ios27SwitchRow(
            label = stringResource(R.string.lgui_lm_enabled),
            checked = enabled,
            onCheckedChange = { enabled = it },
        )
    }
}
