package me.spica27.spicamusic.addons.morph.engine.records

/**
 * Kyant glass look for the Morph engine (values of Liquid glass v2 -> Glass look).
 * Sizes are in dp, fractions are 0..1 (1 = 100%). Defaults equal the Liquid glass v2 defaults.
 */
data class GlassKyantRecord(
  val blurRadius: Float = 4f,
  val vibrancy: Boolean = true,
  val brightness: Float = 0f,
  val contrast: Float = 1f,
  val saturation: Float = 1f,
  val backdropOpacity: Float = 1f,
  val depthEffect: Boolean = false,
  val chromatic: Boolean = false,
  val refractionHeight: Float = 16f,
  val refractionAmount: Float = 32f,
  val highlightOn: Boolean = true,
  val highlightWidth: Float = 0.5f,
  val highlightBlur: Float = 0.25f,
  val highlightAlpha: Float = 1f,
  val highlightAngle: Float = 45f,
  val highlightFalloff: Float = 1f,
  val highlightIntensity: Float = 0.38f,
  val highlightStyle: String = "default",
  val shadowOn: Boolean = true,
  val shadowRadius: Float = 24f,
  val shadowOffsetX: Float = 0f,
  val shadowOffsetY: Float = 4f,
  val shadowAlpha: Float = 0.1f,
  val shadowWhite: Boolean = false,
  val innerShadowOn: Boolean = false,
  val innerShadowRadius: Float = 24f,
  val innerShadowOffsetX: Float = 0f,
  val innerShadowOffsetY: Float = 24f,
  val innerShadowAlpha: Float = 0.15f,
  val innerShadowWhite: Boolean = false,
  val surfaceAlpha: Float = 0.3f,
)
