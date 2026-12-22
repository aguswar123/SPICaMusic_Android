package me.spica27.spicamusic.addons.library

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.artistDisplay
import me.spica27.spicamusic.ui.widget.clickHighlight
import org.koin.compose.koinInject

/**
 * Every number of the Album grid of the Music tab. Defaults are the original look.
 * Stored as floats, key `albums_view_<id>`. [slider] false = shown as chips instead.
 */
internal enum class AlbumOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float,
    val unit: String,
    val slider: Boolean = true,
) {
    Columns("columns", R.string.albums_opt_columns, 2f, 3f, 2f, 1f, "", slider = false),
    TextTop("text_top", R.string.albums_opt_text_pos, 0f, 1f, 0f, 1f, "", slider = false),
    Align("align", R.string.albums_blur_opt_align, 0f, 2f, 0f, 1f, "", slider = false),
    Outside("outside", R.string.albums_blur_opt_position, 0f, 1f, 0f, 1f, "", slider = false),
    Progressive("progressive", R.string.albums_blur_opt_background, 0f, 1f, 0f, 1f, "", slider = false),
    Blur("blur", R.string.albums_blur_opt_amount, 0f, 60f, 24f, 1f, "dp"),
    Tint("tint", R.string.albums_blur_opt_tint, 0f, 80f, 25f, 5f, "%"),
    LineWeight("line_w", R.string.albums_blur_opt_line, 0f, 4f, 1f, 0.5f, "dp"),
    LineAlpha("line_a", R.string.albums_blur_opt_line_alpha, 0f, 100f, 35f, 5f, "%"),
    Padding("padding", R.string.albums_opt_padding, 0f, 32f, 16f, 1f, "dp"),
    GapX("gap_x", R.string.albums_opt_gap_x, 0f, 32f, 12f, 1f, "dp"),
    GapY("gap_y", R.string.albums_opt_gap_y, 0f, 32f, 12f, 1f, "dp"),
    Corner("corner", R.string.albums_opt_corner, 0f, 60f, 28f, 1f, "dp"),
    Outline("outline", R.string.albums_opt_outline, 0f, 4f, 0f, 0.5f, "dp"),
    OutlineAlpha("outline_alpha", R.string.albums_opt_outline_alpha, 0f, 100f, 100f, 5f, "%"),
    TextPadH("text_pad_h", R.string.albums_opt_text_pad_h, 0f, 24f, 10f, 1f, "dp"),
    TextPadV("text_pad_v", R.string.albums_blur_opt_text_pad_v, 0f, 24f, 10f, 1f, "dp"),
    TitleSize("title_size", R.string.albums_opt_title_size, 10f, 22f, 14f, 1f, "sp"),
    ArtistSize("artist_size", R.string.albums_opt_artist_size, 8f, 18f, 12f, 1f, "sp"),
    TextGap("text_gap", R.string.albums_opt_text_gap, -12f, 16f, 2f, 1f, "dp"),
    ;

    val key = stringPreferencesKey("albums_view_$id")
}

/** Live values of all [AlbumOpt]s. */
@Composable
internal fun rememberAlbumsValues(): Map<AlbumOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    val values =
        AlbumOpt.entries.associateWith { opt ->
            val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
            flow.collectWarm("lib_" + opt.key.name, opt.default).value
        }
    DebugLog.state("albums_values", values.values.joinToString(","))
    return values
}

@Immutable
internal class AlbumsStyle(
    val columns: Int,
    val textTop: Boolean,
    val padding: Dp,
    val gapX: Dp,
    val gapY: Dp,
    val corner: Dp,
    val outline: Dp,
    val outlineAlpha: Float,
    val textPadH: Dp,
    val textPadV: Dp,
    val titleSize: Float,
    val artistSize: Float,
    val textGap: Dp,
    // Text and blur panel of the Album card. Defaults so the Artists style needs no change.
    val align: Int = 0,
    val outside: Boolean = false,
    val progressive: Boolean = false,
    val blur: Float = 24f,
    val tint: Float = 0.25f,
    val line: Dp = 1.dp,
    val lineAlpha: Float = 0.35f,
)

/** null = keep the original Album grid (Main screen UI is off or still loading). */
@Composable
internal fun rememberAlbumsStyle(): AlbumsStyle? {
    val active = rememberMainScreenUiActive() == true
    val v = rememberAlbumsValues()
    return remember(active, v) {
        if (!active) {
            null
        } else {
            AlbumsStyle(
                columns = if (v.getValue(AlbumOpt.Columns) >= 3f) 3 else 2,
                textTop = v.getValue(AlbumOpt.TextTop) >= 0.5f,
                padding = v.getValue(AlbumOpt.Padding).dp,
                gapX = v.getValue(AlbumOpt.GapX).dp,
                gapY = v.getValue(AlbumOpt.GapY).dp,
                corner = v.getValue(AlbumOpt.Corner).dp,
                outline = v.getValue(AlbumOpt.Outline).dp,
                outlineAlpha = v.getValue(AlbumOpt.OutlineAlpha) / 100f,
                textPadH = v.getValue(AlbumOpt.TextPadH).dp,
                textPadV = v.getValue(AlbumOpt.TextPadV).dp,
                titleSize = v.getValue(AlbumOpt.TitleSize),
                artistSize = v.getValue(AlbumOpt.ArtistSize),
                textGap = v.getValue(AlbumOpt.TextGap).dp,
                align = v.getValue(AlbumOpt.Align).toInt(),
                outside = v.getValue(AlbumOpt.Outside) >= 0.5f,
                progressive = v.getValue(AlbumOpt.Progressive) >= 0.5f,
                blur = v.getValue(AlbumOpt.Blur),
                tint = v.getValue(AlbumOpt.Tint) / 100f,
                line = v.getValue(AlbumOpt.LineWeight).dp,
                lineAlpha = v.getValue(AlbumOpt.LineAlpha) / 100f,
            )
        }
    }
}

