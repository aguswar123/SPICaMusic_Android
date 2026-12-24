package me.spica27.spicamusic.addons.artistpage

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.fonts.RoleStyle
import me.spica27.spicamusic.addons.fonts.familyOf
import me.spica27.spicamusic.addons.fonts.weightFor
import me.spica27.spicamusic.addons.icons.IconsState
import me.spica27.spicamusic.common.entity.QualityType
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.common.entity.getQualityType
import kotlin.math.roundToInt

/** The audio quality tags of the song lists. [iconId] is the custom icon's stored name. */
internal enum class AudioTag(
    val iconId: String,
    @StringRes val label: Int,
    val placeholder: ImageVector,
) {
    HiRes("audio.hires", R.string.audio_logo_hires, Icons.Rounded.HighQuality),
    Lossless("audio.lossless", R.string.audio_logo_lossless, Icons.Filled.GraphicEq),
    Atmos("audio.atmos", R.string.audio_logo_atmos, Icons.Rounded.SurroundSound),
}

/** One tag per song; null for lossy files and Dolby without Atmos. */
internal fun audioTagOf(song: Song): AudioTag? =
    when (song.getQualityType()) {
        QualityType.DOLBY_LOSSLESS -> AudioTag.Atmos
        QualityType.CD_QUALITY_LOSSLESS,
        QualityType.HI_RES_LOSSLESS,
        QualityType.HI_RES_STUDIO_MASTER,
        QualityType.FLAC_SURROUND,
        -> if (song.digit >= 24 && song.sampleRate >= 48_000) AudioTag.HiRes else AudioTag.Lossless
        else -> null
    }

/** A logo (symbol only) and the tag's name, in the style of the text it follows. */
@Composable
internal fun ArtistAudioTag(
    tag: AudioTag,
    textStyle: TextStyle,
    font: RoleStyle?,
    color: Color,
) {
    IconsState.start(LocalContext.current)
    val scale = rememberAudioIconSize() / 100f
    val dolbyWeight = rememberDolbyWeight()
    val fontSize = if (textStyle.fontSize.isSpecified) textStyle.fontSize else 14.sp
    // 100 % is about the height of the capital letters.
    val height = with(LocalDensity.current) { fontSize.toDp() } * 0.75f * scale
    // Moves only the logo, to line it up with fonts that sit high or low.
    val offset = rememberLogoOffset()
    val nudge = Modifier.graphicsLayer { translationY = offset.dp.toPx() }
    val custom = if (IconsState.active) IconsState.bitmaps[tag.iconId] else null
    if (custom != null) {
        Image(
            bitmap = custom,
            contentDescription = null,
            modifier = nudge.height(height).width(height * (custom.width.toFloat() / custom.height)),
            contentScale = ContentScale.Fit,
            colorFilter = if (IconsState.tint) ColorFilter.tint(color) else null,
        )
    } else {
        // Material icons carry their own margin, so they are drawn a bit larger.
        Icon(tag.placeholder, contentDescription = null, modifier = nudge.size(height * 1.3f), tint = color)
    }
    Spacer(Modifier.width(5.dp))

    val label = stringResource(tag.label)
    // Only the word "Dolby" takes its own weight.
    val dolby =
        remember(font, dolbyWeight) {
            if (dolbyWeight <= 0f) {
                null
            } else {
                val weight = dolbyWeight.roundToInt()
                val def = font?.def
                if (def == null) {
                    SpanStyle(fontWeight = FontWeight(weight), fontSynthesis = FontSynthesis.All)
                } else {
                    val (fontWeight, synthesis) = weightFor(def, weight)
                    SpanStyle(fontFamily = familyOf(def, weight), fontWeight = fontWeight, fontSynthesis = synthesis)
                }
            }
        }
    val text =
        buildAnnotatedString {
            if (tag == AudioTag.Atmos && dolby != null && label.startsWith("Dolby")) {
                withStyle(dolby) { append("Dolby") }
                append(label.removePrefix("Dolby"))
            } else {
                append(label)
            }
        }
    Text(text = text, style = textStyle, color = color, maxLines = 1)
}
