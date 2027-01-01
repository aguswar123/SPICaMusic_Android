package me.spica27.spicamusic.addons.fonts

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.albumpage.AlbumPageOpt
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/**
 * Fonts for the whole app, one font + weight + size for each text role (page names, headings,
 * titles, ...). Not in AddonRegistry.all because it has its own screen (like Thumbnails).
 * With the add-on off nothing changes from the original look.
 */
object FontsAddon : Addon {
    override val id = "fonts"
    override val titleRes = R.string.fonts_title
    override val descriptionRes = R.string.fonts_desc
}

/** A kind of text. Each role covers some Material text styles (see [withFonts]). Defaults follow Aether. */
internal enum class FontRole(
    val id: String,
    @StringRes val title: Int,
    @StringRes val applies: Int,
    @StringRes val sample: Int,
    val defFont: String,
    val defWeight: Float,
) {
    Page("page", R.string.fonts_role_page, R.string.fonts_role_page_for, R.string.fonts_sample_page, FontIds.Pinyon, 400f),
    Head("head", R.string.fonts_role_head, R.string.fonts_role_head_for, R.string.fonts_sample_head, FontIds.Garamond, 400f),
    Title("title", R.string.fonts_role_title, R.string.fonts_role_title_for, R.string.fonts_sample_title, FontIds.Montserrat, 500f),
    Body("body", R.string.fonts_role_body, R.string.fonts_role_body_for, R.string.fonts_sample_body, FontIds.Garamond, 400f),
    Small("small", R.string.fonts_role_small, R.string.fonts_role_small_for, R.string.fonts_sample_small, FontIds.Garamond, 400f),
    Label("label", R.string.fonts_role_label, R.string.fonts_role_label_for, R.string.fonts_sample_label, FontIds.Montserrat, 500f),
    SongTitle("song_title", R.string.fonts_role_song_title, R.string.fonts_role_song_title_for, R.string.fonts_sample_song_title, FontIds.Montserrat, 400f),
    SongArtist("song_artist", R.string.fonts_role_song_artist, R.string.fonts_role_song_artist_for, R.string.fonts_sample_song_artist, FontIds.Garamond, 400f),
    SongDuration("song_duration", R.string.fonts_role_song_duration, R.string.fonts_role_song_duration_for, R.string.fonts_sample_song_duration, FontIds.Garamond, 400f),
    // Album page. Both follow the Body font until changed.
    AlbumTitle("album_title", R.string.fonts_role_album_title, R.string.fonts_role_album_title_for, R.string.fonts_sample_album_title, FontIds.Garamond, 700f),
    AlbumInfo("album_info", R.string.fonts_role_album_info, R.string.fonts_role_album_info_for, R.string.fonts_sample_album_info, FontIds.Garamond, 500f),
    // AMLL lyrics, translation, ruby and romanization. Follows the Headings font until changed. No size of its own.
    Lyrics("amll_lyrics", R.string.amll_font_role, R.string.amll_font_role_for, R.string.amll_font_sample, FontIds.Garamond, 800f),
}

internal object FontIds {
    const val System = "system"
    const val Pinyon = "pinyon"
    const val Garamond = "garamond"
    const val Montserrat = "montserrat"
    const val Mono = "mono"
}

internal object FontsKeys {
    val sizeAll = stringPreferencesKey("fonts_size_all")

    fun font(r: FontRole) = stringPreferencesKey("fonts_${r.id}_font")

    fun weight(r: FontRole) = stringPreferencesKey("fonts_${r.id}_weight")

    fun size(r: FontRole) = stringPreferencesKey("fonts_${r.id}_size")
}

/**
 * One font that can be picked. [wMin]..[wMax] is the real weight range of a variable font
 * (smooth); equal values mean one single weight. Built-in fonts come from `res/font`, added
 * fonts from [file].
 */
internal class FontDef(
    val id: String,
    val name: String,
    val resId: Int?,
    val file: File?,
    val wMin: Float,
    val wMax: Float,
    val isSystem: Boolean = false,
    @StringRes val descRes: Int? = null,
    /** True when the weight axis was made by the app from a single weight font (an approximation). */
    val synth: Boolean = false,
    /** Built-in fonts: one real font file per weight (100 to 900). Reliable on every Android version. */
    val resByWeight: Map<Int, Int>? = null,
    /** Added fonts after "Make all weights": one font file per weight. */
    val fileByWeight: Map<Int, File>? = null,
) {
    /** One font file with a weight axis (smooth). */
    val variable: Boolean get() = wMax > wMin && resByWeight == null && fileByWeight == null
    val multiFile: Boolean get() = resByWeight != null || fileByWeight != null
    val builtin: Boolean get() = descRes != null

    /** An added single weight font: the weights can be made with the button. */
    val canMakeWeights: Boolean get() = !builtin && !isSystem && !variable && !multiFile

    /** The named weights (100, 200, ... 900) this font can show. */
    val weightSteps: List<Int>
        get() =
            when {
                resByWeight != null -> resByWeight.keys.sorted()
                fileByWeight != null -> fileByWeight.keys.sorted()
                variable -> (kotlin.math.ceil(wMin / 100f).toInt()..kotlin.math.floor(wMax / 100f).toInt()).map { it * 100 }
                else -> (1..9).map { it * 100 }
            }
}

