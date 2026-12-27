package me.spica27.spicamusic.addons.artistpage

import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.fonts.textColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.layout.layout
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
    look: AudioLineLook,
) {
    IconsState.start(LocalContext.current)
    val scale = look.iconSize / 100f
    val dolbyWeight = look.dolbyWeight
    val fontSize = if (textStyle.fontSize.isSpecified) textStyle.fontSize else 14.sp
    // 100 % is about the height of the capital letters.
    val height = with(LocalDensity.current) { fontSize.toDp() } * 0.75f * scale
    // Moves only the logo, to line it up with fonts that sit high or low.
    // The logo takes no height of its own, so a big one does not make the row taller.
    val nudge =
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, 0) { placeable.placeRelative(0, -placeable.height / 2) }
            }.graphicsLayer { translationY = look.logoOffset.dp.toPx() }
    val description = if (look.logoOnly) stringResource(tag.label) else null
    val custom = if (IconsState.active) IconsState.bitmaps[tag.iconId] else null
    if (custom != null) {
        Image(
            bitmap = custom,
            contentDescription = description,
            modifier = nudge.height(height).width(height * (custom.width.toFloat() / custom.height)),
            contentScale = ContentScale.Fit,
            colorFilter = if (IconsState.tint) ColorFilter.tint(color) else null,
        )
    } else {
        // Material icons carry their own margin, so they are drawn a bit larger.
        Icon(tag.placeholder, contentDescription = description, modifier = nudge.size(height * 1.3f), tint = color)
    }
    if (look.logoOnly) return
    Spacer(Modifier.width(5.dp))

    val label = stringResource(tag.label)
    // The words "Dolby" and "Atmos" each take their own weight.
    val dolby = remember(font, dolbyWeight) { wordWeight(font, dolbyWeight) }
    val atmos = remember(font, look.atmosWeight) { wordWeight(font, look.atmosWeight) }
    val text =
        buildAnnotatedString {
            if (tag == AudioTag.Atmos && (dolby != null || atmos != null) && label.startsWith("Dolby")) {
                if (dolby != null) withStyle(dolby) { append("Dolby") } else append("Dolby")
                val rest = label.removePrefix("Dolby")
                val word = rest.trimStart()
                append(rest.dropLast(word.length))
                if (atmos != null) withStyle(atmos) { append(word) } else append(word)
            } else {
                append(label)
            }
        }
    Text(text = text, style = textStyle, color = color, maxLines = 1)
}

/** The span of a word with its own weight; null when 0 (the same as the text). */
private fun wordWeight(
    font: RoleStyle?,
    value: Float,
): SpanStyle? {
    if (value <= 0f) return null
    val weight = value.roundToInt()
    val def = font?.def ?: return SpanStyle(fontWeight = FontWeight(weight), fontSynthesis = FontSynthesis.All)
    val (fontWeight, synthesis) = weightFor(def, weight)
    return SpanStyle(fontFamily = familyOf(def, weight), fontWeight = fontWeight, fontSynthesis = synthesis)
}

/** How the audio tag looks on one page. */
internal data class AudioLineLook(
    val iconSize: Float,
    val dolbyWeight: Float,
    val logoOffset: Float,
    val logoLeft: Boolean,
    val logoOnly: Boolean,
    /** Weight of the word "Atmos", 0 = the same as the text. */
    val atmosWeight: Float = 0f,
    /** The logo is drawn left of the title, so the second row has no tag. */
    val logoBeforeTitle: Boolean = false,
    /** Up/down of the listening time and of the tag, in dp. */
    val timeShift: Float = 0f,
    val tagShift: Float = 0f,
)

/** The second row of a song: "15 min listened · [logo] Lossless", in the second text row's font. */
@Composable
internal fun SongListeningLine(
    song: Song,
    listening: String,
    style: SongsStyle,
    titleColor: Color,
    look: AudioLineLook,
) {
    val colors = MaterialTheme.colorScheme
    val lineStyle = style.artistStyle(MaterialTheme.typography.bodySmall).copy(shadow = style.artistFont.textShadow())
    val lineColor = style.artistFont.textColor(style.titleFont, colors.onSurfaceVariant, titleColor, colors.primary)
    val tag = remember(song, look.logoBeforeTitle) { if (look.logoBeforeTitle) null else audioTagOf(song) }
    Row(modifier = style.artistModifier(), verticalAlignment = Alignment.CenterVertically) {
        val logo: @Composable () -> Unit = {
            if (tag != null) {
                Row(
                    modifier = Modifier.graphicsLayer { translationY = look.tagShift.dp.toPx() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtistAudioTag(tag = tag, textStyle = lineStyle, font = style.artistFont, color = lineColor, look = look)
                }
            }
        }
        val dot: @Composable () -> Unit = {
            if (tag != null) {
                // With the logo only, a plain space takes the place of the dot.
                if (look.logoOnly) {
                    Spacer(Modifier.width(8.dp))
                } else {
                    Text(text = " · ", style = lineStyle, color = lineColor, maxLines = 1)
                }
            }
        }
        // Left swaps the tag with the listening time.
        if (look.logoLeft) {
            logo()
            dot()
        }
        Text(
            text = listening,
            style = lineStyle,
            color = lineColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).graphicsLayer { translationY = look.timeShift.dp.toPx() },
        )
        if (!look.logoLeft) {
            dot()
            logo()
        }
    }
}
