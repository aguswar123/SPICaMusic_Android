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
    val textScale: Float = 1f,
    val lineGap: Float = 12f,
    val scaleSize: Float = 97f,
    val blurStep: Float = 0.8f,
    val blurMax: Float = 5f,
    val currentOpacity: Float = 0.85f,
    val dimLevel: Float = 0.2f,
    val fadeSeconds: Float = 0.4f,
    val cascadeMs: Float = 50f,
    val resumeSeconds: Float = 0.5f,
    val friction: Float = 0.95f,
    val bgOpacity: Float = 0.4f,
    val bgTextScale: Float = 0.7f,
    val bgStartSize: Float = 75f,
    val bgAlwaysBelow: Boolean = false,
    val duetGap: Float = 15f,
    val bgKeepSpace: Boolean = false,
    val sidePadding: Float = 28f,
    val sweep: Boolean = true,
    val unsungLevel: Float = 0.4f,
    val edgeWidth: Float = 0.5f,
    val wordFloat: Boolean = true,
    val floatHeight: Float = 0.05f,
    val floatMs: Float = 1000f,
    val smoothFloat: Boolean = true,
    val emphasis: Boolean = true,
    val emphasisStrength: Float = 1f,
    val emphasisMs: Float = 1000f,
    val emphasisLetters: Float = 7f,
    val heldFit: Boolean = true,
    val glow: Boolean = true,
    val glowStrength: Float = 1f,
    val appGlow: Boolean = true,
    val glowSize: Float = 1f,
    val dots: Boolean = true,
    val interludeGap: Float = 7f,
    val dotSize: Float = 1f,
    val credits: Boolean = true,
    val wordRoman: Boolean = true,
    val romanScale: Float = 0.5f,
    val romanTop: Boolean = false,
    val romanAlign: Float = 0.5f,
    val ruby: Boolean = true,
    val rubyScale: Float = 0.5f,
    val subOpacity: Float = 0.7f,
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
            "textScale" to textScale,
            "lineGap" to lineGap,
            "scaleSize" to scaleSize,
            "blurStep" to blurStep,
            "blurMax" to blurMax,
            "currentOpacity" to currentOpacity,
            "dimLevel" to dimLevel,
            "fadeSeconds" to fadeSeconds,
            "cascadeMs" to cascadeMs,
            "resumeSeconds" to resumeSeconds,
            "friction" to friction,
            "bgOpacity" to bgOpacity,
            "bgTextScale" to bgTextScale,
            "bgStartSize" to bgStartSize,
            "bgAlwaysBelow" to bgAlwaysBelow,
            "duetGap" to duetGap,
            "bgKeepSpace" to bgKeepSpace,
            "sidePadding" to sidePadding,
            "sweep" to sweep,
            "unsungLevel" to unsungLevel,
            "edgeWidth" to edgeWidth,
            "wordFloat" to wordFloat,
            "floatHeight" to floatHeight,
            "floatMs" to floatMs,
            "smoothFloat" to smoothFloat,
            "emphasis" to emphasis,
            "emphasisStrength" to emphasisStrength,
            "emphasisMs" to emphasisMs,
            "emphasisLetters" to emphasisLetters,
            "heldFit" to heldFit,
            "glow" to glow,
            "glowStrength" to glowStrength,
            "appGlow" to appGlow,
            "glowSize" to glowSize,
            "dots" to dots,
            "interludeGap" to interludeGap,
            "dotSize" to dotSize,
            "credits" to credits,
            "wordRoman" to wordRoman,
            "romanScale" to romanScale,
            "romanTop" to romanTop,
            "romanAlign" to romanAlign,
            "ruby" to ruby,
            "rubyScale" to rubyScale,
            "subOpacity" to subOpacity,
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
                textScale = float("textScale", d.textScale),
                lineGap = float("lineGap", d.lineGap),
                scaleSize = float("scaleSize", d.scaleSize),
                blurStep = float("blurStep", d.blurStep),
                blurMax = float("blurMax", d.blurMax),
                currentOpacity = float("currentOpacity", d.currentOpacity),
                dimLevel = float("dimLevel", d.dimLevel),
                fadeSeconds = float("fadeSeconds", d.fadeSeconds),
                cascadeMs = float("cascadeMs", d.cascadeMs),
                resumeSeconds = float("resumeSeconds", d.resumeSeconds),
                friction = float("friction", d.friction),
                bgOpacity = float("bgOpacity", d.bgOpacity),
                bgTextScale = float("bgTextScale", d.bgTextScale),
                bgStartSize = float("bgStartSize", d.bgStartSize),
                bgAlwaysBelow = flag("bgAlwaysBelow", d.bgAlwaysBelow),
                duetGap = float("duetGap", d.duetGap),
                bgKeepSpace = flag("bgKeepSpace", d.bgKeepSpace),
                sidePadding = float("sidePadding", d.sidePadding),
                sweep = flag("sweep", d.sweep),
                unsungLevel = float("unsungLevel", d.unsungLevel),
                edgeWidth = float("edgeWidth", d.edgeWidth),
                wordFloat = flag("wordFloat", d.wordFloat),
                floatHeight = float("floatHeight", d.floatHeight),
                floatMs = float("floatMs", d.floatMs),
                smoothFloat = flag("smoothFloat", d.smoothFloat),
                emphasis = flag("emphasis", d.emphasis),
                emphasisStrength = float("emphasisStrength", d.emphasisStrength),
                emphasisMs = float("emphasisMs", d.emphasisMs),
                emphasisLetters = float("emphasisLetters", d.emphasisLetters),
                heldFit = flag("heldFit", d.heldFit),
                glow = flag("glow", d.glow),
                glowStrength = float("glowStrength", d.glowStrength),
                appGlow = flag("appGlow", d.appGlow),
                glowSize = float("glowSize", d.glowSize),
                dots = flag("dots", d.dots),
                interludeGap = float("interludeGap", d.interludeGap),
                dotSize = float("dotSize", d.dotSize),
                credits = flag("credits", d.credits),
                wordRoman = flag("wordRoman", d.wordRoman),
                romanScale = float("romanScale", d.romanScale),
                romanTop = flag("romanTop", d.romanTop),
                romanAlign = float("romanAlign", d.romanAlign),
                ruby = flag("ruby", d.ruby),
                rubyScale = float("rubyScale", d.rubyScale),
                subOpacity = float("subOpacity", d.subOpacity),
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