private fun weightMap(vararg ids: Int): Map<Int, Int> = ids.withIndex().associate { (i, id) -> (i + 1) * 100 to id }

internal val SystemFont =
    FontDef(FontIds.System, "System default", null, null, 100f, 900f, isSystem = true, descRes = R.string.fonts_desc_system)

private val BuiltinFonts: List<FontDef> =
    listOf(
        FontDef(FontIds.Pinyon, "Pinyon Script", null, null, 100f, 900f, descRes = R.string.fonts_desc_pinyon, resByWeight = weightMap(R.font.fnt_pinyon_script_100, R.font.fnt_pinyon_script_200, R.font.fnt_pinyon_script_300, R.font.fnt_pinyon_script_400, R.font.fnt_pinyon_script_500, R.font.fnt_pinyon_script_600, R.font.fnt_pinyon_script_700, R.font.fnt_pinyon_script_800, R.font.fnt_pinyon_script_900)),
        FontDef(FontIds.Garamond, "EB Garamond", null, null, 100f, 900f, descRes = R.string.fonts_desc_garamond, resByWeight = weightMap(R.font.fnt_eb_garamond_100, R.font.fnt_eb_garamond_200, R.font.fnt_eb_garamond_300, R.font.fnt_eb_garamond_400, R.font.fnt_eb_garamond_500, R.font.fnt_eb_garamond_600, R.font.fnt_eb_garamond_700, R.font.fnt_eb_garamond_800, R.font.fnt_eb_garamond_900)),
        FontDef(FontIds.Montserrat, "Montserrat", null, null, 100f, 900f, descRes = R.string.fonts_desc_montserrat, resByWeight = weightMap(R.font.fnt_montserrat_100, R.font.fnt_montserrat_200, R.font.fnt_montserrat_300, R.font.fnt_montserrat_400, R.font.fnt_montserrat_500, R.font.fnt_montserrat_600, R.font.fnt_montserrat_700, R.font.fnt_montserrat_800, R.font.fnt_montserrat_900)),
        FontDef(FontIds.Mono, "JetBrains Mono", null, null, 100f, 900f, descRes = R.string.fonts_desc_mono, resByWeight = weightMap(R.font.fnt_jetbrains_mono_100, R.font.fnt_jetbrains_mono_200, R.font.fnt_jetbrains_mono_300, R.font.fnt_jetbrains_mono_400, R.font.fnt_jetbrains_mono_500, R.font.fnt_jetbrains_mono_600, R.font.fnt_jetbrains_mono_700, R.font.fnt_jetbrains_mono_800, R.font.fnt_jetbrains_mono_900)),
        SystemFont,
    )

/** Built-in fonts followed by the fonts the user added. The system font is last of the built-ins. */
internal fun allFonts(
    context: Context,
    user: List<UserFont>,
): List<FontDef> {
    val dir = UserFonts.dir(context)
    val added =
        user.mapNotNull {
            val file = File(dir, it.file)
            val baked = it.baked.associateWith { w -> File(dir, "${it.id}-w$w.ttf") }.filterValues { f -> f.exists() }
            if (!file.exists()) {
                null
            } else if (baked.size == it.baked.size && baked.isNotEmpty()) {
                FontDef(it.id, it.name, null, file, 100f, 900f, fileByWeight = baked)
            } else {
                FontDef(it.id, it.name, null, file, it.wMin, it.wMax, synth = it.synth)
            }
        }
    return BuiltinFonts.dropLast(1) + added + SystemFont
}

internal data class RoleCfg(
    val fontId: String,
    val weight: Float,
    val size: Float,
)

/** Everything the add-on needs, read from the saved settings. [roles] values are in percent for size. */
internal data class FontsSnapshot(
    val active: Boolean,
    val sizeAll: Float,
    val roles: Map<FontRole, RoleCfg>,
    val user: List<UserFont>,
    val looks: Map<FontRole, TextLook>,
)