/** One album cell of the styled grid. The grid decides its place and width. */
@Composable
internal fun AlbumsStyledCard(
    album: Album,
    style: AlbumsStyle,
    onClick: () -> Unit,
    modifier: Modifier,
    corner: (() -> Float)? = null,
) {
    // Same smooth corners as the Songs cover. The outline is drawn last, on top, so it
    // never changes the cover size. The Corner setting is the corner at 2 per row; a smaller
    // card gets a proportionally smaller corner, so every count has the same shape.
    // [corner] is the moving corner (dp) while the grid count changes.
    val shape = RoundedRectangle(style.corner * AlbumCornerRef / style.columns, RoundedCornerStyle.Continuous)
    val haze = rememberHazeState()
    // Inside: a square card. Outside: the square cover plus the panel, so the card is taller.
    val sized = if (style.outside) modifier else modifier.aspectRatio(1f)
    Box(
        modifier = sized.cardClip(shape, corner).clickHighlight(onClick = onClick),
    ) {
        if (style.outside) {
            Column(Modifier.fillMaxWidth()) {
                if (style.textTop) AlbumsMirrorPanel(album, style, haze)
                AudioCover(
                    artwork = album.artwork(),
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    thumb = ThumbGroup.Album,
                )
                if (!style.textTop) AlbumsMirrorPanel(album, style, haze)
            }
        } else {
            AudioCover(
                artwork = album.artwork(),
                modifier = Modifier.fillMaxSize().hazeSource(haze),
                thumb = ThumbGroup.Album,
            )
            AlbumsBlurPanel(
                haze = haze,
                style = style,
                modifier = Modifier.align(if (style.textTop) Alignment.TopStart else Alignment.BottomStart).fillMaxWidth(),
            ) {
                AlbumsCardText(album, style)
            }
        }
        // 0.dp would still draw a hairline, so skip the border completely.
        if (style.outline > 0.dp) {
            Box(Modifier.matchParentSize().border(style.outline, Color.White.copy(alpha = style.outlineAlpha), shape))
        }
    }
}

/** Outside mode: the cover flipped upside down, blurred, with the text on it. */
@Composable
private fun AlbumsMirrorPanel(
    album: Album,
    style: AlbumsStyle,
    haze: HazeState,
) {
    // A flipped panel above the cover starts from the cover's top edge, below from its bottom edge.
    val anchor = if (style.textTop) Alignment.Bottom else Alignment.Top
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().clipToBounds().hazeSource(haze)) {
            AudioCover(
                artwork = album.artwork(),
                modifier =
                    Modifier
                        .align(if (style.textTop) Alignment.BottomStart else Alignment.TopStart)
                        .fillMaxWidth()
                        .wrapContentHeight(align = anchor, unbounded = true)
                        .aspectRatio(1f)
                        .graphicsLayer { scaleY = -1f },
                thumb = ThumbGroup.Album,
            )
        }
        AlbumsBlurPanel(haze = haze, style = style, modifier = Modifier.fillMaxWidth()) {
            AlbumsCardText(album, style)
        }
    }
}

@Composable
private fun AlbumsCardText(
    album: Album,
    style: AlbumsStyle,
) {
    val scale = albumsCardMetrics(style).textScale
    val textAlign =
        when (style.align) {
            1 -> TextAlign.Center
            2 -> TextAlign.Right
            else -> TextAlign.Left
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = style.textPadH),
    ) {
        val songs = stringResource(R.string.songs_count_format, album.numberOfSongs)
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium.scaledToSp(style.titleSize * scale),
            fontWeight = FontWeight.Normal,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "${album.artistDisplay()} · $songs",
            style = MaterialTheme.typography.bodySmall.scaledToSp(style.artistSize * scale),
            color = Color.White.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            // Gap can be negative, so it is placed by hand (padding can't be negative).
            modifier = Modifier.fillMaxWidth().gapAbove(style.textGap * scale),
        )
    }
}

internal fun TextStyle.scaledToSp(sizeSp: Float): TextStyle =
    if (fontSize.isSpecified && lineHeight.isSpecified && fontSize.value > 0f) {
        copy(fontSize = sizeSp.sp, lineHeight = (lineHeight.value * sizeSp / fontSize.value).sp)
    } else {
        copy(fontSize = sizeSp.sp)
    }

private fun Modifier.gapAbove(gap: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val g = gap.roundToPx()
        layout(placeable.width, (placeable.height + g).coerceAtLeast(0)) {
            placeable.placeRelative(0, g)
        }
    }
