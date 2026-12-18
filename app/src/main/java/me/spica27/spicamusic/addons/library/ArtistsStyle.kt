package me.spica27.spicamusic.addons.library

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.displayName
import org.koin.compose.koinInject

/**
 * Every number of the Artist grid of the Music tab (same settings as the Album grid,
 * but 3 or 4 per row and a single text line). Floats, key `artists_view_<id>`.
 */
internal enum class ArtistOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float,
    val unit: String,
    val slider: Boolean = true,
) {
    Columns("columns", R.string.artists_opt_columns, 3f, 4f, 3f, 1f, "", slider = false),
    TextTop("text_top", R.string.albums_opt_text_pos, 0f, 1f, 0f, 1f, "", slider = false),
    Padding("padding", R.string.albums_opt_padding, 0f, 32f, 16f, 1f, "dp"),
    GapX("gap_x", R.string.albums_opt_gap_x, 0f, 32f, 12f, 1f, "dp"),
    GapY("gap_y", R.string.albums_opt_gap_y, 0f, 32f, 12f, 1f, "dp"),
    Corner("corner", R.string.artists_opt_corner, 0f, 60f, 28f, 1f, "dp"),
    Outline("outline", R.string.artists_opt_outline, 0f, 4f, 0f, 0.5f, "dp"),
    OutlineAlpha("outline_alpha", R.string.albums_opt_outline_alpha, 0f, 100f, 100f, 5f, "%"),
    TextPadH("text_pad_h", R.string.albums_opt_text_pad_h, 0f, 24f, 10f, 1f, "dp"),
    TextPadV("text_pad_v", R.string.albums_opt_text_pad_v, 0f, 24f, 10f, 1f, "dp"),
    TextSize("text_size", R.string.artists_opt_text_size, 8f, 22f, 14f, 1f, "sp"),
    ;

    val key = stringPreferencesKey("artists_view_$id")
}

@Composable
internal fun rememberArtistsValues(): Map<ArtistOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    val values =
        ArtistOpt.entries.associateWith { opt ->
            val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
            flow.collectWarm("lib_" + opt.key.name, opt.default).value
        }
    DebugLog.state("artists_values", values.values.joinToString(","))
    return values
}

/** null = keep the original Artist list (Main screen UI is off or still loading). Reuses [AlbumsStyle]. */
@Composable
internal fun rememberArtistsStyle(): AlbumsStyle? {
    val active = rememberMainScreenUiActive() == true
    val v = rememberArtistsValues()
    return remember(active, v) {
        if (!active) {
            null
        } else {
            AlbumsStyle(
                columns = if (v.getValue(ArtistOpt.Columns) >= 4f) 4 else 3,
                textTop = v.getValue(ArtistOpt.TextTop) >= 0.5f,
                padding = v.getValue(ArtistOpt.Padding).dp,
                gapX = v.getValue(ArtistOpt.GapX).dp,
                gapY = v.getValue(ArtistOpt.GapY).dp,
                corner = v.getValue(ArtistOpt.Corner).dp,
                outline = v.getValue(ArtistOpt.Outline).dp,
                outlineAlpha = v.getValue(ArtistOpt.OutlineAlpha) / 100f,
                textPadH = v.getValue(ArtistOpt.TextPadH).dp,
                textPadV = v.getValue(ArtistOpt.TextPadV).dp,
                titleSize = v.getValue(ArtistOpt.TextSize),
                artistSize = v.getValue(ArtistOpt.TextSize),
                textGap = 0.dp,
            )
        }
    }
}

/** One row of the styled artist grid. The caller makes it span the grid and bleed over its padding. */
@Composable
internal fun ArtistsStyledRow(
    artists: List<Artist>,
    style: AlbumsStyle,
    onClick: (Artist) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = style.padding, end = style.padding, bottom = style.gapY),
        horizontalArrangement = Arrangement.spacedBy(style.gapX),
    ) {
        artists.forEach { artist ->
            ArtistsStyledCard(artist, style, { onClick(artist) }, Modifier.weight(1f))
        }
        repeat(style.columns - artists.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ArtistsStyledCard(
    artist: Artist,
    style: AlbumsStyle,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedRectangle(style.corner, RoundedCornerStyle.Continuous)
    val align = if (style.textTop) Alignment.TopStart else Alignment.BottomStart
    val scale = if (style.columns >= 4) 0.72f else 0.85f
    // One line only: "Artist name · 40 songs".
    val line = "${artist.displayName()} · ${stringResource(R.string.songs_count_format, artist.songCount)}"
    Box(modifier = modifier.aspectRatio(1f).clip(shape).clickHighlight(onClick = onClick)) {
        AudioCover(
            artwork = artist.artwork(),
            modifier = Modifier.fillMaxSize(),
            thumb = ThumbGroup.Artist,
        )
        Box(
            Modifier
                .align(align)
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .background(
                    Brush.verticalGradient(
                        if (style.textTop) listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent) else listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                    ),
                ),
        )
        Text(
            text = line,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = (style.titleSize * scale).sp),
            fontWeight = FontWeight.Normal,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .align(align)
                    .fillMaxWidth()
                    .padding(
                        start = style.textPadH,
                        end = style.textPadH,
                        top = if (style.textTop) style.textPadV else 0.dp,
                        bottom = if (style.textTop) 0.dp else style.textPadV,
                    ),
        )
        if (style.outline > 0.dp) {
            Box(Modifier.fillMaxSize().border(style.outline, Color.White.copy(alpha = style.outlineAlpha), shape))
        }
    }
}
