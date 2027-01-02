// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.mainscreen.addonBarBottom
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.ArtworkFlowRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.Spacing
import org.koin.compose.koinInject

/** Row in the Add-ons list. Opens the Artwork flow settings. */
@Composable
fun ArtworkFlowEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(ArtworkFlowAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.artworkflow_title),
        subtitle = stringResource(if (on) R.string.artworkflow_entry_on else R.string.artworkflow_entry_off),
        icon = Icons.Default.Palette,
        onClick = { backStack.add(ArtworkFlowRoute) },
    )
}

/** Artwork flow settings, with the preview drawn behind the list. */
@Composable
fun ArtworkFlowSettingsScreen() {
    val context = LocalContext.current
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val own by manager.addonSwitch(ArtworkFlowAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)

    // The preview picture is only for this screen and is not saved.
    var imageUri by rememberSaveable { mutableStateOf<String?>(null) }
    var colors by remember { mutableStateOf(ArtworkFlowColors.Fallback) }
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf<ArtworkFlowStatus>(ArtworkFlowStatus.NoImage) }
    LaunchedEffect(imageUri) {
        val uri = imageUri ?: return@LaunchedEffect
        val found =
            withContext(Dispatchers.IO) {
                decodePreview(context, Uri.parse(uri))?.let { it to ArtworkFlowColors.from(it) }
            }
        if (found != null) {
            cover = found.first
            colors = found.second
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) imageUri = uri.toString()
        }
    val preferences = koinInject<PreferencesManager>()
    val store = remember(preferences) { ArtworkFlowStore(preferences) }
    // What is shown now. Sliders change it while dragging and save when released.
    var settings by remember { mutableStateOf(ArtworkFlowSettings()) }
    LaunchedEffect(store) { store.flow.collect { settings = it } }

    fun apply(new: ArtworkFlowSettings) {
        settings = new
        scope.launch { store.save(new) }
    }

    var peeking by remember { mutableStateOf(false) }
    val appDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val dark =
        when (settings.theme) {
            ArtworkFlowSettings.ON -> true
            ArtworkFlowSettings.OFF -> false
            else -> appDark
        }

    Box(Modifier.fillMaxSize()) {
        ArtworkFlowBackground(
            cover = cover,
            colors = colors,
            dark = dark,
            modifier = Modifier.fillMaxSize(),
            settings = settings,
            lyrics = rememberArtworkFlowLyrics(settings),
            onStatus = { status = it },
        )
        ClearScaffold(
            title = stringResource(R.string.artworkflow_title),
            modifier = Modifier.graphicsLayer { alpha = if (peeking) 0f else 1f },
        ) {
            item(key = "switch") {
                AboutSectionCard(
                    title = stringResource(R.string.artworkflow_title),
                    subtitle = stringResource(R.string.artworkflow_desc),
                ) {
                    AboutRow(
                        title = stringResource(R.string.artworkflow_enable),
                        subtitle = if (master) null else stringResource(R.string.artworkflow_master_off),
                        icon = Icons.Default.Palette,
                        onClick = { scope.launch { manager.setEnabled(ArtworkFlowAddon, !own) } },
                        trailingContent = {
                            Switch(
                                checked = own,
                                onCheckedChange = { scope.launch { manager.setEnabled(ArtworkFlowAddon, it) } },
                            )
                        },
                    )
                }
            }
            item(key = "preview") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_section_preview)) {
                    AboutRow(
                        title = stringResource(R.string.artworkflow_preview_image),
                        subtitle =
                            stringResource(
                                if (imageUri == null) {
                                    R.string.artworkflow_preview_image_none
                                } else {
                                    R.string.artworkflow_preview_image_set
                                },
                            ),
                        icon = Icons.Default.Palette,
                        onClick = { picker.launch("image/*") },
                    )
                    AboutRow(
                        title = stringResource(R.string.artworkflow_status),
                        subtitle = statusText(status),
                        icon = Icons.Default.Palette,
                    )
                    AboutRow(
                        title = stringResource(R.string.artworkflow_peek),
                        subtitle = stringResource(R.string.artworkflow_peek_desc),
                        icon = Icons.Default.Palette,
                        modifier =
                            Modifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        peeking = true
                                        tryAwaitRelease()
                                        peeking = false
                                    },
                                )
                            },
                    )
                }
            }
            item(key = "motion") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_section_motion)) {
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_speed),
                        valueText = stringResource(R.string.artworkflow_percent, (settings.speed * 100).roundToInt()),
                        value = settings.speed,
                        range = ArtworkFlowSettings.SpeedRange,
                        onChange = { settings = settings.copy(speed = (it * 20).roundToInt() / 20f) },
                        onDone = { apply(settings) },
                    )
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_fade),
                        valueText = stringResource(R.string.artworkflow_seconds, settings.fadeSeconds),
                        value = settings.fadeSeconds,
                        range = ArtworkFlowSettings.FadeRange,
                        onChange = { settings = settings.copy(fadeSeconds = (it * 10).roundToInt() / 10f) },
                        onDone = { apply(settings) },
                    )
                    FlowSwitchRow(
                        title = stringResource(R.string.artworkflow_reduced),
                        subtitle = stringResource(R.string.artworkflow_reduced_desc),
                        checked = settings.followReducedMotion,
                        onChange = { apply(settings.copy(followReducedMotion = it)) },
                    )
                }
            }
            item(key = "look") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_section_look)) {
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_warp),
                        valueText = stringResource(R.string.artworkflow_percent, (settings.warp * 100).roundToInt()),
                        value = settings.warp,
                        range = ArtworkFlowSettings.WarpRange,
                        onChange = { settings = settings.copy(warp = (it * 20).roundToInt() / 20f) },
                        onDone = { apply(settings) },
                    )
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_saturation),
                        valueText = stringResource(R.string.artworkflow_percent, (settings.saturation * 100).roundToInt()),
                        value = settings.saturation,
                        range = ArtworkFlowSettings.SaturationRange,
                        onChange = { settings = settings.copy(saturation = (it * 20).roundToInt() / 20f) },
                        onDone = { apply(settings) },
                    )
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_brightness),
                        valueText = stringResource(R.string.artworkflow_percent, (settings.brightness * 100).roundToInt()),
                        value = settings.brightness,
                        range = ArtworkFlowSettings.BrightnessRange,
                        onChange = { settings = settings.copy(brightness = (it * 20).roundToInt() / 20f) },
                        onDone = { apply(settings) },
                    )
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_floating),
                        valueText = stringResource(R.string.artworkflow_percent, (settings.floatingCover * 100).roundToInt()),
                        value = settings.floatingCover,
                        range = ArtworkFlowSettings.FloatingCoverRange,
                        onChange = { settings = settings.copy(floatingCover = (it * 20).roundToInt() / 20f) },
                        onDone = { apply(settings) },
                    )
                    FlowChoiceRow(
                        title = stringResource(R.string.artworkflow_theme),
                        choices =
                            listOf(
                                ArtworkFlowSettings.FOLLOW to stringResource(R.string.artworkflow_follow_app),
                                ArtworkFlowSettings.ON to stringResource(R.string.artworkflow_dark),
                                ArtworkFlowSettings.OFF to stringResource(R.string.artworkflow_light),
                            ),
                        selected = settings.theme,
                        onSelect = { apply(settings.copy(theme = it)) },
                    )
                    FlowChoiceRow(
                        title = stringResource(R.string.artworkflow_contrast),
                        choices =
                            listOf(
                                ArtworkFlowSettings.FOLLOW to stringResource(R.string.artworkflow_auto),
                                ArtworkFlowSettings.ON to stringResource(R.string.artworkflow_on),
                                ArtworkFlowSettings.OFF to stringResource(R.string.artworkflow_off),
                            ),
                        selected = settings.contrast,
                        onSelect = { apply(settings.copy(contrast = it)) },
                    )
                }
            }
            item(key = "frost") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_frost_title)) {
                    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    FlowSwitchRow(
                        title = stringResource(R.string.artworkflow_frost),
                        subtitle =
                            stringResource(
                                if (supported) R.string.artworkflow_frost_desc else R.string.artworkflow_status_old_android,
                            ),
                        checked = supported && settings.frost,
                        enabled = supported,
                        onChange = { apply(settings.copy(frost = it)) },
                    )
                    if (supported && settings.frost) {
                        FlowChoiceRow(
                            title = stringResource(R.string.artworkflow_frost_style),
                            choices =
                                listOf(
                                    ArtworkFlowSettings.GLASS_FROSTED to stringResource(R.string.artworkflow_frost_style_frosted),
                                    ArtworkFlowSettings.GLASS_MISTED to stringResource(R.string.artworkflow_frost_style_misted),
                                ),
                            selected = settings.frostStyle,
                            onSelect = { apply(settings.copy(frostStyle = it)) },
                        )
                        if (settings.frostStyle == ArtworkFlowSettings.GLASS_MISTED) {
                            FlowSliderRow(
                                title = stringResource(R.string.artworkflow_frost_haze),
                                valueText = stringResource(R.string.artworkflow_percent, (settings.frostHaze * 100).roundToInt()),
                                value = settings.frostHaze,
                                range = ArtworkFlowSettings.FrostHazeRange,
                                onChange = { settings = settings.copy(frostHaze = (it * 20).roundToInt() / 20f) },
                                onDone = { apply(settings) },
                            )
                        }
                        FlowSliderRow(
                            title = stringResource(R.string.artworkflow_frost_texture),
                            valueText = stringResource(R.string.artworkflow_percent, (settings.frostTexture * 100).roundToInt()),
                            value = settings.frostTexture,
                            range = ArtworkFlowSettings.FrostTextureRange,
                            onChange = { settings = settings.copy(frostTexture = (it * 20).roundToInt() / 20f) },
                            onDone = { apply(settings) },
                        )
                        FlowSliderRow(
                            title = stringResource(R.string.artworkflow_frost_size),
                            valueText = stringResource(R.string.artworkflow_percent, (settings.frostSize * 100).roundToInt()),
                            value = settings.frostSize,
                            range = ArtworkFlowSettings.FrostSizeRange,
                            onChange = { settings = settings.copy(frostSize = (it * 20).roundToInt() / 20f) },
                            onDone = { apply(settings) },
                        )
                    }
                }
            }
            item(key = "music") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_section_music)) {
                    FlowSwitchRow(
                        title = stringResource(R.string.artworkflow_music),
                        subtitle = stringResource(R.string.artworkflow_music_desc),
                        checked = settings.music,
                        onChange = { apply(settings.copy(music = it)) },
                    )
                    if (settings.music) {
                        FlowChoiceRow(
                            title = stringResource(R.string.artworkflow_react_to),
                            choices =
                                listOf(
                                    ArtworkFlowSettings.REACT_AUDIO to stringResource(R.string.artworkflow_react_audio),
                                    ArtworkFlowSettings.REACT_LYRICS to stringResource(R.string.artworkflow_react_lyrics),
                                    ArtworkFlowSettings.REACT_BOTH to stringResource(R.string.artworkflow_react_both),
                                ),
                            selected = settings.reactTo,
                            onSelect = { apply(settings.copy(reactTo = it)) },
                        )
                        FlowSliderRow(
                            title = stringResource(R.string.artworkflow_music_strength),
                            valueText = stringResource(R.string.artworkflow_percent, (settings.musicStrength * 100).roundToInt()),
                            value = settings.musicStrength,
                            range = ArtworkFlowSettings.MusicRange,
                            onChange = { settings = settings.copy(musicStrength = (it * 20).roundToInt() / 20f) },
                            onDone = { apply(settings) },
                        )
                        FlowSliderRow(
                            title = stringResource(R.string.artworkflow_kick),
                            valueText = stringResource(R.string.artworkflow_percent, (settings.kickStrength * 100).roundToInt()),
                            value = settings.kickStrength,
                            range = ArtworkFlowSettings.MusicRange,
                            onChange = { settings = settings.copy(kickStrength = (it * 20).roundToInt() / 20f) },
                            onDone = { apply(settings) },
                        )
                        FlowSliderRow(
                            title = stringResource(R.string.artworkflow_melody),
                            valueText = stringResource(R.string.artworkflow_percent, (settings.melodyStrength * 100).roundToInt()),
                            value = settings.melodyStrength,
                            range = ArtworkFlowSettings.MusicRange,
                            onChange = { settings = settings.copy(melodyStrength = (it * 20).roundToInt() / 20f) },
                            onDone = { apply(settings) },
                        )
                    }
                }
            }
            item(key = "performance") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_section_performance)) {
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_resolution),
                        valueText = stringResource(R.string.artworkflow_pixels, settings.maxSide),
                        value = settings.maxSide.toFloat(),
                        range = ArtworkFlowSettings.MaxSideRange.first.toFloat()..ArtworkFlowSettings.MaxSideRange.last.toFloat(),
                        onChange = { settings = settings.copy(maxSide = (it / 5).roundToInt() * 5) },
                        onDone = { apply(settings) },
                    )
                    FlowSliderRow(
                        title = stringResource(R.string.artworkflow_frame_rate),
                        valueText = stringResource(R.string.artworkflow_fps, settings.frameRate),
                        value = settings.frameRate.toFloat(),
                        range = ArtworkFlowSettings.FrameRateRange.first.toFloat()..ArtworkFlowSettings.FrameRateRange.last.toFloat(),
                        onChange = { settings = settings.copy(frameRate = (it / 5).roundToInt() * 5) },
                        onDone = { apply(settings) },
                    )
                    FlowSwitchRow(
                        title = stringResource(R.string.artworkflow_battery),
                        subtitle = stringResource(R.string.artworkflow_battery_desc),
                        checked = settings.batterySaver,
                        onChange = { apply(settings.copy(batterySaver = it)) },
                    )
                }
            }
            item(key = "apply") {
                AboutSectionCard(
                    title = stringResource(R.string.artworkflow_apply_title),
                    subtitle = stringResource(R.string.artworkflow_apply_desc),
                ) {
                    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    FlowSwitchRow(
                        title = stringResource(R.string.artworkflow_apply_player),
                        subtitle =
                            stringResource(
                                if (supported) R.string.artworkflow_apply_player_desc else R.string.artworkflow_status_old_android,
                            ),
                        checked = supported && settings.applyPlayer,
                        enabled = supported,
                        onChange = { on ->
                            apply(settings.copy(applyPlayer = on))
                            if (on) scope.launch { takePlayerFromColorfulX(context, preferences) }
                        },
                    )
                    listOf(
                        R.string.artworkflow_apply_album,
                        R.string.artworkflow_apply_artist,
                        R.string.artworkflow_apply_other,
                    ).forEach {
                        FlowSwitchRow(
                            title = stringResource(it),
                            subtitle = stringResource(R.string.artworkflow_apply_later),
                            checked = false,
                            enabled = false,
                            onChange = {},
                        )
                    }
                }
            }
            item(key = "reset") {
                AboutSectionCard(title = stringResource(R.string.artworkflow_section_reset)) {
                    AboutRow(
                        title = stringResource(R.string.artworkflow_reset),
                        subtitle = stringResource(R.string.artworkflow_reset_desc),
                        icon = Icons.Default.Palette,
                        onClick = { apply(ArtworkFlowSettings(applyPlayer = settings.applyPlayer)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FlowSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    AboutRow(
        title = title,
        subtitle = subtitle,
        icon = Icons.Default.Palette,
        onClick = if (enabled) ({ onChange(!checked) }) else null,
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange, enabled = enabled) },
    )
}

/** Like AboutScaffold, but see-through so the effect behind it stays visible. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClearScaffold(
    title: String,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val backStack = LocalBackStack.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = { backStack.removeLastOrNull() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBackIos,
                            contentDescription = stringResource(R.string.back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
            )
        },
    ) { paddingValues ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding =
                    PaddingValues(
                        start = LayoutTokens.MusicHeaderHorizontalPadding,
                        end = LayoutTokens.MusicHeaderHorizontalPadding,
                        top = Spacing.Small + paddingValues.calculateTopPadding(),
                        bottom = addonBarBottom(Spacing.Huge) + paddingValues.calculateBottomPadding(),
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.Large),
                overscrollEffect =
                    me.spica27.spicamusic.ui.widget.rememberIOSOverScrollEffect(
                        orientation = Orientation.Vertical,
                    ),
                content = content,
            )
        }
    }
}

@Composable
private fun statusText(status: ArtworkFlowStatus): String =
    when (status) {
        ArtworkFlowStatus.NoImage -> stringResource(R.string.artworkflow_status_no_image)
        ArtworkFlowStatus.OldAndroid -> stringResource(R.string.artworkflow_status_old_android)
        ArtworkFlowStatus.Preparing -> stringResource(R.string.artworkflow_status_preparing)
        ArtworkFlowStatus.Moving -> stringResource(R.string.artworkflow_status_moving)
        ArtworkFlowStatus.Still -> stringResource(R.string.artworkflow_status_still)
        is ArtworkFlowStatus.Failed -> stringResource(R.string.artworkflow_status_failed, status.message.take(300))
    }

/** Loads a picture at a small size. */
private fun decodePreview(
    context: Context,
    uri: Uri,
): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 320 && bounds.outHeight / (sample * 2) >= 320) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()
