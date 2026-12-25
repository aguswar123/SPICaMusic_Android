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
 * Medium, Large = [sizes]). Albums and Artists each use one group for both of their grid
 * counts, so changing the count never loads another image. [soon] groups are listed in the
 * screen but not used yet.
 */
enum class ThumbGroup(
    val id: String,
    @StringRes val title: Int,
    @StringRes val hint: Int,
    val sizes: IntArray,
    val soon: Boolean = false,
) {
    Song("song", R.string.thumbs_g_song, R.string.thumbs_h_song, intArrayOf(128, 192, 256)),
    // The id stays "album2" (it was the 2 per row group), so thumbnails and the size choice that
    // were saved before are kept. Sizes fit the bigger 2 per row cell; 3 per row uses the same file.
    Album("album2", R.string.thumbs_g_album, R.string.thumbs_h_album, intArrayOf(320, 448, 576)),
    // The big cover of the album page. Uses the same albums as [Album], saved much larger.
    CoverAlbum("cover", R.string.thumbs_g_cover, R.string.thumbs_h_cover, intArrayOf(720, 1080, 1440)),
    Artist("artist", R.string.thumbs_g_artist, R.string.thumbs_h_artist, intArrayOf(192, 288, 384)),
    // The big cover of the artist page. The id must not start with "cover_" (Cover Album's folders).
    CoverArtist("artistcover", R.string.thumbs_g_cover_artist, R.string.thumbs_h_cover_artist, intArrayOf(720, 1080, 1440)),
    ;

    /** Stored choice: 0 = Small, 1 = Medium (default), 2 = Large. */
    val sizeKey = stringPreferencesKey("thumbs_size_$id")
}

internal val ThumbAutoKey = stringPreferencesKey("thumbs_auto")
