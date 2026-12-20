package me.spica27.spicamusic.addons.colordodge

import androidx.annotation.StringRes
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/**
 * Blend-mode gradient text (the "color dodge" look). Not used by the app yet: it only has a
 * settings/preview screen, and [ColorDodgeText] is ready for a future feature to use.
 * Not in AddonRegistry.all because it has its own screen (like Fonts).
 */
object ColorDodgeAddon : Addon {
    override val id = "color_dodge"
    override val titleRes = R.string.cdodge_title
    override val descriptionRes = R.string.cdodge_desc
}

/** How the text mixes with what is behind it. */
enum class CdBlend(
    val id: String,
    @StringRes val label: Int,
    val mode: BlendMode,
) {
    Normal("normal", R.string.cdodge_blend_normal, BlendMode.SrcOver),
    Screen("screen", R.string.cdodge_blend_screen, BlendMode.Screen),
    Overlay("overlay", R.string.cdodge_blend_overlay, BlendMode.Overlay),
    SoftLight("soft_light", R.string.cdodge_blend_soft_light, BlendMode.Softlight),
    ColorDodge("color_dodge", R.string.cdodge_blend_color_dodge, BlendMode.ColorDodge),
    Plus("plus", R.string.cdodge_blend_plus, BlendMode.Plus),
}

enum class CdFont(
    val id: String,
    @StringRes val label: Int,
    val family: FontFamily,
    val weight: FontWeight,
    val scale: Float,
) {
    Serif("serif", R.string.cdodge_font_serif, FontFamily.Serif, FontWeight.Bold, 1f),
    Sans("sans", R.string.cdodge_font_sans, FontFamily.SansSerif, FontWeight.Black, 1f),
    Script("script", R.string.cdodge_font_script, FontFamily.Cursive, FontWeight.Normal, 1.25f),
}

enum class CdFill(
    val id: String,
    @StringRes val label: Int,
) {
    Peach("peach", R.string.cdodge_fill_peach),
    Pink("pink", R.string.cdodge_fill_pink),
    White("white", R.string.cdodge_fill_white),
    ;

    fun brush(): Brush =
        when (this) {
            Peach -> Brush.horizontalGradient(0f to Color(0xFFFFB89A), 0.7f to Color.White, 1f to Color.White)
            Pink -> Brush.horizontalGradient(0f to Color(0xFFF7C6E8), 1f to Color(0xFFD9A5FF))
            White -> SolidColor(Color.White)
        }
}

/** Preview backdrops (a colour plus a soft glow). */
enum class CdBackdrop(
    val id: String,
    @StringRes val label: Int,
    val base: Color,
    val core: Color,
    val edge: Color,
) {
    Red("red", R.string.cdodge_bg_red, Color(0xFF9B1C22), Color.White, Color(0xFFF3D7DA)),
    Purple("purple", R.string.cdodge_bg_purple, Color(0xFF6B2B8F), Color(0xFFD77FC0), Color(0xFF9A4DB5)),
    Dark("dark", R.string.cdodge_bg_dark, Color(0xFF15101A), Color(0xFF7A3A5A), Color(0xFF3A2038)),
}

fun DrawScope.drawCdBackdrop(backdrop: CdBackdrop) {
    drawRect(backdrop.base)
    drawRect(
        Brush.radialGradient(
            colorStops = arrayOf(0f to backdrop.core, 0.45f to backdrop.edge, 1f to Color.Transparent),
            center = Offset(size.width * 0.65f, size.height * 0.45f),
            radius = size.width * 0.6f,
        ),
    )
}

/** Everything the user can set on the Color Dodge screen. */
data class ColorDodgeSettings(
    val blend: CdBlend = CdBlend.ColorDodge,
    val font: CdFont = CdFont.Serif,
    val fill: CdFill = CdFill.Peach,
    val backdrop: CdBackdrop = CdBackdrop.Red,
    val text: String = "Sample Title",
    val opacity: Float = 1f,
)

