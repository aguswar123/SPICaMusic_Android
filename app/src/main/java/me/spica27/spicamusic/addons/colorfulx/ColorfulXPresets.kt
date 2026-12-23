package me.spica27.spicamusic.addons.colorfulx

import androidx.annotation.StringRes
import kotlin.random.Random
import me.spica27.spicamusic.R

/**
 * One color for the ColorfulX engine. Channels are 0..1 in sRGB, like the original library.
 * [a] is the opacity of the color (the original presets use 1 except two of them, see below).
 */
data class ColorfulXColor(
    val r: Float,
    val g: Float,
    val b: Float,
    val a: Float = 1f,
) {
    fun withAlpha(alpha: Float) = copy(a = alpha)
}

/** Same as the original `make(r, g, b)` helper: channels given as 0..255, opaque. */
internal fun rgb255(
    r: Int,
    g: Int,
    b: Int,
) = ColorfulXColor(r / 255f, g / 255f, b / 255f)

/**
 * The 19 built-in palettes of ColorfulX, copied from the original library (ColorfulPreset).
 * Two presets are not fully opaque in the original:
 *  - COLORFUL: every color has opacity 0.5
 *  - APPLE_INTELLIGENCE: every color gets a random opacity between 0.75 and 1.0
 */
enum class ColorfulXPreset(
    val id: String,
    @StringRes val nameRes: Int,
    private val colors: List<ColorfulXColor>,
    private val alpha: Float? = null,
    private val randomAlpha: ClosedFloatingPointRange<Float>? = null,
) {
    SUNRISE(
        id = "sunrise",
        nameRes = R.string.colorfulx_preset_sunrise,
        colors =
            listOf(
                rgb255(186, 143, 181),
                rgb255(231, 157, 175),
                rgb255(248, 181, 169),
                rgb255(254, 227, 169),
            ),
    ),
    SUNSET(
        id = "sunset",
        nameRes = R.string.colorfulx_preset_sunset,
        colors =
            listOf(
                rgb255(233, 129, 28),
                rgb255(244, 172, 86),
                rgb255(169, 31, 43),
                rgb255(208, 63, 29),
            ),
    ),
    LOVE(
        id = "love",
        nameRes = R.string.colorfulx_preset_love,
        colors =
            listOf(
                rgb255(254, 116, 97),
                rgb255(243, 8, 32),
                rgb255(250, 193, 208),
                rgb255(193, 123, 126),
            ),
    ),
    OCEAN(
        id = "ocean",
        nameRes = R.string.colorfulx_preset_ocean,
        colors =
            listOf(
                rgb255(224, 244, 233),
                rgb255(128, 193, 184),
                rgb255(14, 179, 171),
                rgb255(3, 144, 150),
            ),
    ),
    BARBIE(
        id = "barbie",
        nameRes = R.string.colorfulx_preset_barbie,
        colors =
            listOf(
                rgb255(254, 143, 229),
                rgb255(255, 126, 179),
                rgb255(254, 144, 195),
                rgb255(230, 96, 160),
            ),
    ),
    STARRY(
        id = "starry",
        nameRes = R.string.colorfulx_preset_starry,
        colors =
            listOf(
                rgb255(244, 245, 168),
                rgb255(108, 137, 198),
                rgb255(44, 59, 108),
                rgb255(22, 30, 45),
            ),
    ),
    JELLY(
        id = "jelly",
        nameRes = R.string.colorfulx_preset_jelly,
        colors =
            listOf(
                rgb255(54, 151, 174),
                rgb255(19, 49, 75),
                rgb255(178, 133, 193),
                rgb255(237, 210, 233),
            ),
    ),
    LAVANDULA(
        id = "lavandula",
        nameRes = R.string.colorfulx_preset_lavandula,
        colors =
            listOf(
                rgb255(164, 149, 211),
                rgb255(190, 138, 198),
                rgb255(67, 15, 129),
                rgb255(168, 144, 181),
            ),
    ),
    WATERMELON(
        id = "watermelon",
        nameRes = R.string.colorfulx_preset_watermelon,
        colors =
            listOf(
                rgb255(203, 18, 25),
                rgb255(255, 103, 112),
                rgb255(233, 167, 80),
                rgb255(162, 183, 4),
            ),
    ),
    DANDELION(
        id = "dandelion",
        nameRes = R.string.colorfulx_preset_dandelion,
        colors =
            listOf(
                rgb255(227, 213, 186),
                rgb255(240, 242, 230),
                rgb255(181, 230, 220),
                rgb255(104, 154, 141),
            ),
    ),
    LEMON(
        id = "lemon",
        nameRes = R.string.colorfulx_preset_lemon,
        colors =
            listOf(
                rgb255(233, 227, 140),
                rgb255(207, 217, 187),
                rgb255(212, 231, 238),
                rgb255(127, 186, 216),
            ),
    ),
    SPRING(
        id = "spring",
        nameRes = R.string.colorfulx_preset_spring,
        colors =
            listOf(
                rgb255(254, 109, 170),
                rgb255(254, 169, 199),
                rgb255(252, 250, 246),
                rgb255(99, 147, 164),
            ),
    ),
    SUMMER(
        id = "summer",
        nameRes = R.string.colorfulx_preset_summer,
        colors =
            listOf(
                rgb255(65, 71, 42),
                rgb255(232, 222, 106),
                rgb255(105, 129, 70),
                rgb255(79, 100, 52),
            ),
    ),
    AUTUMN(
        id = "autumn",
        nameRes = R.string.colorfulx_preset_autumn,
        colors =
            listOf(
                rgb255(251, 176, 57),
                rgb255(239, 122, 51),
                rgb255(231, 82, 44),
                rgb255(189, 60, 43),
            ),
    ),
    WINTER(
        id = "winter",
        nameRes = R.string.colorfulx_preset_winter,
        colors =
            listOf(
                rgb255(190, 212, 240),
                rgb255(129, 152, 205),
                rgb255(196, 181, 215),
                rgb255(243, 243, 243),
            ),
    ),
    NEON(
        id = "neon",
        nameRes = R.string.colorfulx_preset_neon,
        colors =
            listOf(
                rgb255(22, 4, 74),
                rgb255(240, 54, 248),
                rgb255(79, 216, 248),
                rgb255(74, 0, 217),
            ),
    ),
    AURORA(
        id = "aurora",
        nameRes = R.string.colorfulx_preset_aurora,
        colors =
            listOf(
                rgb255(0, 209, 172),
                rgb255(0, 150, 150),
                rgb255(4, 76, 112),
                rgb255(23, 38, 69),
            ),
    ),
    APPLE_INTELLIGENCE(
        id = "appleIntelligence",
        nameRes = R.string.colorfulx_preset_appleintelligence,
        colors =
            listOf(
                rgb255(239, 176, 76),
                rgb255(233, 128, 86),
                rgb255(234, 75, 107),
                rgb255(230, 97, 165),
                rgb255(223, 138, 233),
                rgb255(192, 160, 245),
                rgb255(100, 181, 245),
                rgb255(126, 201, 238),
            ),
        randomAlpha = 0.75f..1.0f,
    ),
    COLORFUL(
        id = "colorful",
        nameRes = R.string.colorfulx_preset_colorful,
        colors =
            listOf(
                ColorfulXColor(0.9586862922f, 0.660125792f, 0.8447988033f),
                ColorfulXColor(0.8714533448f, 0.723166883f, 0.9342088699f),
                ColorfulXColor(0.7458761334f, 0.7851135731f, 0.9899476171f),
                ColorfulXColor(0.4398113191f, 0.8953480721f, 0.9796616435f),
                ColorfulXColor(0.3484552801f, 0.933657825f, 0.9058339596f),
                ColorfulXColor(0.5567936897f, 0.9780793786f, 0.6893508434f),
            ),
        alpha = 0.5f,
    ),
    ;

    /** The colors to hand to the engine. Presets with random opacity give new values each call. */
    fun colorsForUse(random: Random = Random.Default): List<ColorfulXColor> =
        colors.map { c ->
            when {
                alpha != null -> c.withAlpha(alpha)
                randomAlpha != null -> c.withAlpha(random.nextFloat() * (randomAlpha.endInclusive - randomAlpha.start) + randomAlpha.start)
                else -> c
            }
        }

    companion object {
        fun fromId(id: String?): ColorfulXPreset = entries.firstOrNull { it.id == id } ?: AURORA
    }
}
