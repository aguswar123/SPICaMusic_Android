package me.spica27.spicamusic.addons.lgui.ios27

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.liquidglass.components.LiquidSlider
import me.spica27.spicamusic.addons.liquidglass.components.LiquidToggle

/*
 * iOS 27 style input rows. The switch and the slider are the Liquid glass v2 ones
 * (Android 13 and up); older phones get the Material switch and slider.
 * They sample a flat group-colored backdrop, like the design reference does.
 */

@Composable
private fun Ios27Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val group = LocalIos27Colors.current.group
        val backdrop = rememberCanvasBackdrop { drawRect(group) }
        LiquidToggle(
            selected = { checked },
            onSelect = onCheckedChange,
            backdrop = backdrop,
        )
    } else {
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** A row with a switch at the end. The whole row toggles. */
@Composable
internal fun Ios27SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
) {
    Ios27ListRow(
        title = label,
        subtitle = subtitle,
        detail = detail,
        modifier =
            modifier.semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            },
        trailing = { Ios27Switch(checked, onCheckedChange) },
        onClick = { onCheckedChange(!checked) },
        disclosure = false,
    )
}

/**
 * A slider row. [value] runs from 0 to 1. [valueText] is shown at the end of the label line.
 * [leading] and [trailing] are small symbols at both ends of the slider.
 */
@Composable
internal fun Ios27SliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalIos27Colors.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = Ios27Tokens.RowPadding, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = colors.label,
                style = Ios27Tokens.Type.Footnote,
                modifier = Modifier.weight(1f),
            )
            if (valueText != null) {
                Text(valueText, color = colors.secondaryLabel, style = Ios27Tokens.Type.Footnote)
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = Ios27Tokens.RowHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Box(
                Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = label
                        progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                        setProgress { target ->
                            onValueChange(target.coerceIn(0f, 1f))
                            true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val group = colors.group
                    val backdrop = rememberCanvasBackdrop { drawRect(group) }
                    LiquidSlider(
                        value = { value },
                        onValueChange = onValueChange,
                        valueRange = 0f..1f,
                        visibilityThreshold = 0.001f,
                        backdrop = backdrop,
                    )
                } else {
                    Slider(value = value, onValueChange = onValueChange, valueRange = 0f..1f)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
    }
}

@Composable
private fun StepperButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalIos27Colors.current
    Box(
        Modifier
            .width(46.dp)
            .fillMaxHeight()
            .ios27Pressable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = Ios27Tokens.Type.Title3,
            color = if (enabled) colors.label else colors.secondaryLabel.copy(alpha = 0.4f),
        )
    }
}

/** A row with a - and + stepper. The value is shown as detail text. */
@Composable
internal fun Ios27StepperRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange = 0..99,
    valueText: String = value.toString(),
) {
    val colors = LocalIos27Colors.current
    val decrease = stringResource(R.string.lgui_ctl_decrease, label)
    val increase = stringResource(R.string.lgui_ctl_increase, label)
    Ios27ListRow(
        title = label,
        detail = valueText,
        modifier = modifier,
        trailing = {
            Row(
                Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.pressed),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepperButton("\u2212", decrease, value > range.first) {
                    onValueChange((value - 1).coerceIn(range))
                }
                Spacer(Modifier.width(1.dp).height(16.dp).background(colors.separator))
                StepperButton("+", increase, value < range.last) {
                    onValueChange((value + 1).coerceIn(range))
                }
            }
        },
        disclosure = false,
    )
}

/** A row with the label at the start and an editable text at the end. */
@Composable
internal fun Ios27TextFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
) {
    val colors = LocalIos27Colors.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Ios27Tokens.RowHeight)
            .padding(horizontal = Ios27Tokens.RowPadding, vertical = Ios27Tokens.RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = colors.label, style = Ios27Tokens.Type.Body)
        Spacer(Modifier.width(16.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            textStyle = Ios27Tokens.Type.Body.copy(color = colors.label, textAlign = TextAlign.End),
            cursorBrush = SolidColor(colors.blue),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            color = colors.secondaryLabel.copy(alpha = 0.6f),
                            style = Ios27Tokens.Type.Body,
                            textAlign = TextAlign.End,
                        )
                    }
                    inner()
                }
            },
        )
    }
}