internal class ColorDodgeStore(
    private val prefs: PreferencesManager,
) {
    private val d = ColorDodgeSettings()

    val flow: Flow<ColorDodgeSettings> =
        combine(
            combine(
                prefs.getString(K_BLEND, d.blend.id),
                prefs.getString(K_FONT, d.font.id),
                prefs.getString(K_FILL, d.fill.id),
            ) { a, b, c -> Triple(a, b, c) },
            combine(
                prefs.getString(K_BACKDROP, d.backdrop.id),
                prefs.getString(K_TEXT, d.text),
                prefs.getFloat(K_OPACITY, d.opacity),
            ) { a, b, c -> Triple(a, b, c) },
        ) { (blend, font, fill), (backdrop, text, opacity) ->
            ColorDodgeSettings(
                blend = CdBlend.entries.firstOrNull { it.id == blend } ?: d.blend,
                font = CdFont.entries.firstOrNull { it.id == font } ?: d.font,
                fill = CdFill.entries.firstOrNull { it.id == fill } ?: d.fill,
                backdrop = CdBackdrop.entries.firstOrNull { it.id == backdrop } ?: d.backdrop,
                text = text,
                opacity = opacity.coerceIn(0.2f, 1f),
            )
        }

    suspend fun setBlend(v: CdBlend) = prefs.setString(K_BLEND, v.id)

    suspend fun setFont(v: CdFont) = prefs.setString(K_FONT, v.id)

    suspend fun setFill(v: CdFill) = prefs.setString(K_FILL, v.id)

    suspend fun setBackdrop(v: CdBackdrop) = prefs.setString(K_BACKDROP, v.id)

    suspend fun setText(v: String) = prefs.setString(K_TEXT, v)

    suspend fun setOpacity(v: Float) = prefs.setFloat(K_OPACITY, v)

    suspend fun reset() {
        setBlend(d.blend)
        setFont(d.font)
        setFill(d.fill)
        setBackdrop(d.backdrop)
        setText(d.text)
        setOpacity(d.opacity)
    }

    private companion object {
        val K_BLEND = stringPreferencesKey("colordodge_blend")
        val K_FONT = stringPreferencesKey("colordodge_font")
        val K_FILL = stringPreferencesKey("colordodge_fill")
        val K_BACKDROP = stringPreferencesKey("colordodge_backdrop")
        val K_TEXT = stringPreferencesKey("colordodge_text")
        val K_OPACITY = stringPreferencesKey("colordodge_opacity")
    }
}

/** The saved Color Dodge settings, updating live. For future features. */
@Composable
fun rememberColorDodgeSettings(): ColorDodgeSettings {
    val prefs = koinInject<PreferencesManager>()
    val store = remember(prefs) { ColorDodgeStore(prefs) }
    val state by store.flow.collectAsState(initial = ColorDodgeSettings())
    return state
}

/**
 * Draws this content into its own layer and mixes it with what is already drawn behind it using
 * [mode] (like CSS mix-blend-mode). The parent should be drawn as one offscreen layer, e.g.
 * graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }, so the text blends only
 * with its own backdrop.
 */
fun Modifier.colorDodgeBlend(
    mode: BlendMode,
    opacity: Float = 1f,
): Modifier =
    drawWithContent {
        val paint =
            Paint().apply {
                this.blendMode = mode
                this.alpha = opacity
            }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            canvas.restore()
        }
    }

/** Gradient text that blends with the backdrop. Ready for a future feature; nothing uses it yet. */
@Composable
fun ColorDodgeText(
    text: String,
    modifier: Modifier = Modifier,
    settings: ColorDodgeSettings = rememberColorDodgeSettings(),
    fontSize: TextUnit = 56.sp,
) {
    val size = (fontSize.value * settings.font.scale).sp
    BasicText(
        text = text,
        modifier = modifier.colorDodgeBlend(settings.blend.mode, settings.opacity),
        style =
            TextStyle(
                brush = settings.fill.brush(),
                fontFamily = settings.font.family,
                fontWeight = settings.font.weight,
                fontSize = size,
                lineHeight = (size.value * 0.95f).sp,
            ),
    )
}

/**
 * Text in the Color Dodge look. It keeps the text's own [color], font and size. Only the blend
 * mode and opacity come from the settings; the settings gradient color is never used here.
 */
@Composable
fun ColorDodgeMidText(
    text: String,
    style: TextStyle,
    color: Color,
    settings: ColorDodgeSettings,
    modifier: Modifier = Modifier,
) {
    BasicText(
        text = text,
        modifier = modifier.colorDodgeBlend(settings.blend.mode, settings.opacity),
        style =
            style.copy(
                color = color,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
