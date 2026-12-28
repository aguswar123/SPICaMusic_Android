package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.core.collectWarm
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/*
 * Liquid glass settings (stored only for now, nothing reads them yet).
 * The values map to the Backdrop library in com.kyant.backdrop:
 * blur(), vibrancy(), colorControls(), lens(), Highlight, Shadow, InnerShadow.
 * Options whose max is 1 are switches. All values are stored as floats.
 */

/** One settings card each. Only [Glass] is the shared glass look; the rest are the components. */
internal enum class GlassCard(
    @StringRes val title: Int,
    val accentKey: Preferences.Key<String>? = null,
) {
    Glass(R.string.lg_glass_look),
    Button(R.string.lg_button_title),
    Toggle(R.string.lg_toggle_title, stringPreferencesKey("liquid_toggle_accent")),
    Slider(R.string.lg_slider_title, stringPreferencesKey("liquid_slider_accent")),
    Tabs(R.string.lg_tabs_title, stringPreferencesKey("liquid_tabs_accent")),
}

internal const val GlassAccentIos = "ios"
internal const val GlassAccentApp = "app"

internal enum class GlassGroup(
    val card: GlassCard,
    @StringRes val label: Int? = null,
) {
    General(GlassCard.Glass, R.string.lg_group_general),
    Blur(GlassCard.Glass, R.string.lg_group_blur),
    Colors(GlassCard.Glass, R.string.lg_group_colors),
    Lens(GlassCard.Glass, R.string.lg_group_lens),
    Highlight(GlassCard.Glass, R.string.lg_group_highlight),
    EdgeLight(GlassCard.Glass, R.string.lg_group_edge_light),
    GlasmioLight(GlassCard.Glass, R.string.lg_group_glasmio),
    Shadow(GlassCard.Glass, R.string.lg_group_shadow),
    InnerShadow(GlassCard.Glass, R.string.lg_group_inner_shadow),
    Surface(GlassCard.Glass, R.string.lg_group_surface),
    ButtonGroup(GlassCard.Button),
    ToggleGroup(GlassCard.Toggle),
    SliderGroup(GlassCard.Slider),
    TabsGroup(GlassCard.Tabs),
}

