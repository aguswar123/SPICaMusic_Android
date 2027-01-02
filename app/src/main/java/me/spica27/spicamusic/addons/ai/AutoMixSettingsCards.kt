package me.spica27.spicamusic.addons.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artworkflow.FlowSliderRow
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * The settings cards of the AutoMix page. [change] shows a value at once (while a slider is
 * dragged), [apply] shows and saves it. [latest] is what is shown right now.
 */
internal fun LazyListScope.autoMixSettingsItems(
    s: AutoMixSettings,
    latest: () -> AutoMixSettings,
    change: (AutoMixSettings) -> Unit,
    apply: (AutoMixSettings) -> Unit,
) {
    item(key = "mix") {
        AboutSectionCard(title = stringResource(R.string.automix_section_mix)) {
            ChoiceRow(
                title = stringResource(R.string.automix_mode),
                choices =
                    listOf(
                        AutoMixSettings.SMART to stringResource(R.string.automix_mode_smart),
                        AutoMixSettings.FIXED to stringResource(R.string.automix_mode_fixed),
                    ),
                selected = s.mode,
                onSelect = { apply(s.copy(mode = it)) },
            )
            if (s.mode == AutoMixSettings.FIXED) {
                FlowSliderRow(
                    title = stringResource(R.string.automix_fixed_duration),
                    valueText = stringResource(R.string.automix_seconds, s.fixedSeconds.roundToInt()),
                    value = s.fixedSeconds,
                    range = AutoMixSettings.FixedRange,
                    onChange = { change(s.copy(fixedSeconds = it.roundToInt().toFloat())) },
                    onDone = { apply(latest()) },
                )
            }
            ChoiceRow(
                title = stringResource(R.string.automix_curve),
                choices =
                    listOf(
                        AutoMixSettings.EQUAL_POWER to stringResource(R.string.automix_curve_equal_power),
                        AutoMixSettings.SMOOTH to stringResource(R.string.automix_curve_smooth),
                        AutoMixSettings.LINEAR to stringResource(R.string.automix_curve_linear),
                    ),
                selected = s.fadeCurve,
                onSelect = { apply(s.copy(fadeCurve = it)) },
            )
            FlowSliderRow(
                title = stringResource(R.string.automix_prepare),
                valueText = stringResource(R.string.automix_prepare_value, s.prepareSeconds.roundToInt()),
                value = s.prepareSeconds,
                range = AutoMixSettings.PrepareRange,
                onChange = { change(s.copy(prepareSeconds = (it / 10).roundToInt() * 10f)) },
                onDone = { apply(latest()) },
            )
        }
    }
    if (s.mode == AutoMixSettings.SMART) {
        item(key = "smart") {
            AboutSectionCard(title = stringResource(R.string.automix_section_smart)) {
                ChoiceRow(
                    title = stringResource(R.string.automix_length),
                    choices = listOf(4, 8, 16).map { it to stringResource(R.string.automix_bars, it) },
                    selected = s.transitionBars,
                    onSelect = { apply(s.copy(transitionBars = it)) },
                )
                ChoiceRow(
                    title = stringResource(R.string.automix_end_early),
                    choices =
                        listOf(0 to stringResource(R.string.automix_play_to_end)) +
                            listOf(2, 4, 8).map { it to stringResource(R.string.automix_bars, it) },
                    selected = s.tailCutBars,
                    onSelect = { apply(s.copy(tailCutBars = it)) },
                )
                SwitchRow(
                    title = stringResource(R.string.automix_tempo),
                    subtitle = stringResource(R.string.automix_tempo_desc),
                    checked = s.tempoMatching,
                    onChange = { apply(s.copy(tempoMatching = it)) },
                )
                if (s.tempoMatching) {
                    // Half steps: 1, 1.5, 2 ... 8.
                    val tempo = s.maxTempoPercent
                    FlowSliderRow(
                        title = stringResource(R.string.automix_max_tempo),
                        valueText =
                            stringResource(
                                R.string.automix_percent,
                                if (tempo % 1f == 0f) tempo.toInt().toString() else tempo.toString(),
                            ),
                        value = tempo,
                        range = AutoMixSettings.TempoRange,
                        onChange = { change(s.copy(maxTempoPercent = (it * 2).roundToInt() / 2f)) },
                        onDone = { apply(latest()) },
                    )
                }
                SwitchRow(
                    title = stringResource(R.string.automix_skip_quiet),
                    subtitle = stringResource(R.string.automix_skip_quiet_desc),
                    checked = s.skipQuietOpening,
                    onChange = { apply(s.copy(skipQuietOpening = it)) },
                )
                FlowSliderRow(
                    title = stringResource(R.string.automix_confidence),
                    valueText = stringResource(R.string.automix_percent, (s.minConfidence * 100).roundToInt().toString()),
                    value = s.minConfidence,
                    range = AutoMixSettings.ConfidenceRange,
                    onChange = { change(s.copy(minConfidence = (it * 50).roundToInt() / 50f)) },
                    onDone = { apply(latest()) },
                )
                ChoiceRow(
                    title = stringResource(R.string.automix_fallback),
                    choices =
                        listOf(
                            AutoMixSettings.FALLBACK_CROSSFADE to stringResource(R.string.automix_fallback_crossfade),
                            AutoMixSettings.FALLBACK_SHORT to stringResource(R.string.automix_fallback_short),
                            AutoMixSettings.FALLBACK_NORMAL to stringResource(R.string.automix_fallback_normal),
                        ),
                    selected = s.fallback,
                    onSelect = { apply(s.copy(fallback = it)) },
                )
            }
        }
    }
    item(key = "reset") {
        AboutSectionCard(title = stringResource(R.string.automix_section_reset)) {
            AboutRow(
                title = stringResource(R.string.automix_reset),
                subtitle = stringResource(R.string.automix_reset_desc),
                icon = Icons.Default.AutoAwesome,
                onClick = { apply(AutoMixSettings()) },
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    AboutRow(
        title = title,
        subtitle = subtitle,
        icon = Icons.Default.AutoAwesome,
        onClick = { onChange(!checked) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
    )
}

/** Chips that wrap to a new line on narrow phones. */
@Composable
private fun ChoiceRow(
    title: String,
    choices: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.Large, vertical = Spacing.Small)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
            choices.forEach { (value, label) ->
                FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
            }
        }
    }
}
