package me.spica27.spicamusic.addons.morph

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.MorphRoute

/** Row in the Main screen UI menu. Opens the Morph settings. */
@Composable
fun MorphEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(MorphAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.morph_title),
        subtitle = stringResource(if (on) R.string.morph_entry_on else R.string.morph_entry_off),
        icon = Icons.Default.Settings,
        onClick = { backStack.add(MorphRoute) },
    )
}

@Composable
fun MorphSettingsScreen() {
    val manager = rememberAddonManager()
    val store = rememberMorphSettingsStore()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(MorphAddon).collectAsStateWithLifecycle(initialValue = false)
    val s by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())

    val prefs = koinInject<PreferencesManager>()
    val pause = rememberPauseCapture()

    fun update(block: MorphSettings.() -> MorphSettings) {
        scope.launch { store.save(s.block()) }
    }

    // With the Kyant style the glass look comes from Liquid glass v2, so these rows are locked.
    val kyant = s.glassStyle == MorphGlassKyant
    val glassNote = stringResource(R.string.morph_glass_note)
    val lockedNote = stringResource(R.string.morph_glass_locked_note)
    val glassSubtitle = if (kyant) "$glassNote $lockedNote" else glassNote

    val auto = stringResource(R.string.morph_auto)
    val tints =
        listOf(
            0 to auto,
            Color.White.toArgb() to stringResource(R.string.morph_color_white),
            Color.Black.toArgb() to stringResource(R.string.morph_color_black),
            Color(0xFF4C8DFF).toArgb() to stringResource(R.string.morph_color_blue),
            Color(0xFF9B6BFF).toArgb() to stringResource(R.string.morph_color_purple),
            Color(0xFFFF6FA8).toArgb() to stringResource(R.string.morph_color_pink),
            Color(0xFF4CD48B).toArgb() to stringResource(R.string.morph_color_green),
        ).map { (c, l) -> c.toString() to l }

    AboutScaffold(title = stringResource(R.string.morph_title)) {
        item(key = "main") {
            AboutSectionCard(title = stringResource(R.string.morph_group_main)) {
                AboutRow(
                    title = stringResource(R.string.morph_switch),
                    subtitle = stringResource(R.string.morph_desc),
                    icon = Icons.Default.Settings,
                    onClick = { scope.launch { manager.setEnabled(MorphAddon, !on) } },
                    trailingContent = {
                        Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(MorphAddon, it) } })
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.morph_demo_switch),
                    subtitle = stringResource(R.string.morph_demo_desc),
                    icon = Icons.Default.Settings,
                    onClick = { update { copy(demoButton = !demoButton) } },
                    trailingContent = {
                        Switch(checked = s.demoButton, onCheckedChange = { update { copy(demoButton = it) } })
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.morph_pause_capture),
                    subtitle = stringResource(R.string.morph_pause_capture_desc),
                    icon = Icons.Default.Settings,
                    onClick = { scope.launch { prefs.setFloat(PauseCaptureKey, if (pause) 0f else 1f) } },
                    trailingContent = {
                        Switch(
                            checked = pause,
                            onCheckedChange = { scope.launch { prefs.setFloat(PauseCaptureKey, if (it) 1f else 0f) } },
                        )
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.morph_reset),
                    subtitle = stringResource(R.string.morph_reset_desc),
                    icon = Icons.Default.Refresh,
                    onClick = { scope.launch { store.save(MorphSettings()) } },
                )
            }
        }
        item(key = "glass_style") {
            AboutSectionCard(
                title = stringResource(R.string.morph_group_glass_style),
                subtitle = stringResource(R.string.morph_glass_style_note),
            ) {
                ChoiceRow(
                    stringResource(R.string.morph_glass_style),
                    listOf(
                        MorphGlassDefault to stringResource(R.string.morph_glass_style_default),
                        MorphGlassKyant to stringResource(R.string.morph_glass_style_kyant),
                    ),
                    s.glassStyle,
                ) { update { copy(glassStyle = it) } }
            }
        }
        item(key = "motion") {
            AboutSectionCard(title = stringResource(R.string.morph_group_motion)) {
                ChoiceRow(
                    stringResource(R.string.morph_origin),
                    listOf(
                        "trigger" to stringResource(R.string.morph_origin_trigger),
                        "press" to stringResource(R.string.morph_origin_press),
                    ),
                    s.morphOrigin,
                ) { update { copy(morphOrigin = it) } }
                SliderRow(stringResource(R.string.morph_speed), s.speed, 0.5f..2f) { update { copy(speed = it) } }
                SliderRow(stringResource(R.string.morph_shrink_duration), s.shrinkDuration, 0.05f..0.6f, "s") { update { copy(shrinkDuration = it) } }
                SliderRow(stringResource(R.string.morph_shrink_scale), s.shrinkScale, 0.05f..1f) { update { copy(shrinkScale = it) } }
                OptionalSliderRow(stringResource(R.string.morph_shrink_damping), s.shrinkDamping, 0.1f..1f, 0.75f) { update { copy(shrinkDamping = it) } }
                SliderRow(stringResource(R.string.morph_absorb_duration), s.absorbDuration, 0.1f..1f, "s") { update { copy(absorbDuration = it) } }
                SliderRow(stringResource(R.string.morph_absorb_damping), s.absorbDamping, 0.1f..1f) { update { copy(absorbDamping = it) } }
            }
        }
        item(key = "menu_layout") {
            AboutSectionCard(
                title = stringResource(R.string.morph_group_layout),
                subtitle = stringResource(R.string.morph_layout_note),
            ) {
                AboutRow(
                    title = stringResource(R.string.morph_layout_apple),
                    subtitle = stringResource(R.string.morph_layout_apple_desc),
                    icon = Icons.Default.Settings,
                    onClick = { update { withAppleLayout() } },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.morph_layout_original),
                    subtitle = stringResource(R.string.morph_layout_original_desc),
                    icon = Icons.Default.Refresh,
                    onClick = { update { withOriginalLayout() } },
                )
                SliderRow(stringResource(R.string.morph_header_text), s.headerTextSize, 9f..20f, "dp") { update { copy(headerTextSize = it) } }
                SliderRow(stringResource(R.string.morph_text_size), s.menuTextSize, 12f..24f, "dp") { update { copy(menuTextSize = it) } }
                SliderRow(stringResource(R.string.morph_subtitle_size), s.menuSubtitleSize, 9f..18f, "dp") { update { copy(menuSubtitleSize = it) } }
                SliderRow(stringResource(R.string.morph_icon_size), s.menuIconSize, 12f..32f, "dp") { update { copy(menuIconSize = it) } }
                SliderRow(stringResource(R.string.morph_icon_position), s.menuIconX, 16f..64f, "dp") { update { copy(menuIconX = it) } }
                SliderRow(stringResource(R.string.morph_text_gap), s.menuTextGap, 4f..32f, "dp") { update { copy(menuTextGap = it) } }
                SliderRow(stringResource(R.string.morph_row_height), s.menuRowHeight, 32f..68f, "dp") { update { copy(menuRowHeight = it) } }
                SliderRow(stringResource(R.string.morph_divider_spacing), s.dividerSpacing, 0f..30f, "dp") { update { copy(dividerSpacing = it) } }
                SliderRow(stringResource(R.string.morph_divider_height), s.dividerHeight, 0.5f..8f, "dp") { update { copy(dividerHeight = it) } }
                OptionalSliderRow(stringResource(R.string.morph_divider_opacity), s.dividerOpacity, 0f..1f, 0.18f) { update { copy(dividerOpacity = it) } }
                SliderRow(stringResource(R.string.morph_menu_radius), s.menuCornerRadius, 8f..64f, "dp") { update { copy(menuCornerRadius = it) } }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.morph_check_right), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = s.checkOnRight, onCheckedChange = { update { copy(checkOnRight = it) } })
                }
            }
        }
        item(key = "menu_glass") {
            AboutSectionCard(
                title = stringResource(R.string.morph_group_menu),
                subtitle = glassSubtitle,
            ) {
                SliderRow(stringResource(R.string.morph_blur), s.menuBlur, 0f..40f, enabled = !kyant) { update { copy(menuBlur = it) } }
                SliderRow(stringResource(R.string.morph_morph_blur), s.menuMorphBlur, 0f..3f) { update { copy(menuMorphBlur = it) } }
                ChoiceRow(stringResource(R.string.morph_tint_color), tints, s.menuTintColor.toString()) { update { copy(menuTintColor = it.toInt()) } }
                OptionalSliderRow(stringResource(R.string.morph_tint_opacity), s.menuTintOpacity, 0f..1f, 0.6f, enabled = !kyant) { update { copy(menuTintOpacity = it) } }
                SliderRow(stringResource(R.string.morph_saturation), s.menuSaturation, 0f..2f, enabled = !kyant) { update { copy(menuSaturation = it) } }
                SliderRow(stringResource(R.string.morph_refraction), s.menuRefraction, 0f..2f, enabled = !kyant) { update { copy(menuRefraction = it) } }
                SliderRow(stringResource(R.string.morph_rim), s.menuRim, 0f..2f, enabled = !kyant) { update { copy(menuRim = it) } }
                SliderRow(stringResource(R.string.morph_shine), s.menuShine, 0f..2f) { update { copy(menuShine = it) } }
                SliderRow(stringResource(R.string.morph_highlight), s.menuHighlightOpacity, 0f..1f, enabled = !kyant) { update { copy(menuHighlightOpacity = it) } }
                SliderRow(stringResource(R.string.morph_jelly), s.menuJelly, 0f..2f) { update { copy(menuJelly = it) } }
            }
        }
        item(key = "button_glass") {
            AboutSectionCard(
                title = stringResource(R.string.morph_group_button),
                subtitle = glassSubtitle,
            ) {
                SliderRow(stringResource(R.string.morph_blur), s.triggerBlur, 0f..40f, enabled = !kyant) { update { copy(triggerBlur = it) } }
                ChoiceRow(stringResource(R.string.morph_tint_color), tints, s.triggerTintColor.toString()) { update { copy(triggerTintColor = it.toInt()) } }
                OptionalSliderRow(stringResource(R.string.morph_tint_opacity), s.triggerTintOpacity, 0f..1f, 0.3f, enabled = !kyant) { update { copy(triggerTintOpacity = it) } }
                SliderRow(stringResource(R.string.morph_saturation), s.triggerSaturation, 0f..2f, enabled = !kyant) { update { copy(triggerSaturation = it) } }
                SliderRow(stringResource(R.string.morph_refraction), s.triggerRefraction, 0f..2f, enabled = !kyant) { update { copy(triggerRefraction = it) } }
                SliderRow(stringResource(R.string.morph_rim), s.triggerRim, 0f..2f, enabled = !kyant) { update { copy(triggerRim = it) } }
                SliderRow(stringResource(R.string.morph_shine), s.triggerShine, 0f..2f) { update { copy(triggerShine = it) } }
                SliderRow(stringResource(R.string.morph_jelly), s.triggerJelly, 0f..2f) { update { copy(triggerJelly = it) } }
            }
        }
        item(key = "options") {
            AboutSectionCard(title = stringResource(R.string.morph_group_options)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.morph_glass), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = s.glass, onCheckedChange = { update { copy(glass = it) } })
                }
                OptionalSliderRow(stringResource(R.string.morph_corner), s.cornerRadius, 0f..30f, 20f, "dp") { update { copy(cornerRadius = it) } }
                ChoiceRow(
                    stringResource(R.string.morph_scheme),
                    listOf(
                        "auto" to auto,
                        "light" to stringResource(R.string.morph_light),
                        "dark" to stringResource(R.string.morph_dark),
                    ),
                    s.colorScheme,
                ) { update { copy(colorScheme = it) } }
                ChoiceRow(
                    stringResource(R.string.morph_align),
                    listOf(
                        "auto" to auto,
                        "start" to stringResource(R.string.morph_start),
                        "center" to stringResource(R.string.morph_center),
                        "end" to stringResource(R.string.morph_end),
                    ),
                    s.alignment,
                ) { update { copy(alignment = it) } }
                OptionalSliderRow(stringResource(R.string.morph_width), s.menuWidth, 250f..400f, 250f, "dp") { update { copy(menuWidth = it) } }
            }
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String = "",
    enabled: Boolean = true,
    onCommit: (Float) -> Unit,
) {
    var v by remember(value) { mutableFloatStateOf(value.coerceIn(range.start, range.endInclusive)) }
    Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f).padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text("%.2f%s".format(v, unit), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = v, onValueChange = { v = it }, onValueChangeFinished = { onCommit(v) }, valueRange = range, enabled = enabled)
    }
}

/** A slider with an Auto switch. Negative value = auto (original default). */
@Composable
private fun OptionalSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    startValue: Float,
    unit: String = "",
    enabled: Boolean = true,
    onCommit: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.morph_auto), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Switch(
                modifier = Modifier.padding(start = 8.dp),
                checked = value < 0f,
                enabled = enabled,
                onCheckedChange = { isAuto -> onCommit(if (isAuto) -1f else startValue) },
            )
        }
        if (value >= 0f) SliderRow(title, value, range, unit, enabled, onCommit)
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (key, label) ->
                val on = key == selected
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onSelect(key) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
