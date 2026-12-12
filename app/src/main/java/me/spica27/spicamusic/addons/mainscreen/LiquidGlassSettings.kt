package me.spica27.spicamusic.addons.mainscreen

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

internal enum class GlassGroup(
    @StringRes val label: Int,
) {
    General(R.string.lg_group_general),
    Blur(R.string.lg_group_blur),
    Colors(R.string.lg_group_colors),
    Lens(R.string.lg_group_lens),
    Highlight(R.string.lg_group_highlight),
    Shadow(R.string.lg_group_shadow),
    InnerShadow(R.string.lg_group_inner_shadow),
    Surface(R.string.lg_group_surface),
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
    Enabled("enabled", GlassGroup.General, R.string.lg_enabled, 0f, 1f, 0f),
    OnBottomBar("on_bottom_bar", GlassGroup.General, R.string.lg_on_bottom_bar, 0f, 1f, 1f),
    OnMiniPlayer("on_mini_player", GlassGroup.General, R.string.lg_on_mini_player, 0f, 1f, 1f),

    BlurRadius("blur_radius", GlassGroup.Blur, R.string.lg_blur_radius, 0f, 32f, 4f, "dp"),

    Vibrancy("vibrancy", GlassGroup.Colors, R.string.lg_vibrancy, 0f, 1f, 1f),
    Brightness("brightness", GlassGroup.Colors, R.string.lg_brightness, -50f, 50f, 0f, "%"),
    Contrast("contrast", GlassGroup.Colors, R.string.lg_contrast, 50f, 150f, 100f, "%"),
    Saturation("saturation", GlassGroup.Colors, R.string.lg_saturation, 0f, 200f, 100f, "%"),

    DepthEffect("depth_effect", GlassGroup.Lens, R.string.lg_depth_effect, 0f, 1f, 0f),
    Chromatic("chromatic", GlassGroup.Lens, R.string.lg_chromatic, 0f, 1f, 0f),
    RefractionHeight("refraction_height", GlassGroup.Lens, R.string.lg_refraction_height, 0f, 48f, 16f, "dp"),
    RefractionAmount("refraction_amount", GlassGroup.Lens, R.string.lg_refraction_amount, 0f, 96f, 32f, "dp"),

    HighlightOn("highlight_on", GlassGroup.Highlight, R.string.lg_highlight_on, 0f, 1f, 1f),
    HighlightWidth("highlight_width", GlassGroup.Highlight, R.string.lg_highlight_width, 0f, 4f, 0.5f, "dp", step = 2f),
    HighlightAlpha("highlight_alpha", GlassGroup.Highlight, R.string.lg_highlight_alpha, 0f, 100f, 100f, "%"),
    HighlightAngle("highlight_angle", GlassGroup.Highlight, R.string.lg_highlight_angle, 0f, 360f, 45f, "°"),
    HighlightFalloff("highlight_falloff", GlassGroup.Highlight, R.string.lg_highlight_falloff, 0f, 300f, 100f, "%"),
    HighlightIntensity("highlight_intensity", GlassGroup.Highlight, R.string.lg_highlight_intensity, 0f, 100f, 38f, "%"),

    ShadowOn("shadow_on", GlassGroup.Shadow, R.string.lg_shadow_on, 0f, 1f, 1f),
    ShadowRadius("shadow_radius", GlassGroup.Shadow, R.string.lg_shadow_radius, 0f, 48f, 24f, "dp"),
    ShadowOffsetY("shadow_offset_y", GlassGroup.Shadow, R.string.lg_shadow_offset_y, 0f, 24f, 4f, "dp"),
    ShadowAlpha("shadow_alpha", GlassGroup.Shadow, R.string.lg_shadow_alpha, 0f, 100f, 10f, "%"),

    InnerShadowOn("inner_shadow_on", GlassGroup.InnerShadow, R.string.lg_inner_shadow_on, 0f, 1f, 0f),
    InnerShadowRadius("inner_shadow_radius", GlassGroup.InnerShadow, R.string.lg_inner_shadow_radius, 0f, 48f, 24f, "dp"),
    InnerShadowOffsetY("inner_shadow_offset_y", GlassGroup.InnerShadow, R.string.lg_inner_shadow_offset_y, 0f, 48f, 24f, "dp"),
    InnerShadowAlpha("inner_shadow_alpha", GlassGroup.InnerShadow, R.string.lg_inner_shadow_alpha, 0f, 100f, 15f, "%"),

    SurfaceAlpha("surface_alpha", GlassGroup.Surface, R.string.lg_surface_alpha, 0f, 100f, 30f, "%"),
    ;

    val key = stringPreferencesKey("liquid_glass_$id")
    val isSwitch: Boolean get() = max == 1f && min == 0f && step == 1f
}

internal const val GlassHighlightDefault = "default"
internal const val GlassHighlightPlain = "plain"
internal const val GlassHighlightAmbient = "ambient"

internal val GlassHighlightStyleKey = stringPreferencesKey("liquid_glass_highlight_style")

/** Current value of every liquid glass option. Also used later by the bar and mini player. */
@Composable
internal fun rememberGlassValues(): Map<GlassOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return GlassOpt.entries.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectAsStateWithLifecycle(initialValue = opt.default).value
    }
}

@Composable
internal fun rememberGlassHighlightStyle(): String {
    val prefs = koinInject<PreferencesManager>()
    val style by prefs.getString(GlassHighlightStyleKey, GlassHighlightDefault)
        .collectAsStateWithLifecycle(initialValue = GlassHighlightDefault)
    return style
}

@Composable
internal fun LiquidGlassSettingsCard() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberGlassValues()
    val style = rememberGlassHighlightStyle()

    AboutSectionCard(title = stringResource(R.string.lg_title)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.lg_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassGroup.entries.forEach { group ->
                key(group) {
                    Text(
                        text = stringResource(group.label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    GlassOpt.entries.filter { it.group == group }.forEach { opt ->
                        key(opt) {
                            val saved = v.getValue(opt)
                            if (opt.isSwitch) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(opt.label), Modifier.weight(1f))
                                    Switch(
                                        checked = saved > 0.5f,
                                        onCheckedChange = {
                                            scope.launch { prefs.setFloat(opt.key, if (it) 1f else 0f) }
                                        },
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
                    }
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        GlassOpt.entries.forEach { prefs.setFloat(it.key, it.default) }
                        prefs.setString(GlassHighlightStyleKey, GlassHighlightDefault)
                    }
                },
            ) { Text(stringResource(R.string.lg_reset)) }
        }
    }
}
