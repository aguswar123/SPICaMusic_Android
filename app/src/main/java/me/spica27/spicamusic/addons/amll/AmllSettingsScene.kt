package me.spica27.spicamusic.addons.amll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AmllSettingsRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject
import java.util.Locale

/** Row shown in the Add-ons list. Opens the AMLL lyrics screen. */
@Composable
fun AmllEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(AmllLyricsAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.amll_title),
        subtitle = stringResource(if (on) R.string.amll_entry_on else R.string.amll_entry_off),
        icon = Icons.Default.Extension,
        onClick = { backStack.add(AmllSettingsRoute) },
    )
}

@Composable
fun AmllSettingsScreen() {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val own by manager.addonSwitch(AmllLyricsAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = true)
    val s = rememberAmllSettings()

    fun save(new: AmllSettings) {
        scope.launch { prefs.setString(AmllSettingsKey, new.encode()) }
    }

    fun saveTiming(new: AmllTimingOptions) = save(s.copy(timing = new))

    AboutScaffold(title = stringResource(R.string.amll_title)) {
        item(key = "switch") {
            AboutSectionCard(title = stringResource(R.string.amll_title), subtitle = stringResource(R.string.amll_desc)) {
                SwitchRow(R.string.amll_enable, if (master) null else R.string.amll_master_off, own) {
                    scope.launch { manager.setEnabled(AmllLyricsAddon, it) }
                }
            }
        }
        item(key = "position") {
            AboutSectionCard(title = stringResource(R.string.amll_section_position)) {
                SettingSlider(R.string.amll_align_position, s.alignPosition, 0f..1f, { "${(it * 100).toInt()}%" }) {
                    save(s.copy(alignPosition = it))
                }
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.amll_anchor_top, R.string.amll_anchor_center, R.string.amll_anchor_bottom)
                        .forEachIndexed { index, label ->
                            FilterChip(
                                selected = s.alignAnchor.ordinal == index,
                                onClick = { save(s.copy(alignAnchor = AmllAnchor.entries[index])) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                }
                SettingSlider(R.string.amll_overscan, s.overscan, 0f..1000f, { "${it.toInt()} dp" }) {
                    save(s.copy(overscan = it))
                }
            }
        }
        item(key = "spring") {
            AboutSectionCard(title = stringResource(R.string.amll_section_motion)) {
                SwitchRow(R.string.amll_spring, null, s.spring) { save(s.copy(spring = it)) }
                SwitchRow(R.string.amll_custom_spring, R.string.amll_custom_spring_desc, s.customSpring) {
                    save(s.copy(customSpring = it))
                }
                if (s.customSpring) {
                    SettingSlider(R.string.amll_mass, s.mass, 0.1f..5f, ::decimal) { save(s.copy(mass = it)) }
                    SettingSlider(R.string.amll_damping, s.damping, 1f..60f, ::decimal) { save(s.copy(damping = it)) }
                    SettingSlider(R.string.amll_stiffness, s.stiffness, 10f..400f, ::decimal) { save(s.copy(stiffness = it)) }
                    SettingSlider(R.string.amll_scale_mass, s.scaleMass, 0.1f..5f, ::decimal) { save(s.copy(scaleMass = it)) }
                    SettingSlider(R.string.amll_scale_damping, s.scaleDamping, 1f..60f, ::decimal) {
                        save(s.copy(scaleDamping = it))
                    }
                    SettingSlider(R.string.amll_scale_stiffness, s.scaleStiffness, 10f..400f, ::decimal) {
                        save(s.copy(scaleStiffness = it))
                    }
                }
            }
        }
        item(key = "text") {
            AboutSectionCard(title = stringResource(R.string.amll_section_text)) {
                SettingSlider(R.string.amll_sub_opacity, s.subOpacity, 0.2f..1f, { "${(it * 100).toInt()}%" }) {
                    save(s.copy(subOpacity = it))
                }
                SettingSlider(R.string.amll_side_padding, s.sidePadding, 8f..72f, { "${it.toInt()} dp" }) {
                    save(s.copy(sidePadding = it))
                }
                SettingSlider(R.string.amll_text_size, s.textScale, 0.6f..1.6f, { "${(it * 100).toInt()}%" }) { save(s.copy(textScale = it)) }
                SettingSlider(R.string.amll_line_gap, s.lineGap, 0f..40f, { "${it.toInt()} dp" }) { save(s.copy(lineGap = it)) }
            }
        }
        item(key = "background") {
            AboutSectionCard(title = stringResource(R.string.amll_section_background)) {
                SwitchRow(R.string.amll_bg_keep, R.string.amll_bg_keep_desc, s.bgKeepSpace) {
                    save(s.copy(bgKeepSpace = it))
                }
                SwitchRow(R.string.amll_bg_below, R.string.amll_bg_below_desc, s.bgAlwaysBelow) {
                    save(s.copy(bgAlwaysBelow = it))
                }
                SettingSlider(R.string.amll_bg_opacity, s.bgOpacity, 0.1f..1f, { "${(it * 100).toInt()}%" }) { save(s.copy(bgOpacity = it)) }
                SettingSlider(R.string.amll_bg_text, s.bgTextScale, 0.5f..1f, { "${(it * 100).toInt()}%" }) { save(s.copy(bgTextScale = it)) }
                SettingSlider(R.string.amll_bg_start, s.bgStartSize, 40f..100f, { "${it.toInt()}%" }) { save(s.copy(bgStartSize = it)) }
            }
        }
        item(key = "duet") {
            AboutSectionCard(title = stringResource(R.string.amll_section_duet)) {
                SettingSlider(R.string.amll_duet_gap, s.duetGap, 0f..30f, { "${it.toInt()}%" }) { save(s.copy(duetGap = it)) }
            }
        }
        item(key = "words") {
            AboutSectionCard(title = stringResource(R.string.amll_section_words)) {
                SwitchRow(R.string.amll_sweep, null, s.sweep) { save(s.copy(sweep = it)) }
                if (s.sweep) {
                    SettingSlider(R.string.amll_unsung, s.unsungLevel, 0.1f..0.9f, { "${(it * 100).toInt()}%" }) {
                        save(s.copy(unsungLevel = it))
                    }
                    SettingSlider(R.string.amll_edge, s.edgeWidth, 0.05f..1.5f, ::decimal) { save(s.copy(edgeWidth = it)) }
                }
            }
        }
        item(key = "float") {
            AboutSectionCard(title = stringResource(R.string.amll_section_float)) {
                SwitchRow(R.string.amll_float, null, s.wordFloat) { save(s.copy(wordFloat = it)) }
                SwitchRow(R.string.amll_smooth_float, R.string.amll_smooth_float_desc, s.smoothFloat) {
                    save(s.copy(smoothFloat = it))
                }
                if (s.wordFloat) {
                    SettingSlider(
                        R.string.amll_float_height,
                        s.floatHeight,
                        0.01f..0.2f,
                        { "${(it * 100).toInt()}%" },
                    ) { save(s.copy(floatHeight = it)) }
                    SettingSlider(R.string.amll_float_time, s.floatMs, 200f..3000f, { "${it.toInt()} ms" }) {
                        save(s.copy(floatMs = it))
                    }
                }
            }
        }
        item(key = "held") {
            AboutSectionCard(title = stringResource(R.string.amll_section_held)) {
                SwitchRow(R.string.amll_held, null, s.emphasis) { save(s.copy(emphasis = it)) }
                if (s.emphasis) {
                    SwitchRow(R.string.amll_held_fit, R.string.amll_held_fit_desc, s.heldFit) { save(s.copy(heldFit = it)) }
                    SettingSlider(R.string.amll_held_strength, s.emphasisStrength, 0.2f..3f, ::decimal) {
                        save(s.copy(emphasisStrength = it))
                    }
                    SwitchRow(R.string.amll_glow, null, s.glow) { save(s.copy(glow = it)) }
                    if (s.glow) {
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = s.appGlow,
                                onClick = { save(s.copy(appGlow = true)) },
                                label = { Text(stringResource(R.string.amll_glow_app)) },
                            )
                            FilterChip(
                                selected = !s.appGlow,
                                onClick = { save(s.copy(appGlow = false)) },
                                label = { Text(stringResource(R.string.amll_glow_amll)) },
                            )
                        }
                        SettingSlider(R.string.amll_glow_size, s.glowSize, 0.3f..3f, ::decimal) { save(s.copy(glowSize = it)) }
                        SettingSlider(R.string.amll_glow_strength, s.glowStrength, 0.2f..3f, ::decimal) {
                            save(s.copy(glowStrength = it))
                        }
                    }
                    SettingSlider(R.string.amll_held_time, s.emphasisMs, 500f..3000f, { "${it.toInt()} ms" }) {
                        save(s.copy(emphasisMs = it))
                    }
                    SettingSlider(R.string.amll_held_letters, s.emphasisLetters, 2f..15f, { "${it.toInt()}" }) {
                        save(s.copy(emphasisLetters = it))
                    }
                }
            }
        }
        item(key = "interlude") {
            AboutSectionCard(title = stringResource(R.string.amll_section_interlude)) {
                SwitchRow(R.string.amll_dots, null, s.dots) { save(s.copy(dots = it)) }
                if (s.dots) {
                    SettingSlider(R.string.amll_gap, s.interludeGap, 3f..20f, { "${decimal(it)} s" }) {
                        save(s.copy(interludeGap = it))
                    }
                    SettingSlider(R.string.amll_dot_size, s.dotSize, 0.5f..2.5f, ::decimal) { save(s.copy(dotSize = it)) }
                }
                SwitchRow(R.string.amll_credits, R.string.amll_credits_desc, s.credits) { save(s.copy(credits = it)) }
            }
        }
        item(key = "roman") {
            AboutSectionCard(title = stringResource(R.string.amll_section_roman)) {
                SwitchRow(R.string.amll_word_roman, R.string.amll_word_roman_desc, s.wordRoman) { save(s.copy(wordRoman = it)) }
                if (s.wordRoman) {
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to R.string.amll_roman_above, false to R.string.amll_roman_below).forEach { (top, label) ->
                            FilterChip(
                                selected = s.romanTop == top,
                                onClick = { save(s.copy(romanTop = top)) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0f to R.string.amll_roman_left,
                            0.5f to R.string.amll_roman_middle,
                            1f to R.string.amll_roman_right,
                        ).forEach { (align, label) ->
                            FilterChip(
                                selected = s.romanAlign == align,
                                onClick = { save(s.copy(romanAlign = align)) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                    SettingSlider(R.string.amll_roman_size, s.romanScale, 0.3f..0.8f, { "${(it * 100).toInt()}%" }) {
                        save(s.copy(romanScale = it))
                    }
                }
            }
        }
        item(key = "ruby") {
            AboutSectionCard(title = stringResource(R.string.amll_section_ruby)) {
                SwitchRow(R.string.amll_ruby, R.string.amll_ruby_desc, s.ruby) { save(s.copy(ruby = it)) }
                if (s.ruby) {
                    SettingSlider(R.string.amll_ruby_size, s.rubyScale, 0.3f..0.8f, { "${(it * 100).toInt()}%" }) {
                        save(s.copy(rubyScale = it))
                    }
                }
            }
        }
        item(key = "words-extra") {
            AboutSectionCard(title = stringResource(R.string.amll_section_mask)) {
                ChoiceRow(
                    listOf(R.string.amll_mask_off, R.string.amll_mask_full, R.string.amll_mask_partial),
                    s.maskMode.toInt(),
                ) { save(s.copy(maskMode = it.toFloat())) }
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmllMaskChars.forEachIndexed { index, char ->
                        FilterChip(
                            selected = s.maskChar.toInt() == index,
                            onClick = { save(s.copy(maskChar = index.toFloat())) },
                            label = { Text(char.toString()) },
                        )
                    }
                }
                SwitchRow(R.string.amll_balance, R.string.amll_balance_desc, s.balance) { save(s.copy(balance = it)) }
                SwitchRow(R.string.amll_song_part, null, s.songPartLabel) { save(s.copy(songPartLabel = it)) }
                SwitchRow(R.string.amll_singer, null, s.singerLabel) { save(s.copy(singerLabel = it)) }
            }
        }
        item(key = "blend") {
            AboutSectionCard(title = stringResource(R.string.amll_section_blend), subtitle = stringResource(R.string.amll_blend_hint)) {
                listOf(
                    listOf(R.string.amll_blend_off, R.string.amll_blend_plus, R.string.amll_blend_screen),
                    listOf(R.string.amll_blend_overlay, R.string.amll_blend_soft, R.string.amll_blend_dodge),
                ).forEachIndexed { row, labels ->
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        labels.forEachIndexed { column, label ->
                            val choice = row * 3 + column
                            FilterChip(
                                selected = s.blend.toInt() == choice,
                                onClick = { save(s.copy(blend = choice.toFloat())) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                }
            }
        }
        item(key = "depth") {
            AboutSectionCard(title = stringResource(R.string.amll_section_depth)) {
                SwitchRow(R.string.amll_scale, R.string.amll_scale_desc, s.scale) { save(s.copy(scale = it)) }
                if (s.scale) {
                SettingSlider(R.string.amll_scale_size, s.scaleSize, 70f..100f, { "${it.toInt()}%" }) { save(s.copy(scaleSize = it)) }
                }
                SwitchRow(R.string.amll_blur, R.string.amll_blur_desc, s.blur) { save(s.copy(blur = it)) }
                if (s.blur) {
                SettingSlider(R.string.amll_blur_step, s.blurStep, 0.1f..3f, ::decimal) { save(s.copy(blurStep = it)) }
                SettingSlider(R.string.amll_blur_max, s.blurMax, 1f..20f, { "${it.toInt()} dp" }) { save(s.copy(blurMax = it)) }
                }
                SwitchRow(R.string.amll_hide_passed, null, s.hidePassed) { save(s.copy(hidePassed = it)) }
                SettingSlider(R.string.amll_current_opacity, s.currentOpacity, 0.3f..1f, { "${(it * 100).toInt()}%" }) { save(s.copy(currentOpacity = it)) }
                SettingSlider(R.string.amll_dim_level, s.dimLevel, 0.05f..1f, { "${(it * 100).toInt()}%" }) { save(s.copy(dimLevel = it)) }
                SettingSlider(R.string.amll_fade, s.fadeSeconds, 0f..1.5f, { "${String.format(Locale.US, "%.2f", it)} s" }) { save(s.copy(fadeSeconds = it)) }
            }
        }
        item(key = "scrolling") {
            AboutSectionCard(title = stringResource(R.string.amll_section_scrolling)) {
                SettingSlider(R.string.amll_cascade, s.cascadeMs, 0f..150f, { "${it.toInt()} ms" }) { save(s.copy(cascadeMs = it)) }
                SettingSlider(R.string.amll_resume, s.resumeSeconds, 0f..5f, { "${decimal(it)} s" }) { save(s.copy(resumeSeconds = it)) }
                SettingSlider(R.string.amll_friction, s.friction, 0.85f..0.99f, { String.format(Locale.US, "%.2f", it) }) { save(s.copy(friction = it)) }
                SwitchRow(R.string.amll_return_far, R.string.amll_return_far_desc, s.returnFar) {
                    save(s.copy(returnFar = it))
                }
                if (s.returnFar) {
                    SettingSlider(R.string.amll_return_delay, s.returnDelay, 1f..10f, { "${decimal(it)} s" }) {
                        save(s.copy(returnDelay = it))
                    }
                }
            }
        }
        item(key = "timing") {
            AboutSectionCard(title = stringResource(R.string.amll_section_timing)) {
                SwitchRow(R.string.amll_advance, R.string.amll_advance_desc, s.timing.advanceStart) {
                    saveTiming(s.timing.copy(advanceStart = it))
                }
                SwitchRow(R.string.amll_overlaps, R.string.amll_overlaps_desc, s.timing.cutOverlaps) {
                    saveTiming(s.timing.copy(cutOverlaps = it))
                }
                SwitchRow(R.string.amll_sync_bg, null, s.timing.syncBackground) {
                    saveTiming(s.timing.copy(syncBackground = it))
                }
                SwitchRow(R.string.amll_line_times, null, s.timing.resetLineTimes) {
                    saveTiming(s.timing.copy(resetLineTimes = it))
                }
                SwitchRow(R.string.amll_spaces, null, s.timing.normalizeSpaces) {
                    saveTiming(s.timing.copy(normalizeSpaces = it))
                }
            }
        }
        item(key = "reset") {
            TextButton(onClick = { save(AmllSettings()) }) { Text(stringResource(R.string.amll_reset)) }
        }
    }
}

@Composable
private fun ChoiceRow(
    labels: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            FilterChip(selected = selected == index, onClick = { onSelect(index) }, label = { Text(stringResource(label)) })
        }
    }
}

private fun decimal(value: Float): String = String.format(Locale.US, "%.1f", value)

@Composable
private fun SwitchRow(
    title: Int,
    subtitle: Int?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    AboutRow(
        title = stringResource(title),
        subtitle = subtitle?.let { stringResource(it) },
        icon = Icons.Default.Extension,
        onClick = { onChange(!checked) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
    )
}

@Composable
private fun SettingSlider(
    title: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onSave: (Float) -> Unit,
) {
    var live by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(title) + ": " + format(live),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Slider(value = live, onValueChange = { live = it }, valueRange = range, onValueChangeFinished = { onSave(live) })
    }
}