internal enum class GlassOpt(
    id: String,
    val group: GlassGroup,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String = "",
    // 1 = whole numbers, 2 = half steps.
    val step: Float = 1f,
) {
    // Not "enabled": the key "liquid_glass_enabled" already belongs to the original Boolean switch.
    Enabled("master_enabled", GlassGroup.General, R.string.lg_enabled, 0f, 1f, 0f),

    BlurRadius("blur_radius", GlassGroup.Blur, R.string.lg_blur_radius, 0f, 32f, 4f, "dp"),
    // Render resolution of the glass backdrop. 100 = full quality (same as before), lower = faster.
    RenderQuality("render_quality", GlassGroup.Blur, R.string.lg_render_quality, 40f, 100f, 100f, "%"),
    // Grain / dither noise on the glass. 0 = off (same as before).
    Grain("grain", GlassGroup.Blur, R.string.lg_grain, 0f, 100f, 0f, "%"),
    // Two-step shrink below 50% render quality. Stops color jumping while scrolling.
    SmoothDownscale("smooth_downscale", GlassGroup.Blur, R.string.lg_smooth_downscale, 0f, 1f, 1f),

    Vibrancy("vibrancy", GlassGroup.Colors, R.string.lg_vibrancy, 0f, 1f, 1f),
    Brightness("brightness", GlassGroup.Colors, R.string.lg_brightness, -50f, 50f, 0f, "%"),
    Contrast("contrast", GlassGroup.Colors, R.string.lg_contrast, 50f, 150f, 100f, "%"),
    Saturation("saturation", GlassGroup.Colors, R.string.lg_saturation, 0f, 200f, 100f, "%"),
    BackdropOpacity("backdrop_opacity", GlassGroup.Colors, R.string.lg_backdrop_opacity, 0f, 100f, 100f, "%"),

    DepthEffect("depth_effect", GlassGroup.Lens, R.string.lg_depth_effect, 0f, 1f, 0f),
    Chromatic("chromatic", GlassGroup.Lens, R.string.lg_chromatic, 0f, 1f, 0f),
    RefractionHeight("refraction_height", GlassGroup.Lens, R.string.lg_refraction_height, 0f, 48f, 16f, "dp"),
    RefractionAmount("refraction_amount", GlassGroup.Lens, R.string.lg_refraction_amount, 0f, 96f, 32f, "dp"),

    HighlightOn("highlight_on", GlassGroup.Highlight, R.string.lg_highlight_on, 0f, 1f, 1f),
    HighlightWidth("highlight_width", GlassGroup.Highlight, R.string.lg_highlight_width, 0f, 4f, 0.5f, "dp", step = 2f),
    // Quarter steps. 0.25 dp is the library default (half of the default width).
    HighlightBlur("highlight_blur", GlassGroup.Highlight, R.string.lg_highlight_blur, 0f, 4f, 0.25f, "dp", step = 4f),
    HighlightAlpha("highlight_alpha", GlassGroup.Highlight, R.string.lg_highlight_alpha, 0f, 100f, 100f, "%"),
    HighlightAngle("highlight_angle", GlassGroup.Highlight, R.string.lg_highlight_angle, 0f, 360f, 45f, "°"),
    HighlightFalloff("highlight_falloff", GlassGroup.Highlight, R.string.lg_highlight_falloff, 0f, 300f, 100f, "%"),
    HighlightIntensity("highlight_intensity", GlassGroup.Highlight, R.string.lg_highlight_intensity, 0f, 100f, 38f, "%"),

    // Own settings of the Edge light style (same ranges and defaults as the approved demo).
    EdgeHighlightOn("edge_highlight_on", GlassGroup.EdgeLight, R.string.lg_edge_highlight_on, 0f, 1f, 1f),
    EdgeWidth("edge_width", GlassGroup.EdgeLight, R.string.lg_edge_width, 0.5f, 4f, 1f, "dp", 10f),
    EdgeStrength("edge_strength", GlassGroup.EdgeLight, R.string.lg_edge_strength, 0f, 100f, 100f, "%"),
    EdgeAngle("edge_angle", GlassGroup.EdgeLight, R.string.lg_edge_angle, 0f, 360f, 45f, "°"),
    EdgeFalloff("edge_falloff", GlassGroup.EdgeLight, R.string.lg_edge_falloff, 0f, 300f, 100f, "%", 0.2f),
    EdgeOutlineOn("edge_outline_on", GlassGroup.EdgeLight, R.string.lg_edge_outline_on, 0f, 1f, 1f),
    EdgeOutlineWidth("edge_outline_width", GlassGroup.EdgeLight, R.string.lg_edge_outline_width, 0.25f, 2f, 0.5f, "dp", 20f),
    EdgeOutlineStrength("edge_outline_strength", GlassGroup.EdgeLight, R.string.lg_edge_outline_strength, 0f, 100f, 35f, "%"),
    EdgeShade("edge_shade", GlassGroup.EdgeLight, R.string.lg_edge_shade, 0f, 100f, 40f, "%"),

    // Glasmio's own highlight settings, at Glasmio's default values.
    GlasmioType("glasmio_type", GlassGroup.GlasmioLight, R.string.lg_glasmio_type, 0f, 4f, 0f),
    GlasmioWidth("glasmio_width", GlassGroup.GlasmioLight, R.string.lg_glasmio_width, 0f, 4f, 1f, "dp", 4f),
    GlasmioOpacity("glasmio_opacity", GlassGroup.GlasmioLight, R.string.lg_glasmio_opacity, 0f, 100f, 100f, "%"),
    GlasmioAngle("glasmio_angle", GlassGroup.GlasmioLight, R.string.lg_glasmio_angle, 0f, 360f, 0f, "°"),
    GlasmioFalloff("glasmio_falloff", GlassGroup.GlasmioLight, R.string.lg_glasmio_falloff, 0f, 300f, 100f, "%"),
    GlasmioEdges("glasmio_edges", GlassGroup.GlasmioLight, R.string.lg_glasmio_edges, 0f, 1f, 1f),
    GlasmioOutline("glasmio_outline", GlassGroup.GlasmioLight, R.string.lg_glasmio_outline, 0f, 100f, 100f, "%"),

    ShadowOn("shadow_on", GlassGroup.Shadow, R.string.lg_shadow_on, 0f, 1f, 1f),
    ShadowRadius("shadow_radius", GlassGroup.Shadow, R.string.lg_shadow_radius, 0f, 48f, 24f, "dp"),
    ShadowOffsetX("shadow_offset_x", GlassGroup.Shadow, R.string.lg_shadow_offset_x, -24f, 24f, 0f, "dp"),
    ShadowOffsetY("shadow_offset_y", GlassGroup.Shadow, R.string.lg_shadow_offset_y, 0f, 24f, 4f, "dp"),
    ShadowAlpha("shadow_alpha", GlassGroup.Shadow, R.string.lg_shadow_alpha, 0f, 100f, 10f, "%"),
    ShadowWhite("shadow_white", GlassGroup.Shadow, R.string.lg_shadow_white, 0f, 1f, 0f),

    InnerShadowOn("inner_shadow_on", GlassGroup.InnerShadow, R.string.lg_inner_shadow_on, 0f, 1f, 0f),
    InnerShadowRadius("inner_shadow_radius", GlassGroup.InnerShadow, R.string.lg_inner_shadow_radius, 0f, 48f, 24f, "dp"),
    InnerShadowOffsetX("inner_shadow_offset_x", GlassGroup.InnerShadow, R.string.lg_inner_shadow_offset_x, -48f, 48f, 0f, "dp"),
    InnerShadowOffsetY("inner_shadow_offset_y", GlassGroup.InnerShadow, R.string.lg_inner_shadow_offset_y, 0f, 48f, 24f, "dp"),
    InnerShadowAlpha("inner_shadow_alpha", GlassGroup.InnerShadow, R.string.lg_inner_shadow_alpha, 0f, 100f, 15f, "%"),
    InnerShadowWhite("inner_shadow_white", GlassGroup.InnerShadow, R.string.lg_inner_shadow_white, 0f, 1f, 0f),

    SurfaceAlpha("surface_alpha", GlassGroup.Surface, R.string.lg_surface_alpha, 0f, 100f, 30f, "%"),

    ButtonInteractive("button_interactive", GlassGroup.ButtonGroup, R.string.lg_button_interactive, 0f, 1f, 1f),
    ButtonPressGrow("button_press_grow", GlassGroup.ButtonGroup, R.string.lg_press_grow, 0f, 12f, 4f, "dp"),
    ButtonTint("button_tint", GlassGroup.ButtonGroup, R.string.lg_tint_strength, 0f, 100f, 75f, "%"),

    ToggleTrackWidth("toggle_track_width", GlassGroup.ToggleGroup, R.string.lg_track_width, 40f, 96f, 64f, "dp"),
    ToggleTrackHeight("toggle_track_height", GlassGroup.ToggleGroup, R.string.lg_track_height, 20f, 40f, 28f, "dp"),
    ToggleThumbWidth("toggle_thumb_width", GlassGroup.ToggleGroup, R.string.lg_thumb_width, 24f, 56f, 40f, "dp"),
    ToggleThumbHeight("toggle_thumb_height", GlassGroup.ToggleGroup, R.string.lg_thumb_height, 16f, 40f, 24f, "dp"),
    ToggleThumbInset("toggle_thumb_inset", GlassGroup.ToggleGroup, R.string.lg_thumb_inset, 0f, 6f, 2f, "dp"),
    TogglePressScale("toggle_press_scale", GlassGroup.ToggleGroup, R.string.lg_press_scale, 100f, 200f, 150f, "%"),
    ToggleBlur("toggle_blur", GlassGroup.ToggleGroup, R.string.lg_blur_radius, 0f, 16f, 8f, "dp"),
    ToggleRefractionHeight("toggle_refraction_height", GlassGroup.ToggleGroup, R.string.lg_refraction_height, 0f, 16f, 5f, "dp"),
    ToggleRefractionAmount("toggle_refraction_amount", GlassGroup.ToggleGroup, R.string.lg_refraction_amount, 0f, 32f, 10f, "dp"),

    SliderTrackHeight("slider_track_height", GlassGroup.SliderGroup, R.string.lg_track_height, 2f, 16f, 6f, "dp"),
    SliderThumbWidth("slider_thumb_width", GlassGroup.SliderGroup, R.string.lg_thumb_width, 24f, 56f, 40f, "dp"),
    SliderThumbHeight("slider_thumb_height", GlassGroup.SliderGroup, R.string.lg_thumb_height, 16f, 40f, 24f, "dp"),
    SliderPressScale("slider_press_scale", GlassGroup.SliderGroup, R.string.lg_press_scale, 100f, 200f, 150f, "%"),
    SliderBlur("slider_blur", GlassGroup.SliderGroup, R.string.lg_blur_radius, 0f, 16f, 8f, "dp"),
    SliderRefractionHeight("slider_refraction_height", GlassGroup.SliderGroup, R.string.lg_refraction_height, 0f, 32f, 10f, "dp"),
    SliderRefractionAmount("slider_refraction_amount", GlassGroup.SliderGroup, R.string.lg_refraction_amount, 0f, 48f, 14f, "dp"),

    TabsPressScale("tabs_press_scale", GlassGroup.TabsGroup, R.string.lg_press_scale, 100f, 200f, 139f, "%"),
    TabsBubbleLensHeight("tabs_bubble_lens_height", GlassGroup.TabsGroup, R.string.lg_tabs_bubble_lens_height, 0f, 48f, 10f, "dp"),
    TabsBubbleLensAmount("tabs_bubble_lens_amount", GlassGroup.TabsGroup, R.string.lg_tabs_bubble_lens_amount, 0f, 48f, 14f, "dp"),
    TabsBubbleTint("tabs_bubble_tint", GlassGroup.TabsGroup, R.string.lg_tabs_bubble_tint, 0f, 40f, 10f, "%"),
    TabsShine("tabs_shine", GlassGroup.TabsGroup, R.string.lg_tabs_shine, 0f, 100f, 100f, "%"),
    TabsGlowOn("tabs_glow_on", GlassGroup.TabsGroup, R.string.lg_tabs_glow_on, 0f, 1f, 1f),
    TabsGlowStrength("tabs_glow_strength", GlassGroup.TabsGroup, R.string.lg_tabs_glow_strength, 0f, 300f, 100f, "%"),
    TabsGlowSize("tabs_glow_size", GlassGroup.TabsGroup, R.string.lg_tabs_glow_size, 50f, 300f, 150f, "%"),
    ;

    val key = stringPreferencesKey("liquid_glass_$id")
    val isSwitch: Boolean get() = max == 1f && min == 0f && step == 1f
}

