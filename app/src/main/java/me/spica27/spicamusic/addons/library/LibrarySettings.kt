package me.spica27.spicamusic.addons.library

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/**
 * Every number the Songs list of the Music tab can be tuned with. Defaults are the original look.
 * Stored as floats, key `songs_view_<id>`. */
internal enum class SongsOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float,
    val unit: String,
) {
    AlbumSize("album_size", R.string.songs_opt_album_size, 36f, 80f, 48f, 1f, "dp"),
    Outline("outline", R.string.songs_opt_outline, 0f, 4f, 0f, 0.5f, "dp"),
    OutlineAlpha("outline_alpha", R.string.songs_opt_outline_alpha, 0f, 100f, 100f, 5f, "%"),
    Corner("corner", R.string.songs_opt_corner, 0f, 50f, 12f, 1f, "dp"),
    Padding("padding", R.string.songs_opt_padding, 0f, 24f, 16f, 1f, "dp"),
    TitleSize("title_size", R.string.songs_opt_title_size, 12f, 24f, 16f, 1f, "sp"),
    ArtistSize("artist_size", R.string.songs_opt_artist_size, 10f, 20f, 12f, 1f, "sp"),
    TextFromAlbum("text_from_album", R.string.songs_opt_text_from_album, -8f, 32f, 12f, 1f, "dp"),
    TextGap("text_gap", R.string.songs_opt_text_gap, -12f, 16f, 0f, 1f, "dp"),
    Spacing("spacing", R.string.songs_opt_spacing, 0f, 32f, 16f, 1f, "dp"),
    ;

    val key = stringPreferencesKey("songs_view_$id")
}

/** Live values of all [SongsOpt]s. Updates the moment a slider is released. */
@Composable
internal fun rememberSongsValues(): Map<SongsOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    val values =
        SongsOpt.entries.associateWith { opt ->
            val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
            flow.collectWarm("lib_" + opt.key.name, opt.default).value
        }
    DebugLog.state("songs_values", values.values.joinToString(","))
    return values
}