/** The ready text style parts of one role. [scale] = size of all text x size of the role. */
internal class RoleStyle(
    val family: FontFamily,
    val weight: FontWeight,
    val synthesis: FontSynthesis,
    val scale: Float,
    val script: Boolean,
    /** Colour, opacity and shadow; only the audio roles have it. Used by the Music tab only. */
    val look: TextLook? = null,
    /** The picked font, for text that needs another weight of it. */
    val def: FontDef? = null,
)

/** Last snapshot in this app process, so the app does not wait again when the theme is rebuilt. */
internal object FontsRuntime {
    var last: FontsSnapshot? = null
}

/** Role styles for the Songs list rows (read in SongsStyle). Null while the add-on is off. */
internal val LocalFontRoles = staticCompositionLocalOf<Map<FontRole, RoleStyle>?> { null }

internal fun fontsSnapshotFlow(
    prefs: PreferencesManager,
    manager: AddonManager,
): Flow<FontsSnapshot> {
    fun fontOf(r: FontRole) = prefs.getString(FontsKeys.font(r), r.defFont)

    fun weightOf(r: FontRole) = prefs.getFloat(FontsKeys.weight(r), r.defWeight)

    val roleFlows =
        FontRole.entries.map { r ->
            // Song duration used the Details font before it had its own, so it follows Details until changed.
            val font =
                if (r == FontRole.SongDuration) {
                    combine(prefs.getString(FontsKeys.font(r), ""), fontOf(FontRole.Small)) { own, details -> own.ifEmpty { details } }
                } else if (r == FontRole.AlbumTitle || r == FontRole.AlbumInfo) {
                    combine(prefs.getString(FontsKeys.font(r), ""), fontOf(FontRole.Body)) { own, body -> own.ifEmpty { body } }
                } else if (r == FontRole.Lyrics) {
                    combine(prefs.getString(FontsKeys.font(r), ""), fontOf(FontRole.Head)) { own, head -> own.ifEmpty { head } }
                } else {
                    fontOf(r)
                }
            val weight =
                if (r == FontRole.SongDuration) {
                    combine(prefs.getFloat(FontsKeys.weight(r), -1f), weightOf(FontRole.Small)) { own, details -> if (own < 0f) details else own }
                } else if (r == FontRole.AlbumInfo) {
                    // Follows the album page's "Line weight" slider until a weight is picked here.
                    val slider = AlbumPageOpt.InfoWeight
                    combine(prefs.getFloat(FontsKeys.weight(r), -1f), prefs.getFloat(slider.key, slider.default)) { own, line ->
                        if (own < 0f) line else own
                    }
                } else {
                    weightOf(r)
                }
            combine(font, weight, prefs.getFloat(FontsKeys.size(r), 100f)) { f, w, size -> RoleCfg(f, w, size) }
        }
    val roles = combine(roleFlows) { arr -> FontRole.entries.zip(arr.toList()).toMap() }
    return combine(
        manager.isActive(FontsAddon),
        prefs.getFloat(FontsKeys.sizeAll, 100f),
        roles,
        UserFonts.flow(prefs),
        looksFlow(prefs),
    ) { active, sizeAll, r, user, looks -> FontsSnapshot(active, sizeAll, r, user, looks) }
}

/** The font family for [def] at [weight]. A variable font gets exactly this weight (smooth). */
@OptIn(ExperimentalTextApi::class)
internal fun familyOf(
    def: FontDef,
    weight: Int,
): FontFamily {
    if (def.isSystem) return FontFamily.Default
    // One real file per weight: the family holds all of them and the text style picks one.
    def.resByWeight?.let { map -> return FontFamily(map.entries.sortedBy { it.key }.map { Font(it.value, FontWeight(it.key)) }) }
    def.fileByWeight?.let { map -> return FontFamily(map.entries.sortedBy { it.key }.map { Font(file = it.value, weight = FontWeight(it.key)) }) }
    val settings =
        if (def.variable) {
            val w = weight.coerceIn(def.wMin.roundToInt(), def.wMax.roundToInt())
            FontVariation.Settings(FontVariation.weight(w))
        } else {
            FontVariation.Settings()
        }
    val fontWeight = if (def.variable) FontWeight(weight.coerceIn(def.wMin.roundToInt(), def.wMax.roundToInt())) else FontWeight.Normal
    val font =
        if (def.resId != null) {
            Font(resId = def.resId, weight = fontWeight, style = FontStyle.Normal, variationSettings = settings)
        } else {
            Font(file = requireNotNull(def.file), weight = fontWeight, style = FontStyle.Normal, variationSettings = settings)
        }
    return FontFamily(font)
}