internal const val GlassHighlightDefault = "default"
internal const val GlassHighlightPlain = "plain"
internal const val GlassHighlightAmbient = "ambient"
internal const val GlassHighlightEdge = "edge"
internal const val GlassHighlightGlasmio = "glasmio"

internal val GlassHighlightStyleKey = stringPreferencesKey("liquid_glass_highlight_style")

/** Current value of every liquid glass option. Also used later by the bar and mini player. */
@Composable
internal fun rememberGlassValues(opts: List<GlassOpt> = GlassOpt.entries): Map<GlassOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return opts.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm(opt.key.name, opt.default).value
    }
}

@Composable
internal fun rememberGlassHighlightStyle(): String {
    val prefs = koinInject<PreferencesManager>()
    val style by prefs.getString(GlassHighlightStyleKey, GlassHighlightDefault)
        .collectWarm(GlassHighlightStyleKey.name, GlassHighlightDefault)
    return style
}

/** The settings of one page (glass look, button, toggle, slider or bottom tabs). */
@Composable
internal fun GlassCardSection(
    card: GlassCard,
    v: Map<GlassOpt, Float>,
    style: String,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val accentKey = card.accentKey
    val accent =
        if (accentKey == null) {
            GlassAccentIos
        } else {
            val flow = remember(accentKey) { prefs.getString(accentKey, GlassAccentIos) }
            flow.collectAsStateWithLifecycle(initialValue = GlassAccentIos).value
        }

    AboutSectionCard(title = stringResource(card.title)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (card == GlassCard.Glass) {
                Text(
                    text = stringResource(R.string.lg_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (accentKey != null) {
                Text(stringResource(R.string.lg_accent), Modifier.padding(top = 8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        GlassAccentIos to R.string.lg_accent_ios,
                        GlassAccentApp to R.string.lg_accent_app,
                    ).forEach { (id, res) ->
                        FilterChip(
                            selected = accent == id,
                            onClick = { scope.launch { prefs.setString(accentKey, id) } },
                            label = { Text(stringResource(res)) },
                        )
                    }
                }
            }
            GlassGroup.entries.filter { it.card == card }.forEach { group ->
                // Edge light has its own settings. The Default style sliders are hidden while it is on.
                if (group == GlassGroup.EdgeLight && style != GlassHighlightEdge) return@forEach
                if (group == GlassGroup.GlasmioLight && style != GlassHighlightGlasmio) return@forEach
                key(group) {
                    group.label?.let {
                        Text(
                            text = stringResource(it),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                    GlassOpt.entries.filter {
                        it.group == group &&
                            !(
                                group == GlassGroup.Highlight &&
                                    (style == GlassHighlightEdge || style == GlassHighlightGlasmio) &&
                                    it != GlassOpt.HighlightOn
                            )
                    }.forEach { opt ->
                        key(opt) { GlassOptRow(opt, v.getValue(opt), style) }
                    }
                    if (group == GlassGroup.GlasmioLight) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    GlassOpt.entries.filter { it.group == group }.forEach { prefs.setFloat(it.key, it.default) }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.lg_glasmio_reset))
                        }
                    }
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        GlassOpt.entries.filter { it.group.card == card }.forEach { prefs.setFloat(it.key, it.default) }
                        if (card == GlassCard.Glass) prefs.setString(GlassHighlightStyleKey, GlassHighlightDefault)
                        if (accentKey != null) prefs.setString(accentKey, GlassAccentIos)
                    }
                },
            ) {
                Text(stringResource(if (card == GlassCard.Glass) R.string.lg_reset else R.string.lg_reset_card))
            }
        }
    }
}

