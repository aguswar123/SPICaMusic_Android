package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

internal enum class AmllAnchor { Top, Center, Bottom }

internal data class AmllTimingOptions(
    val normalizeSpaces: Boolean = true,
    val resetLineTimes: Boolean = true,
    val syncBackground: Boolean = true,
    val cutOverlaps: Boolean = true,
    val advanceStart: Boolean = true,
)

/** AMLL's player options. Later patches add theirs here. */
internal data class AmllSettings(
    val alignPosition: Float = 0.35f,
    val alignAnchor: AmllAnchor = AmllAnchor.Center,
    val spring: Boolean = true,
    val customSpring: Boolean = false,
    val mass: Float = 0.9f,
    val damping: Float = 15f,
    val stiffness: Float = 90f,
    val overscan: Float = 300f,
    val returnFar: Boolean = true,
    val returnDelay: Float = 3f,
    val scale: Boolean = true,
    val blur: Boolean = true,
    val hidePassed: Boolean = false,
    val scaleMass: Float = 2f,
    val scaleDamping: Float = 25f,
    val scaleStiffness: Float = 100f,
    val timing: AmllTimingOptions = AmllTimingOptions(),
) {
    fun encode(): String =
        listOf(
            "position" to alignPosition,
            "anchor" to alignAnchor.name,
            "spring" to spring,
            "custom" to customSpring,
            "mass" to mass,
            "damping" to damping,
            "stiffness" to stiffness,
            "overscan" to overscan,
            "returnFar" to returnFar,
            "returnDelay" to returnDelay,
            "scale" to scale,
            "blur" to blur,
            "hidePassed" to hidePassed,
            "scaleMass" to scaleMass,
            "scaleDamping" to scaleDamping,
            "scaleStiffness" to scaleStiffness,
            "spaces" to timing.normalizeSpaces,
            "lineTimes" to timing.resetLineTimes,
            "syncBg" to timing.syncBackground,
            "overlaps" to timing.cutOverlaps,
            "advance" to timing.advanceStart,
        ).joinToString(";") { "${it.first}=${it.second}" }

    companion object {
        fun decode(text: String): AmllSettings {
            val values = text.split(";").associate { it.substringBefore("=") to it.substringAfter("=", "") }

            fun float(
                key: String,
                fallback: Float,
            ) = values[key]?.toFloatOrNull() ?: fallback

            fun flag(
                key: String,
                fallback: Boolean,
            ) = values[key]?.toBooleanStrictOrNull() ?: fallback

            val d = AmllSettings()
            return AmllSettings(
                alignPosition = float("position", d.alignPosition),
                alignAnchor = AmllAnchor.entries.firstOrNull { it.name == values["anchor"] } ?: d.alignAnchor,
                spring = flag("spring", d.spring),
                customSpring = flag("custom", d.customSpring),
                mass = float("mass", d.mass),
                damping = float("damping", d.damping),
                stiffness = float("stiffness", d.stiffness),
                overscan = float("overscan", d.overscan),
                returnFar = flag("returnFar", d.returnFar),
                returnDelay = float("returnDelay", d.returnDelay),
                scale = flag("scale", d.scale),
                blur = flag("blur", d.blur),
                hidePassed = flag("hidePassed", d.hidePassed),
                scaleMass = float("scaleMass", d.scaleMass),
                scaleDamping = float("scaleDamping", d.scaleDamping),
                scaleStiffness = float("scaleStiffness", d.scaleStiffness),
                timing =
                    AmllTimingOptions(
                        normalizeSpaces = flag("spaces", true),
                        resetLineTimes = flag("lineTimes", true),
                        syncBackground = flag("syncBg", true),
                        cutOverlaps = flag("overlaps", true),
                        advanceStart = flag("advance", true),
                    ),
            )
        }
    }
}

internal val AmllSettingsKey = stringPreferencesKey("amll_settings")

@Composable
internal fun rememberAmllSettings(): AmllSettings {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getString(AmllSettingsKey).map(AmllSettings::decode) }
    val settings by flow.collectWarm("amll_settings", AmllSettings())
    return settings
}