/** The weight to ask [def] for when [w] is wanted, and whether the system may fake it. */
internal fun weightFor(
    def: FontDef,
    w: Int,
): Pair<FontWeight, FontSynthesis> =
    when {
        def.isSystem -> FontWeight(w.coerceIn(1, 1000)) to FontSynthesis.All
        // The nearest weight that has its own file: exact match, no fake bold.
        def.multiFile -> FontWeight(def.weightSteps.minByOrNull { kotlin.math.abs(it - w) } ?: 400) to FontSynthesis.None
        // A real weight from the font: no fake bold on top of it.
        def.variable -> FontWeight(w.coerceIn(def.wMin.roundToInt(), def.wMax.roundToInt())) to FontSynthesis.None
        // One weight only: from 600 the system makes it bold (a jump, not smooth).
        else -> FontWeight(w.coerceIn(1, 1000)) to if (w >= 600) FontSynthesis.Weight else FontSynthesis.None
    }

/** Picks the font of every role (falls back to the role default, then the system font). */
internal fun buildRoleStyles(
    context: Context,
    s: FontsSnapshot,
): Map<FontRole, RoleStyle> {
    val fonts = allFonts(context, s.user).associateBy { it.id }
    return FontRole.entries.associateWith { role ->
        val cfg = s.roles.getValue(role)
        val def = fonts[cfg.fontId] ?: fonts[role.defFont] ?: SystemFont
        val w = cfg.weight.roundToInt()
        val (weight, synthesis) = weightFor(def, w)
        RoleStyle(
            family = familyOf(def, w),
            weight = weight,
            synthesis = synthesis,
            scale = (s.sizeAll / 100f) * (cfg.size / 100f),
            script = def.id == FontIds.Pinyon,
            look = s.looks[role],
            def = def,
        )
    }
}

internal fun TextStyle.withRole(r: RoleStyle): TextStyle =
    copy(
        fontFamily = r.family,
        fontWeight = r.weight,
        fontSynthesis = r.synthesis,
        fontSize = if (fontSize.isSpecified) fontSize * r.scale else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * r.scale else lineHeight,
        // The script font joins its letters, so it is never spaced out.
        letterSpacing = if (r.script) 0.sp else letterSpacing,
    )

/** Material text styles covered by each role. */
internal fun Typography.withFonts(r: Map<FontRole, RoleStyle>): Typography {
    val page = r.getValue(FontRole.Page)
    val head = r.getValue(FontRole.Head)
    val title = r.getValue(FontRole.Title)
    val body = r.getValue(FontRole.Body)
    val small = r.getValue(FontRole.Small)
    val label = r.getValue(FontRole.Label)
    return copy(
        displayLarge = displayLarge.withRole(page),
        displayMedium = displayMedium.withRole(page),
        displaySmall = displaySmall.withRole(page),
        headlineLarge = headlineLarge.withRole(page),
        headlineMedium = headlineMedium.withRole(head),
        headlineSmall = headlineSmall.withRole(head),
        titleLarge = titleLarge.withRole(head),
        titleMedium = titleMedium.withRole(title),
        titleSmall = titleSmall.withRole(title),
        bodyLarge = bodyLarge.withRole(body),
        bodyMedium = bodyMedium.withRole(body),
        bodySmall = bodySmall.withRole(small),
        labelLarge = labelLarge.withRole(label),
        labelMedium = labelMedium.withRole(label),
        labelSmall = labelSmall.withRole(label),
    )
}

/**
 * Hook in the app theme. While the Fonts add-on is on, the text styles of the theme use the
 * chosen fonts. There is a single place for [content], so switching the add-on does not rebuild it.
 */
@Composable
fun ProvideFonts(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = koinInject<PreferencesManager>()
    val manager = rememberAddonManager()
    val flow = remember(prefs, manager) { fontsSnapshotFlow(prefs, manager) }
    val snapshot by flow.collectAsStateWithLifecycle(initialValue = FontsRuntime.last)
    val snap = snapshot
    if (snap == null) {
        // Only for the first moments of the first start: the saved fonts are being read.
        Box(Modifier.fillMaxSize())
    } else {
        FontsRuntime.last = snap
        val roles = remember(snap) { if (snap.active) buildRoleStyles(context, snap) else null }
        val base = MaterialTheme.typography
        val typography = remember(base, roles) { roles?.let { base.withFonts(it) } ?: base }
        MaterialTheme(typography = typography) {
            CompositionLocalProvider(LocalFontRoles provides roles) {
                content()
            }
        }
    }
}
