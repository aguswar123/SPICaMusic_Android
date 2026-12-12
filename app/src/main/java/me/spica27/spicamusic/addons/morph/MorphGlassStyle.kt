package me.spica27.spicamusic.addons.morph

import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.morph.engine.records.GlassKyantRecord

/** Glass style of Morph: the original engine glass, or the Kyant look from Liquid glass v2. */
const val MorphGlassDefault = "default"
const val MorphGlassKyant = "kyant"

/** The Liquid glass v2 options that make the shared glass look. */
internal val MorphKyantOpts: List<GlassOpt> = GlassOpt.entries.filter { it.group.card == GlassCard.Glass }

/** Builds the engine record from the stored Liquid glass v2 values. Percent values become fractions. */
internal fun kyantRecordOf(
    v: Map<GlassOpt, Float>,
    highlightStyle: String,
): GlassKyantRecord {
    fun f(o: GlassOpt) = v[o] ?: o.default
    fun on(o: GlassOpt) = f(o) >= 0.5f
    fun pct(o: GlassOpt) = f(o) / 100f
    return GlassKyantRecord(
        blurRadius = f(GlassOpt.BlurRadius),
        vibrancy = on(GlassOpt.Vibrancy),
        brightness = pct(GlassOpt.Brightness),
        contrast = pct(GlassOpt.Contrast),
        saturation = pct(GlassOpt.Saturation),
        depthEffect = on(GlassOpt.DepthEffect),
        chromatic = on(GlassOpt.Chromatic),
        refractionHeight = f(GlassOpt.RefractionHeight),
        refractionAmount = f(GlassOpt.RefractionAmount),
        highlightOn = on(GlassOpt.HighlightOn),
        highlightWidth = f(GlassOpt.HighlightWidth),
        highlightAlpha = pct(GlassOpt.HighlightAlpha),
        highlightAngle = f(GlassOpt.HighlightAngle),
        highlightFalloff = pct(GlassOpt.HighlightFalloff),
        highlightIntensity = pct(GlassOpt.HighlightIntensity),
        highlightStyle = highlightStyle,
        shadowOn = on(GlassOpt.ShadowOn),
        shadowRadius = f(GlassOpt.ShadowRadius),
        shadowOffsetY = f(GlassOpt.ShadowOffsetY),
        shadowAlpha = pct(GlassOpt.ShadowAlpha),
        innerShadowOn = on(GlassOpt.InnerShadowOn),
        innerShadowRadius = f(GlassOpt.InnerShadowRadius),
        innerShadowOffsetY = f(GlassOpt.InnerShadowOffsetY),
        innerShadowAlpha = pct(GlassOpt.InnerShadowAlpha),
        surfaceAlpha = pct(GlassOpt.SurfaceAlpha),
    )
}
