package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.addons.colordodge.colorDodgeBlend
import me.spica27.spicamusic.addons.colordodge.rememberColorDodgeBubbleText
import me.spica27.spicamusic.common.entity.Song
import kotlin.math.roundToInt

/** Where the info bubbles sit (the "Bubble position" setting). */
internal enum class AlbumBubblePos { OnCover, AboveButtons, BelowButtons }

internal fun bubblePosOf(values: Map<AlbumPageOpt, Float>): AlbumBubblePos =
    when (values.getValue(AlbumPageOpt.BubblePos).roundToInt()) {
        0 -> AlbumBubblePos.OnCover
        1 -> AlbumBubblePos.AboveButtons
        else -> AlbumBubblePos.BelowButtons
    }

/**
 * The bubbles of the new album page: the genres of the album. None when no song has a genre tag.
 * [onCover] only changes the look (dark glass with white text, readable on any cover). The screen
 * places them at the bottom of the cover room, right above the album name, without moving the name.
 * With a [backdrop] they are liquid glass (the "Bubble style" setting), without one they are flat.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlbumPageBubbles(
    songs: List<Song>,
    values: Map<AlbumPageOpt, Float>,
    onCover: Boolean,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    val maxGenres = values.getValue(AlbumPageOpt.GenreMax).roundToInt()
    val texts = remember(songs, maxGenres) { albumGenres(songs, maxGenres) }
    if (texts.isEmpty()) return

    val height = values.getValue(AlbumPageOpt.BubbleHeight)
    val textSize = values.getValue(AlbumPageOpt.BubbleText)
    val corner = values.getValue(AlbumPageOpt.BubbleCorner)
    val weight = values.getValue(AlbumPageOpt.BubbleWeight).roundToInt().coerceIn(1, 1000)
    val shape = remember(corner) { RoundedRectangle(corner.dp, RoundedCornerStyle.Continuous) }
    val align =
        when (values.getValue(AlbumPageOpt.BubbleAlign).roundToInt()) {
            0 -> Alignment.Start
            2 -> Alignment.End
            else -> Alignment.CenterHorizontally
        }
    val fg = LocalPageTextPalette.current?.third ?: MaterialTheme.colorScheme.onBackground
    val container = if (onCover) Color.Black.copy(alpha = 0.38f) else fg.copy(alpha = 0.08f)
    val line = if (onCover) Color.White.copy(alpha = 0.3f) else fg.copy(alpha = 0.16f)
    // Glass text follows the glass tint: dark on light glass, white on dark glass.
    val dodge = rememberColorDodgeBubbleText()
    val palette = LocalPageTextPalette.current
    val textColor =
        when {
            palette != null -> palette.third
            dodge != null && dodge.blend in LIGHTENING -> Color.White
            backdrop != null -> if (isDarkGlassTint(values.getValue(AlbumPageOpt.BubbleTintMode).roundToInt())) Color.White else Color(0xFF1C1C1C)
            onCover -> Color.White
            else -> fg
        }
    val look =
        if (backdrop != null) {
            Modifier.albumGlass(backdrop, bubbleGlassSpec(values))
        } else {
            Modifier
                .background(container, shape)
                .border(BorderStroke(1.dp, line), shape)
        }

    // The bubble size comes from its own sliders. Its width is the label at a fixed text size
    // plus the side space, so the "Bubble text size" and weight sliders never resize it.
    val side = values.getValue(AlbumPageOpt.BubbleSide)
    val gap = values.getValue(AlbumPageOpt.BubbleGap).dp
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val sizingStyle = LocalTextStyle.current.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val widths =
        texts.map { text ->
            val px = measurer.measure(text, sizingStyle, softWrap = false, maxLines = 1).size.width
            // A negative side space makes the bubble narrower than its label.
            (with(density) { px.toDp() } + (side * 2f).dp).coerceAtLeast(1.dp)
        }

    val row: @Composable () -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(gap, align),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            texts.forEachIndexed { index, text ->
                Box(
                    modifier = Modifier.width(widths[index]).height(height.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // The glass is its own layer, so large text can spill over it without being cut.
                    Box(Modifier.matchParentSize().then(look))
                    Text(
                        text = text,
                        modifier =
                            Modifier
                                .wrapContentSize(unbounded = true)
                                .then(
                                    if (dodge != null) {
                                        Modifier.colorDodgeBlend(dodge.blend.mode, dodge.opacity)
                                    } else {
                                        Modifier
                                    },
                                ),
                        fontSize = textSize.sp,
                        fontWeight = FontWeight(weight),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
    }

    Box(modifier) { row() }
}
