package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.addons.fonts.FontIds
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.addons.fonts.familyOf
import me.spica27.spicamusic.addons.fonts.weightFor

/**
 * This style in the typeface of a Fonts add-on row. Only the typeface is taken: size, weight and
 * colour stay as they are. With the add-on off, [appFamily] is used if it is given.
 */
@Composable
internal fun TextStyle.withRowFont(
    role: FontRole,
    appFamily: FontFamily? = null,
): TextStyle {
    val def = LocalFontRoles.current?.get(role)?.def ?: return if (appFamily == null) this else copy(fontFamily = appFamily)
    val wanted = (fontWeight ?: FontWeight.Normal).weight
    return remember(this, def, wanted) {
        // The row's own weight is not used: the font is asked for the weight this style already has.
        val (weight, synthesis) = weightFor(def, wanted)
        copy(
            fontFamily = familyOf(def, wanted),
            fontWeight = weight,
            fontSynthesis = synthesis,
            // The script font joins its letters, so it is never spaced out.
            letterSpacing = if (def.id == FontIds.Pinyon) 0.sp else letterSpacing,
        )
    }
}