@Composable
private fun GlassOptRow(
    opt: GlassOpt,
    saved: Float,
    style: String,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    if (opt == GlassOpt.GlasmioType) {
        Text(stringResource(opt.label))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                R.string.lg_style_default,
                R.string.lg_glasmio_clear,
                R.string.lg_style_ambient,
                R.string.lg_style_plain,
                R.string.lg_glasmio_clear_outline,
            ).forEachIndexed { index, res ->
                FilterChip(
                    selected = saved.toInt() == index,
                    onClick = { scope.launch { prefs.setFloat(opt.key, index.toFloat()) } },
                    label = { Text(stringResource(res)) },
                )
            }
        }
    } else if (opt.isSwitch) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(opt.label), Modifier.weight(1f))
            Switch(
                checked = saved > 0.5f,
                onCheckedChange = { scope.launch { prefs.setFloat(opt.key, if (it) 1f else 0f) } },
            )
        }
        if (opt == GlassOpt.HighlightOn) {
            Text(stringResource(R.string.lg_highlight_style))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    GlassHighlightDefault to R.string.lg_style_default,
                    GlassHighlightPlain to R.string.lg_style_plain,
                    GlassHighlightAmbient to R.string.lg_style_ambient,
                    GlassHighlightEdge to R.string.lg_style_edge,
                    GlassHighlightGlasmio to R.string.lg_style_glasmio,
                ).forEach { (id, res) ->
                    FilterChip(
                        selected = style == id,
                        onClick = { scope.launch { prefs.setString(GlassHighlightStyleKey, id) } },
                        label = { Text(stringResource(res)) },
                    )
                }
            }
        }
    } else {
        var drag by remember { mutableStateOf<Float?>(null) }
        val value = drag ?: saved
        val shown = if (opt.step == 1f) value.roundToInt().toString() else value.toString()
        Text("${stringResource(opt.label)}: $shown ${opt.unit}")
        Slider(
            value = value,
            onValueChange = { drag = (it * opt.step).roundToInt() / opt.step },
            valueRange = opt.min..opt.max,
            onValueChangeFinished = {
                val end = drag
                if (end != null) {
                    scope.launch {
                        prefs.setFloat(opt.key, end)
                        drag = null
                    }
                }
            },
        )
    }
}
