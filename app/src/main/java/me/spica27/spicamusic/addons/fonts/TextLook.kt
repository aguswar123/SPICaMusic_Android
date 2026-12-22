package me.spica27.spicamusic.addons.fonts

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import me.spica27.spicamusic.core.preferences.PreferencesManager

/** Colour choices of the audio texts. The order is the stored value. */
internal object LookColour {
    const val Current = 0
    const val SameAsTitle = 1
    const val Accent = 2
    const val Custom = 3
}

/** The text roles that have colour, opacity and shadow settings. */
internal val AudioRoles = listOf(FontRole.SongTitle, FontRole.SongArtist, FontRole.SongDuration)

internal enum class LookOpt(
    val id: String,
    val default: Float,
) {
    Colour("colour", LookColour.SameAsTitle.toFloat()),
    Hue("hue", 34f),
    Saturation("saturation", 47f),
    Brightness("brightness", 100f),
    Opacity("opacity", 100f),
    Shadow("shadow", 60f),
    Blur("blur", 4f),
    Distance("distance", 1f),
    ;

    fun key(r: FontRole) = stringPreferencesKey("fonts_${r.id}_$id")

    /** The title keeps its own colour by default; "Same as title" makes no sense for it. */
    fun defaultFor(r: FontRole): Float = if (this == Colour && r == FontRole.SongTitle) LookColour.Current.toFloat() else default
}

internal data class TextLook(
    val values: Map<LookOpt, Float>,
) {
    fun value(o: LookOpt): Float = values.getValue(o)

    val colour: Int get() = value(LookOpt.Colour).toInt()

    val custom: Color
        get() = Color.hsv(value(LookOpt.Hue).coerceIn(0f, 360f), value(LookOpt.Saturation) / 100f, value(LookOpt.Brightness) / 100f)
}

internal fun looksFlow(prefs: PreferencesManager): Flow<Map<FontRole, TextLook>> {
    val roles =
        AudioRoles.map { r ->
            combine(LookOpt.entries.map { prefs.getFloat(it.key(r), it.defaultFor(r)) }) { v ->
                TextLook(LookOpt.entries.zip(v.toList()).toMap())
            }
        }
    return combine(roles) { AudioRoles.zip(it.toList()).toMap() }
}

/**
 * The colour of one audio text. [current] is the colour it has without these settings, [base] is the
 * current colour of the title next to it. With the Fonts add-on off, [current] is returned.
 */
internal fun RoleStyle?.textColor(
    title: RoleStyle?,
    current: Color,
    base: Color,
    accent: Color,
): Color {
    val look = this?.look ?: return current
    val opacity = look.value(LookOpt.Opacity) / 100f
    val picked =
        when (look.colour) {
            LookColour.SameAsTitle -> {
                val t = title?.look
                when (t?.colour) {
                    LookColour.Accent -> accent
                    LookColour.Custom -> t.custom
                    else -> base
                }
            }
            LookColour.Accent -> accent
            LookColour.Custom -> look.custom
            else -> return current.copy(alpha = current.alpha * opacity)
        }
    return picked.copy(alpha = opacity)
}

/** A light version of the theme colour, readable on the blurred cards. */
internal fun cardAccent(primary: Color): Color = lerp(primary, Color.White, 0.5f)

/** A plain text shadow (not a background blur). Null = none. */
@Composable
internal fun RoleStyle?.textShadow(): Shadow? {
    val look = this?.look ?: return null
    val strength = look.value(LookOpt.Shadow) / 100f
    if (strength <= 0f) return null
    return with(LocalDensity.current) {
        Shadow(
            color = Color.Black.copy(alpha = strength),
            offset = Offset(0f, look.value(LookOpt.Distance).dp.toPx()),
            blurRadius = look.value(LookOpt.Blur).dp.toPx().coerceAtLeast(0.1f),
        )
    }
}
