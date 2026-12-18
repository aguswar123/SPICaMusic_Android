package me.spica27.spicamusic.addons.thumbnails

import androidx.annotation.StringRes
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/**
 * Saved small covers for lists. Not in AddonRegistry.all because it has its own screen
 * (like Main screen UI). With the add-on off nothing changes from the original loading.
 */
object ThumbnailsAddon : Addon {
    override val id = "thumbnails"
    override val titleRes = R.string.thumbs_title
    override val descriptionRes = R.string.thumbs_desc
}

/**
 * One kind of list that shows small covers. Each group has its own saved size (Small,
 * Medium, Large = [sizes]) because a 3 per row cell is smaller than a 2 per row cell.
 * [soon] groups are listed in the screen but not used yet.
 */
enum class ThumbGroup(
    val id: String,
    @StringRes val title: Int,
    @StringRes val hint: Int,
    val sizes: IntArray,
    val soon: Boolean = false,
) {
    Song("song", R.string.thumbs_g_song, R.string.thumbs_h_song, intArrayOf(128, 192, 256)),
    Album2("album2", R.string.thumbs_g_album2, R.string.thumbs_h_album2, intArrayOf(320, 448, 576)),
    Album3("album3", R.string.thumbs_g_album3, R.string.thumbs_h_album3, intArrayOf(192, 288, 384)),
    Artist3("artist3", R.string.thumbs_g_artist3, R.string.thumbs_h_soon, intArrayOf(192, 288, 384), soon = true),
    Artist4("artist4", R.string.thumbs_g_artist4, R.string.thumbs_h_soon, intArrayOf(128, 224, 288), soon = true),
    ;

    /** Stored choice: 0 = Small, 1 = Medium (default), 2 = Large. */
    val sizeKey = stringPreferencesKey("thumbs_size_$id")
}

internal val ThumbAutoKey = stringPreferencesKey("thumbs_auto")
