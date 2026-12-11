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
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuConfigRecord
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
    val cornerRadius: Float = -1f,
    val colorScheme: String = "auto",
    val alignment: String = "auto",
    val menuWidth: Float = -1f,
    val fontFamily: String = "inter",
    // Testing
    val demoButton: Boolean = false,
)

private fun Int.toTint(): Color? = if (this == 0) null else Color.valueOf(this)

private fun Float.orNull(): Float? = if (this < 0f) null else this

/** Settings of the open menu, in the engine's own type. */
fun MorphSettings.toMenuConfig() =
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
    )

/** Settings of the button and the morph, in the engine's own type. */
fun MorphSettings.toTriggerConfig() =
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
