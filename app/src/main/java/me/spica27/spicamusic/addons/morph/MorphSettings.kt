package me.spica27.spicamusic.addons.morph

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.morph.engine.records.GlassAbsorbRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassKyantRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuConfigRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuStyleRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassShrinkRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassTriggerConfigRecord
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import androidx.datastore.preferences.core.stringPreferencesKey

/** Morph = the glass menu that morphs out of its button (original engine in addons/morph/engine). */
object MorphAddon : Addon {
    override val id = "morph"
    override val titleRes = R.string.morph_title
    override val descriptionRes = R.string.morph_desc
}

/**
 * Every adjustable setting of the original glass menu. Defaults are the original defaults.
 * Special values: tint color 0 = auto, negative optional numbers = auto / original default.
 */
@Serializable
data class MorphSettings(
    // Motion
    val morphOrigin: String = "trigger",
    val speed: Float = 1f,
    val shrinkDuration: Float = 0.21f,
    val shrinkScale: Float = 0.25f,
    val shrinkDamping: Float = -1f,
    val absorbDuration: Float = 0.35f,
    val absorbDamping: Float = 0.8f,
    // Menu glass
    val menuBlur: Float = 16f,
    val menuMorphBlur: Float = 1f,
    val menuTintColor: Int = 0,
    val menuTintOpacity: Float = -1f,
    val menuSaturation: Float = 1f,
    val menuRefraction: Float = 1f,
    val menuRim: Float = 1f,
    val menuShine: Float = 1f,
    val menuHighlightOpacity: Float = 1f,
    val menuJelly: Float = 1f,
    // Button glass
    val triggerBlur: Float = 1f,
    val triggerTintColor: Int = 0,
    val triggerTintOpacity: Float = -1f,
    val triggerSaturation: Float = 1f,
    val triggerRefraction: Float = 1f,
    val triggerRim: Float = 1f,
    val triggerShine: Float = 1f,
    val triggerJelly: Float = 1f,
    // Menu options
    val glass: Boolean = true,
    val glassStyle: String = MorphGlassDefault,
    val cornerRadius: Float = -1f,
    val colorScheme: String = "auto",
    val alignment: String = "auto",
    val menuWidth: Float = -1f,
    // Menu layout (defaults = original look)
    val headerTextSize: Float = 13f,
    val menuTextSize: Float = 17f,
    val menuSubtitleSize: Float = 13f,
    val menuIconSize: Float = 19.5f,
    val menuIconX: Float = 40f,
    val menuTextGap: Float = 14.25f,
    val menuRowHeight: Float = 42f,
    val dividerSpacing: Float = 10f,
    val dividerHeight: Float = 1f,
    val dividerOpacity: Float = -1f,
    val menuCornerRadius: Float = 34f,
    val checkOnRight: Boolean = false,
    // Where Morph is used (false = only the demo button)
    val appButtons: Boolean = false,
    // Testing
    val demoButton: Boolean = false,
)

private fun Int.toTint(): Color? = if (this == 0) null else Color.valueOf(this)

private fun Float.orNull(): Float? = if (this < 0f) null else this

/** Settings of the open menu, in the engine's own type. */
fun MorphSettings.toMenuConfig(kyant: GlassKyantRecord? = null) =
    GlassMenuConfigRecord(
        blur = menuBlur,
        morphBlur = menuMorphBlur,
        tintColor = menuTintColor.toTint(),
        tintOpacity = menuTintOpacity.orNull(),
        saturation = menuSaturation,
        refraction = menuRefraction,
        rim = menuRim,
        shine = menuShine,
        highlightOpacity = menuHighlightOpacity,
        jelly = menuJelly,
        speed = speed,
        kyant = kyant,
    )

/** Layout of the open menu (sizes, spacing, dividers, corner radius), in the engine's own type. */
fun MorphSettings.toMenuStyle() =
    GlassMenuStyleRecord(
        headerTextSize = headerTextSize,
        textSize = menuTextSize,
        subtitleSize = menuSubtitleSize,
        iconSize = menuIconSize,
        iconX = menuIconX,
        textGap = menuTextGap,
        rowHeight = menuRowHeight,
        dividerSpacing = dividerSpacing,
        dividerHeight = dividerHeight,
        dividerOpacity = dividerOpacity.orNull(),
        cornerRadius = menuCornerRadius,
        checkOnRight = checkOnRight,
    )

/** Ready-made layout: Apple Music style. Only touches the layout settings and the menu width. */
fun MorphSettings.withAppleLayout() =
    copy(
        headerTextSize = 13f, menuTextSize = 17f, menuSubtitleSize = 13f, menuIconSize = 22f,
        menuIconX = 34f, menuTextGap = 16f, menuRowHeight = 48f, dividerSpacing = 12f,
        dividerHeight = 1f, dividerOpacity = 0.18f, menuCornerRadius = 40f, checkOnRight = true,
        menuWidth = 280f,
    )

/** Back to the original layout. Other settings stay. */
fun MorphSettings.withOriginalLayout(): MorphSettings {
    val d = MorphSettings()
    return copy(
        headerTextSize = d.headerTextSize, menuTextSize = d.menuTextSize, menuSubtitleSize = d.menuSubtitleSize,
        menuIconSize = d.menuIconSize, menuIconX = d.menuIconX, menuTextGap = d.menuTextGap,
        menuRowHeight = d.menuRowHeight, dividerSpacing = d.dividerSpacing, dividerHeight = d.dividerHeight,
        dividerOpacity = d.dividerOpacity, menuCornerRadius = d.menuCornerRadius, checkOnRight = d.checkOnRight,
        menuWidth = d.menuWidth,
    )
}

/** Settings of the button and the morph, in the engine's own type. */
fun MorphSettings.toTriggerConfig(kyant: GlassKyantRecord? = null) =
    GlassTriggerConfigRecord(
        blur = triggerBlur,
        tintColor = triggerTintColor.toTint(),
        tintOpacity = triggerTintOpacity.orNull(),
        saturation = triggerSaturation,
        refraction = triggerRefraction,
        rim = triggerRim,
        shine = triggerShine,
        jelly = triggerJelly,
        morphOrigin = morphOrigin,
        shrink = GlassShrinkRecord(duration = shrinkDuration, damping = shrinkDamping.orNull(), scale = shrinkScale),
        absorb = GlassAbsorbRecord(duration = absorbDuration, damping = absorbDamping),
        kyant = kyant,
    )

class MorphSettingsStore(
    private val prefs: PreferencesManager,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val key = stringPreferencesKey("morph_settings_json")

    val settings: Flow<MorphSettings> =
        prefs.getString(key, "").map { raw ->
            runCatching { if (raw.isBlank()) MorphSettings() else json.decodeFromString(MorphSettings.serializer(), raw) }
                .getOrDefault(MorphSettings())
        }

    suspend fun save(value: MorphSettings) = prefs.setString(key, json.encodeToString(MorphSettings.serializer(), value))
}

@Composable
fun rememberMorphSettingsStore(): MorphSettingsStore {
    val prefs = koinInject<PreferencesManager>()
    return remember(prefs) { MorphSettingsStore(prefs) }
}
