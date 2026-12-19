package me.spica27.spicamusic.addons.animation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import java.util.Locale
import kotlin.math.roundToInt

/** Settings of the Rows animation (the morph of Albums and Artists when the grid count changes). */
@Composable
fun RowsAnimationScreen() {
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val anim = rememberRowsAnimation()

    fun save(
        key: Preferences.Key<String>,
        value: Float,
    ) {
        scope.launch { prefs.setFloat(key, value) }
    }

    AboutScaffold(title = stringResource(R.string.anim_rows)) {
        item(key = "settings") {
            AboutSectionCard(title = stringResource(R.string.anim_rows)) {
                AboutRow(
                    title = stringResource(R.string.anim_rows),
                    subtitle = stringResource(R.string.anim_rows_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(RowsOnKey, if (anim.on) 0f else 1f) },
                    trailingContent = {
                        Switch(checked = anim.on, onCheckedChange = { save(RowsOnKey, if (it) 1f else 0f) })
                    },
                )
                AboutItemDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.anim_rows_style))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            RowsStyleScale to R.string.anim_rows_style_scale,
                            RowsStyleSlide to R.string.anim_rows_style_slide,
                            RowsStyleFade to R.string.anim_rows_style_fade,
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = anim.style == id,
                                onClick = { save(RowsStyleKey, id.toFloat()) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                    Text(stringResource(R.string.anim_rows_motion))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            RowsTypeSpring to R.string.anim_rows_spring,
                            RowsTypeTween to R.string.anim_rows_tween,
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = anim.spring == (id == RowsTypeSpring),
                                onClick = { save(RowsTypeKey, id.toFloat()) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                    if (anim.spring) {
                        RowsSlider(R.string.anim_rows_damping, anim.damping, 0.2f..1f, 15, { String.format(Locale.US, "%.2f", it) }) {
                            save(RowsDampingKey, it)
                        }
                        RowsSlider(R.string.anim_rows_stiffness, anim.stiffness, 50f..1500f, 28, { it.roundToInt().toString() }) {
                            save(RowsStiffnessKey, it)
                        }
                    } else {
                        RowsSlider(R.string.anim_rows_time, anim.time, 100f..1200f, 21, { it.roundToInt().toString() + " ms" }) {
                            save(RowsTimeKey, it)
                        }
                        Text(stringResource(R.string.anim_rows_easing))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                RowsEaseLinear to R.string.anim_rows_ease_linear,
                                RowsEaseSmooth to R.string.anim_rows_ease_smooth,
                                RowsEaseEmphasized to R.string.anim_rows_ease_emphasized,
                            ).forEach { (id, label) ->
                                FilterChip(
                                    selected = anim.easing == id,
                                    onClick = { save(RowsEasingKey, id.toFloat()) },
                                    label = { Text(stringResource(label)) },
                                )
                            }
                        }
                    }
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.anim_reset),
                    icon = Icons.Default.Settings,
                    onClick = {
                        save(RowsStyleKey, RowsStyleScale.toFloat())
                        save(RowsTypeKey, RowsTypeSpring.toFloat())
                        save(RowsDampingKey, RowsDefaultDamping)
                        save(RowsStiffnessKey, RowsDefaultStiffness)
                        save(RowsTimeKey, RowsDefaultTime)
                        save(RowsEasingKey, RowsEaseEmphasized.toFloat())
                    },
                )
            }
        }
    }
}

@Composable
private fun RowsSlider(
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
