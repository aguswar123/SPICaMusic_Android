package me.spica27.spicamusic.addons.colorfulx

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artworkflow.takePlayerFromArtworkFlow
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.ColorfulXArtworkRoute
import me.spica27.spicamusic.ui.navigation.ColorfulXRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.theme.Spacing
import org.koin.compose.koinInject

/** Row in the Add-ons list. Opens the ColorfulX settings. */
@Composable
fun ColorfulXEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(ColorfulXAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.colorfulx_title),
        subtitle = stringResource(if (on) R.string.colorfulx_entry_on else R.string.colorfulx_entry_off),
        icon = Icons.Default.Palette,
        onClick = { backStack.add(ColorfulXRoute) },
    )
}

/**
 * ColorfulX settings. The live gradient is drawn behind the list, so every change shows at once.
 * "Hold to peek" hides the list while you press it.
 */
@Composable
fun ColorfulXSettingsScreen() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val prefs = koinInject<PreferencesManager>()
    val store = remember(prefs) { ColorfulXStore(prefs) }
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val own by manager.addonSwitch(ColorfulXAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)
    val saved by store.flow.collectAsStateWithLifecycle(initialValue = ColorfulXSettings())

    // `live` follows the sliders while dragging; it is saved when the finger lifts.
    var live by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) { live = saved }
    var peek by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pickerIndex by remember { mutableStateOf<Int?>(null) }

    val finish: () -> Unit = {
        val now = live
        scope.launch { store.save(saved, now) }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch { preview = withContext(Dispatchers.IO) { decodeSmall(context, uri) } }
            }
        }

    val colors =
        remember(
            live.source,
            live.presetId,
            live.customColors,
            live.maxColors,
            live.saturationBoost,
            live.brightnessLimit,
            live.repeats,
            preview,
        ) {
            when (live.source) {
                ColorfulXSource.Artwork ->
                    preview?.let {
                        ColorfulXArtworkPalette.fromBitmap(it, live.maxColors, live.saturationBoost, live.brightnessLimit, live.repeats)
                    } ?: ColorfulXPreset.AURORA.colorsForUse()
                ColorfulXSource.Preset -> ColorfulXPreset.fromId(live.presetId).colorsForUse()
                ColorfulXSource.Custom -> live.customColors.map { it.toColorfulXColor() }
            }
        }

    Box(Modifier.fillMaxSize()) {
        ColorfulXBackground(
            colors = colors,
            modifier = Modifier.fillMaxSize(),
            speed = live.speed,
            bias = live.bias,
            noise = live.noise,
            power = live.power,
            transitionSpeed = live.transitionSpeed,
            frameLimit = live.effectiveFrameLimit(context),
            renderScale = live.renderScale,
            repeats = live.repeats,
        )
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (peek) 0f else 1f }) {
            AboutScaffold(title = stringResource(R.string.colorfulx_title)) {
                item(key = "switch") {
                    AboutSectionCard(
                        title = stringResource(R.string.colorfulx_title),
                        subtitle = stringResource(R.string.colorfulx_desc),
                    ) {
                        AboutRow(
                            title = stringResource(R.string.colorfulx_enable),
                            subtitle = if (master) null else stringResource(R.string.colorfulx_master_off),
                            icon = Icons.Default.Palette,
                            onClick = { scope.launch { manager.setEnabled(ColorfulXAddon, !own) } },
                            trailingContent = {
                                Switch(
                                    checked = own,
                                    onCheckedChange = { scope.launch { manager.setEnabled(ColorfulXAddon, it) } },
                                )
                            },
                        )
                    }
                }
                item(key = "artwork") {
                    AboutSectionCard(
                        title = stringResource(R.string.colorfulx_artwork_title),
                        subtitle = stringResource(R.string.colorfulx_artwork_desc),
                    ) {
                        AboutRow(
                            title = stringResource(R.string.colorfulx_artwork_title),
                            subtitle = stringResource(R.string.colorfulx_artwork_row),
                            icon = Icons.Default.Palette,
                            onClick = { backStack.add(ColorfulXArtworkRoute) },
                        )
                    }
                }
                item(key = "colors") {
                    AboutSectionCard(title = stringResource(R.string.colorfulx_section_colors)) {
                        ChoiceChips(
                            labels =
                                listOf(
                                    stringResource(R.string.colorfulx_source_artwork),
                                    stringResource(R.string.colorfulx_source_preset),
                                    stringResource(R.string.colorfulx_source_custom),
                                ),
                            selected = live.source.ordinal,
                            onSelect = {
                                live = live.copy(source = ColorfulXSource.entries[it])
                                finish()
                            },
                        )
                        when (live.source) {
                            ColorfulXSource.Artwork -> {
                                AboutRow(
                                    title = stringResource(R.string.colorfulx_preview_image),
                                    subtitle =
                                        stringResource(
                                            if (preview == null) R.string.colorfulx_preview_image_none else R.string.colorfulx_preview_image_set,
                                        ),
                                    icon = Icons.Default.Palette,
                                    onClick = { picker.launch("image/*") },
                                )
                                SettingSlider(
                                    title = stringResource(R.string.colorfulx_max_colors),
                                    subtitle = stringResource(R.string.colorfulx_max_colors_desc),
                                    value = live.maxColors.toFloat(),
                                    range = 2f..6f,
                                    steps = 3,
                                    format = { it.toInt().toString() },
                                    onChange = { live = live.copy(maxColors = it.toInt()) },
                                    onFinish = finish,
                                )
                                SettingSlider(
                                    title = stringResource(R.string.colorfulx_saturation),
                                    value = live.saturationBoost,
                                    range = ColorfulXLimits.saturationBoost,
                                    format = { "${(it * 100).toInt()}%" },
                                    onChange = { live = live.copy(saturationBoost = it) },
                                    onFinish = finish,
                                )
                                SettingSlider(
                                    title = stringResource(R.string.colorfulx_brightness),
                                    subtitle = stringResource(R.string.colorfulx_brightness_desc),
                                    value = live.brightnessLimit,
                                    range = ColorfulXLimits.brightnessLimit,
                                    format = { "${(it * 100).toInt()}%" },
                                    onChange = { live = live.copy(brightnessLimit = it) },
                                    onFinish = finish,
                                )
                            }
                            ColorfulXSource.Preset ->
                                ChoiceChips(
                                    labels = ColorfulXPreset.entries.map { stringResource(it.nameRes) },
                                    selected = ColorfulXPreset.fromId(live.presetId).ordinal,
                                    onSelect = {
                                        live = live.copy(presetId = ColorfulXPreset.entries[it].id)
                                        finish()
                                    },
                                )
                            ColorfulXSource.Custom -> {
                                Row(
                                    Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
                                ) {
                                    live.customColors.forEachIndexed { i, c ->
                                        Box(
                                            Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(Color(c))
                                                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                .clickable(onClickLabel = stringResource(R.string.colorfulx_pick_color)) { pickerIndex = i },
                                        )
                                    }
                                }
                                Row(Modifier.padding(horizontal = Spacing.Medium)) {
                                    TextButton(
                                        enabled = live.customColors.size < ColorfulXLimits.customColorCount.last,
                                        onClick = {
                                            live = live.copy(customColors = live.customColors + live.customColors.last())
                                            finish()
                                        },
                                    ) { Text(stringResource(R.string.colorfulx_custom_add)) }
                                    TextButton(
                                        enabled = live.customColors.size > ColorfulXLimits.customColorCount.first,
                                        onClick = {
                                            live = live.copy(customColors = live.customColors.dropLast(1))
                                            finish()
                                        },
                                    ) { Text(stringResource(R.string.colorfulx_custom_remove)) }
                                }
                            }
                        }
                    }
                }
                item(key = "motion") {
                    AboutSectionCard(title = stringResource(R.string.colorfulx_section_motion)) {
                        SettingSlider(
                            title = stringResource(R.string.colorfulx_speed),
                            subtitle = stringResource(R.string.colorfulx_speed_desc),
                            value = live.speed,
                            range = ColorfulXLimits.speed,
                            format = { "%.2f".format(it) },
                            onChange = { live = live.copy(speed = it) },
                            onFinish = finish,
                        )
                        SettingSlider(
                            title = stringResource(R.string.colorfulx_transition),
                            subtitle = stringResource(R.string.colorfulx_transition_desc),
                            value = live.transitionSpeed,
                            range = ColorfulXLimits.transitionSpeed,
                            format = { "%.1f".format(it) },
                            onChange = { live = live.copy(transitionSpeed = it) },
                            onFinish = finish,
                        )
                        SwitchRow(
                            title = stringResource(R.string.colorfulx_repeats),
                            subtitle = stringResource(R.string.colorfulx_repeats_desc),
                            checked = live.repeats,
                            onChange = {
                                live = live.copy(repeats = it)
                                finish()
                            },
                        )
                    }
                }
                item(key = "look") {
                    AboutSectionCard(title = stringResource(R.string.colorfulx_section_look)) {
                        SettingSlider(
                            title = stringResource(R.string.colorfulx_bias),
                            subtitle = stringResource(R.string.colorfulx_bias_desc),
                            value = live.bias,
                            range = ColorfulXLimits.bias,
                            format = { "%.3f".format(it) },
                            onChange = { live = live.copy(bias = it) },
                            onFinish = finish,
                        )
                        SettingSlider(
                            title = stringResource(R.string.colorfulx_power),
                            subtitle = stringResource(R.string.colorfulx_power_desc),
                            value = live.power,
                            range = ColorfulXLimits.power,
                            format = { "%.1f".format(it) },
                            onChange = { live = live.copy(power = it) },
                            onFinish = finish,
                        )
                        SettingSlider(
                            title = stringResource(R.string.colorfulx_noise),
                            subtitle = stringResource(R.string.colorfulx_noise_desc),
                            value = live.noise,
                            range = ColorfulXLimits.noise,
                            format = { "${(it * 100).toInt()}%" },
                            onChange = { live = live.copy(noise = it) },
                            onFinish = finish,
                        )
                    }
                }
                item(key = "performance") {
                    AboutSectionCard(
                        title = stringResource(R.string.colorfulx_section_perf),
                        subtitle =
                            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
                                stringResource(R.string.colorfulx_old_android)
                            } else {
                                null
                            },
                    ) {
                        SettingSlider(
                            title = stringResource(R.string.colorfulx_render_scale),
                            subtitle = stringResource(R.string.colorfulx_render_scale_desc),
                            value = live.renderScale,
                            range = ColorfulXLimits.renderScale,
                            format = { "${(it * 100).toInt()}%" },
                            onChange = { live = live.copy(renderScale = it) },
                            onFinish = finish,
                        )
                        Text(
                            text = stringResource(R.string.colorfulx_frame_limit),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = Spacing.Large, vertical = Spacing.Small),
                        )
                        ChoiceChips(
                            labels =
                                listOf(
                                    stringResource(R.string.colorfulx_unlimited),
                                    stringResource(R.string.colorfulx_fps_30),
                                    stringResource(R.string.colorfulx_fps_60),
                                ),
                            selected = ColorfulXLimits.frameLimits.indexOf(live.frameLimit).coerceAtLeast(0),
                            onSelect = {
                                live = live.copy(frameLimit = ColorfulXLimits.frameLimits[it])
                                finish()
                            },
                        )
                        SwitchRow(
                            title = stringResource(R.string.colorfulx_battery),
                            subtitle = stringResource(R.string.colorfulx_battery_desc),
                            checked = live.batterySaver,
                            onChange = {
                                live = live.copy(batterySaver = it)
                                finish()
                            },
                        )
                    }
                }
                item(key = "apply") {
                    val otherPrefs = koinInject<PreferencesManager>()
                    val appContext = LocalContext.current.applicationContext
                    val otherFlow = remember(otherPrefs) { otherPrefs.getBoolean(ApplyOtherKey, false) }
                    val otherOn by otherFlow.collectAsStateWithLifecycle(initialValue = false)
                    AboutSectionCard(
                        title = stringResource(R.string.colorfulx_apply_title),
                        subtitle = stringResource(R.string.colorfulx_apply_desc),
                    ) {
                        listOf(
                            R.string.colorfulx_apply_album,
                            R.string.colorfulx_apply_artist,
                            R.string.colorfulx_apply_player,
                            R.string.colorfulx_apply_other,
                        ).forEach {
                            val artist = it == R.string.colorfulx_apply_artist
                            val album = it == R.string.colorfulx_apply_album
                            val other = it == R.string.colorfulx_apply_other
                            val player = it == R.string.colorfulx_apply_player
                            SwitchRow(
                                title = stringResource(it),
                                subtitle =
                                    stringResource(
                                        when {
                                            artist -> R.string.colorfulx_apply_artist_desc
                                            album -> R.string.colorfulx_apply_album_desc
                                            other -> R.string.homelook_other_desc
                                            else -> R.string.colorfulx_apply_player_desc
                                        },
                                    ),
                                checked = (artist && live.applyArtist) || (album && live.applyAlbum) || (player && live.applyPlayer) || (other && otherOn),
                                onChange = { on ->
                                    if (other) {
                                        scope.launch { otherPrefs.setBoolean(ApplyOtherKey, on) }
                                    } else {
                                        live =
                                            when {
                                                album -> live.copy(applyAlbum = on)
                                                player -> live.copy(applyPlayer = on)
                                                else -> live.copy(applyArtist = on)
                                            }
                                        finish()
                                        if (player && on) scope.launch { takePlayerFromArtworkFlow(appContext, otherPrefs) }
                                    }
                                },
                                enabled = artist || album || player || other,
                            )
                        }
                    }
                }
                item(key = "reset") {
                    AboutSectionCard(title = stringResource(R.string.colorfulx_reset)) {
                        TextButton(
                            modifier = Modifier.padding(horizontal = Spacing.Medium),
                            onClick = {
                                val before = saved
                                live = ColorfulXSettings()
                                scope.launch { store.reset(before) }
                            },
                        ) { Text(stringResource(R.string.colorfulx_reset)) }
                    }
                }
            }
        }
        Surface(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                peek = true
                                tryAwaitRelease()
                                peek = false
                            },
                        )
                    },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = stringResource(R.string.colorfulx_peek),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }

    pickerIndex?.let { index ->
        val initial = live.customColors.getOrNull(index)
        if (initial == null) {
            pickerIndex = null
        } else {
            ColorPickerDialog(
                initial = initial,
                onPick = { picked ->
                    live = live.copy(customColors = live.customColors.toMutableList().also { it[index] = picked })
                    pickerIndex = null
                    finish()
                },
                onDismiss = { pickerIndex = null },
            )
        }
    }
}

@Composable
private fun ChoiceChips(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        labels.forEachIndexed { i, label ->
            FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(label) })
        }
    }
}

@Composable
private fun SettingSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit,
    subtitle: String? = null,
    steps: Int = 0,
) {
    Column(Modifier.padding(horizontal = Spacing.Large, vertical = Spacing.Small)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(format(value), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            onValueChangeFinished = onFinish,
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = Spacing.Large, vertical = Spacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** A simple color picker: hue, saturation and brightness sliders with a swatch. */
@Composable
private fun ColorPickerDialog(
    initial: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val current = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.colorfulx_pick_color)) },
        text = {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(current)),
                )
                Text(stringResource(R.string.colorfulx_hue), modifier = Modifier.padding(top = 8.dp))
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text(stringResource(R.string.colorfulx_saturation))
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                Text(stringResource(R.string.colorfulx_brightness))
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(current) }) { Text(stringResource(R.string.colorfulx_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.colorfulx_cancel)) } },
    )
}

/** Loads a picture at about 128 px so it is cheap to read the colors from. */
private fun decodeSmall(
    context: Context,
    uri: Uri,
): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 128 && bounds.outHeight / (sample * 2) >= 128) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()
