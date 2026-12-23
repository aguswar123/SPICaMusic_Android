package me.spica27.spicamusic.addons.colorfulx

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.navigation.ColorfulXPreviewRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/** Row in the Add-ons list. Opens the temporary preview screen. */
@Composable
fun ColorfulXPreviewEntryRow() {
    val backStack = LocalBackStack.current
    AboutRow(
        title = stringResource(R.string.colorfulx_preview_title),
        subtitle = stringResource(R.string.colorfulx_preview_desc),
        icon = Icons.Default.Palette,
        onClick = { backStack.add(ColorfulXPreviewRoute) },
    )
}

/**
 * Temporary test screen for the engine: a full-screen gradient with a preset, speed,
 * render scale, noise and frame limit. The real settings screen replaces it later.
 */
@Composable
fun ColorfulXPreviewScreen() {
    val backStack = LocalBackStack.current
    var presetId by rememberSaveable { mutableStateOf(ColorfulXPreset.AURORA.id) }
    var speed by rememberSaveable { mutableFloatStateOf(0.2f) }
    var renderScale by rememberSaveable { mutableFloatStateOf(0.25f) }
    var noise by rememberSaveable { mutableFloatStateOf(0f) }
    var frameLimit by rememberSaveable { mutableIntStateOf(30) }
    val preset = ColorfulXPreset.fromId(presetId)
    val colors = remember(preset) { preset.colorsForUse() }

    Box(Modifier.fillMaxSize()) {
        ColorfulXBackground(
            colors = colors,
            modifier = Modifier.fillMaxSize(),
            speed = speed,
            noise = noise,
            frameLimit = frameLimit,
            renderScale = renderScale,
        )
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
        ) {
            IconButton(onClick = { backStack.removeLastOrNull() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.colorfulx_preview_back),
                    tint = Color.White,
                )
            }
            Text(
                text = stringResource(R.string.colorfulx_preview_title),
                color = Color.White,
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            )
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Text(
                    text = stringResource(R.string.colorfulx_preview_old_android),
                    color = Color.White,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Surface(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ColorfulXPreset.entries) { p ->
                            FilterChip(
                                selected = p == preset,
                                onClick = { presetId = p.id },
                                label = { Text(stringResource(p.nameRes)) },
                                colors =
                                    FilterChipDefaults.filterChipColors(
                                        labelColor = Color.White,
                                        selectedLabelColor = Color.Black,
                                        selectedContainerColor = Color.White,
                                    ),
                            )
                        }
                    }
                    PreviewSlider(stringResource(R.string.colorfulx_preview_speed), speed, 0f..2f) { speed = it }
                    PreviewSlider(stringResource(R.string.colorfulx_preview_scale), renderScale, 0.1f..1f) { renderScale = it }
                    PreviewSlider(stringResource(R.string.colorfulx_preview_noise), noise, 0f..1f) { noise = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0 to R.string.colorfulx_preview_unlimited,
                            30 to R.string.colorfulx_preview_fps_30,
                            60 to R.string.colorfulx_preview_fps_60,
                        ).forEach { (fps, label) ->
                            FilterChip(
                                selected = frameLimit == fps,
                                onClick = { frameLimit = fps },
                                label = { Text(stringResource(label)) },
                                colors =
                                    FilterChipDefaults.filterChipColors(
                                        labelColor = Color.White,
                                        selectedLabelColor = Color.Black,
                                        selectedContainerColor = Color.White,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White)
            Text("%.2f".format(value), color = Color.White)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
