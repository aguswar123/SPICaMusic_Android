package me.spica27.spicamusic.addons.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.R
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
    Columns("columns", R.string.artists_opt_columns, 2f, 3f, 3f, 1f, "", slider = false),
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

/** null = keep the original Artist list. Everything but the count per row is the Album view's. */
@Composable
internal fun rememberArtistsStyle(): AlbumsStyle? {
    val albums = rememberAlbumsStyle()
    val columns = if (rememberArtistsValues().getValue(ArtistOpt.Columns) >= 3f) 3 else 2
    return remember(albums, columns) { albums?.copy(columns = columns, artist = true) }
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
    val radius = style.corner * AlbumCornerRef / style.columns
    val name = artist.displayName()
    val songs = stringResource(R.string.songs_count_format, artist.songCount)
    if (style.sleeve) {
        AlbumsSleeveCard(artist.artwork(), "", artist.name, songs, name, style, radius, corner, onClick, modifier)
        return
    }
    AlbumsBlurCard(artist.artwork(), style, listCornerShape(radius), corner, onClick, modifier) {
        AlbumsCardText(name, songs, style)
    }
}
