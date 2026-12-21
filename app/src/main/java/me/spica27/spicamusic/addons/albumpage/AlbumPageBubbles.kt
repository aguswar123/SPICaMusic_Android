package me.spica27.spicamusic.addons.albumpage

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Album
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
 * The info bubbles of the new album page: number of songs, total minutes and the year.
 * [onCover] puts them on the bottom edge of the cover, right above the album name, without
 * moving the name (they are drawn over the item above and take no space in the list).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlbumPageBubbles(
    album: Album,
    songs: List<Song>,
    values: Map<AlbumPageOpt, Float>,
    onCover: Boolean,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources
    val texts =
        remember(album.year, songs, resources) {
            val count = if (songs.isNotEmpty()) songs.size else album.numberOfSongs
            val totalMs = songs.sumOf { it.duration }
            val minutes = (totalMs / 60_000.0).roundToInt().coerceAtLeast(if (songs.isEmpty()) 0 else 1)
            buildList {
                if (count > 0) add(resources.getQuantityString(R.plurals.album_page_bubble_songs, count, count))
                if (minutes > 0) add(resources.getQuantityString(R.plurals.album_page_bubble_minutes, minutes, minutes))
                if (album.year > 0) add(album.year.toString())
            }
        }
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
    val fg = MaterialTheme.colorScheme.onBackground
    val container = if (onCover) Color.Black.copy(alpha = 0.38f) else fg.copy(alpha = 0.08f)
    val line = if (onCover) Color.White.copy(alpha = 0.3f) else fg.copy(alpha = 0.16f)
    val textColor = if (onCover) Color.White else fg

    val row: @Composable () -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, align),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            texts.forEach { text ->
                Box(
                    modifier =
                        Modifier
                            .height(height.dp)
                            .clip(shape)
                            .background(container)
                            .border(BorderStroke(1.dp, line), shape)
                            .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        fontSize = textSize.sp,
                        fontWeight = FontWeight(weight),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    if (onCover) {
        // Takes no height in the list and sits 10dp above the top of the next item (the title).
        Box(
            modifier =
                modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, 0) {
                        placeable.place(0, -placeable.height - 10.dp.roundToPx())
                    }
                },
        ) { row() }
    } else {
        Box(modifier) { row() }
    }
}
