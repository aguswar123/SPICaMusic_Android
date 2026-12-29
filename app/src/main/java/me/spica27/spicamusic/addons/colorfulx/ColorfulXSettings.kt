package me.spica27.spicamusic.addons.colorfulx

/** Where the gradient colors come from. */
enum class ColorfulXSource { Artwork, Preset, Custom }

/**
 * All ColorfulX options with their default values. Only the model for now: saving and the
 * settings screen come in later patches.
 *
 * Engine options (same names and meaning as the original library): speed, bias, noise,
 * transitionSpeed, frameLimit, renderScale, repeats. [power] is not an option in the
 * original (it is always 4); we keep it as an extra.
 */
data class ColorfulXSettings(
    val source: ColorfulXSource = ColorfulXSource.Artwork,
    // Artwork source
    val maxColors: Int = 4,
    val saturationBoost: Float = 0.3f,
    val brightnessLimit: Float = 0.6f,
    // Preset / custom source
    val presetId: String = ColorfulXPreset.AURORA.id,
    val customColors: List<Int> = listOf(0xFFBA8FB5.toInt(), 0xFFE79DAF.toInt(), 0xFFF8B5A9.toInt(), 0xFFFEE3A9.toInt()),
    // Motion
    val speed: Float = 0.2f,
    val transitionSpeed: Float = 5f,
    val repeats: Boolean = true,
    // Look
    val bias: Float = 0.01f,
    val power: Float = 4f,
    val noise: Float = 0f,
    // Performance
    val renderScale: Float = 0.25f,
    /** 0 = unlimited. */
    val frameLimit: Int = 30,
    val batterySaver: Boolean = true,
    // Artwork background page: colors set by hand (null = automatic from the cover), opaque ARGB
    val artTitle: Int? = null,
    val artBody: Int? = null,
    val artBackground: Int? = null,
    // Only used per artist ("Edit view"); not saved with the general options.
    val artThird: Int? = null,
    val featuredAlpha: Float = 0.7f,
    val tintLogo: Boolean = true,
    /** "Apply to": the new artist page. */
    val applyArtist: Boolean = false,
    /** "Apply to": the new album page. */
    val applyAlbum: Boolean = false,
    /** "Apply to": the STEMFY style player. */
    val applyPlayer: Boolean = false,
)

/** Allowed ranges for the sliders. */
object ColorfulXLimits {
    val maxColors = 2..6
    val saturationBoost = 0f..1f
    val brightnessLimit = 0.3f..0.85f
    val featuredAlpha = 0.4f..1f
    val customColorCount = 2..8
    val speed = 0f..2f
    val transitionSpeed = 1f..10f
    val bias = 0.001f..0.1f
    val power = 1f..8f
    val noise = 0f..1f
    val renderScale = 0.1f..1f
    val frameLimits = listOf(0, 30, 60)

    /** The engine has 8 color slots. */
    const val COLOR_SLOTS = 8
}
