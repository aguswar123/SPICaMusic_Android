package me.spica27.spicamusic.addons.library

import me.spica27.spicamusic.addons.fonts.cardAccent
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.fonts.textColor
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.core.preferences.PreferencesManager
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
    Corner("corner", R.string.artists_opt_corner, 0f, 60f, 28f, 1f, "dp"),
    Outline("outline", R.string.artists_opt_outline, 0f, 4f, 0f, 0.5f, "dp"),
    OutlineAlpha("outline_alpha", R.string.albums_opt_outline_alpha, 0f, 100f, 100f, 5f, "%"),
    TextPadH("text_pad_h", R.string.albums_opt_text_pad_h, 0f, 24f, 10f, 1f, "dp"),
    TextPadV("text_pad_v", R.string.albums_blur_opt_text_pad_v, 0f, 24f, 10f, 1f, "dp"),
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
    val fontRoles = LocalFontRoles.current
    return remember(active, v, fontRoles) {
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
                align = v.getValue(ArtistOpt.Align).toInt(),
                outside = v.getValue(ArtistOpt.Outside) >= 0.5f,
                progressive = v.getValue(ArtistOpt.Progressive) >= 0.5f,
                blur = v.getValue(ArtistOpt.Blur),
                tint = v.getValue(ArtistOpt.Tint) / 100f,
                line = v.getValue(ArtistOpt.LineWeight).dp,
                lineAlpha = v.getValue(ArtistOpt.LineAlpha) / 100f,
                artist = true,
                titleFont = fontRoles?.get(FontRole.SongTitle),
                artistFont = fontRoles?.get(FontRole.SongArtist),
            )
        }
    }
}

/** One artist cell of the styled grid. The grid decides its place and width. */
@Composable
internal fun ArtistsStyledCard(
    artist: Artist,
    style: AlbumsStyle,
    onClick: () -> Unit,
    modifier: Modifier,
    corner: (() -> Float)? = null,
) {
    // The Corner setting is the corner at 3 per row; a smaller card gets a proportionally smaller
    // corner. [corner] is the moving corner (dp) while the grid count changes.
    val shape = RoundedRectangle(style.corner * ArtistCornerRef / style.columns, RoundedCornerStyle.Continuous)
    val scale = albumsCardMetrics(style).textScale
    val textAlign =
        when (style.align) {
            1 -> TextAlign.Center
            2 -> TextAlign.Right
            else -> TextAlign.Left
        }
    // One line only: "Artist name · 40 songs", each part with its own font. A long name hides the count.
    val name = artist.displayName()
    val count = stringResource(R.string.songs_count_format, artist.songCount)
    val base = MaterialTheme.typography.bodyMedium
    val accent = cardAccent(MaterialTheme.colorScheme.primary)
    val nameStyle =
        base
            .scaledToSp(style.titleSize * scale * (style.titleFont?.scale ?: 1f))
            .withSongFont(style.titleFont, FontWeight.Normal)
            .copy(
                color = style.titleFont.textColor(null, Color.White, Color.White, accent),
                shadow = style.titleFont.textShadow(),
            )
    val countStyle =
        base
            .scaledToSp(style.titleSize * scale * (style.artistFont?.scale ?: 1f))
            .withSongFont(style.artistFont, FontWeight.Normal)
            .copy(
                color = style.artistFont.textColor(style.titleFont, Color.White, Color.White, accent),
                shadow = style.artistFont.textShadow(),
            )
    val line =
        buildAnnotatedString {
            withStyle(nameStyle.toSpanStyle()) { append(name) }
            withStyle(countStyle.toSpanStyle()) { append(" · $count") }
        }
    // The line is as tall as the bigger of the two parts.
    val lineStyle = if (countStyle.fontSize.value > nameStyle.fontSize.value) countStyle else nameStyle
    AlbumsBlurCard(artist.artwork(), style, shape, corner, onClick, modifier) {
        Text(
            text = line,
            // Colour and shadow come from the two parts.
            style = lineStyle.copy(shadow = null),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth().padding(horizontal = style.textPadH),
        )
    }
}
