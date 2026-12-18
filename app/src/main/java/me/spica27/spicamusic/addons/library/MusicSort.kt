package me.spica27.spicamusic.addons.library

import androidx.compose.runtime.Composable
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song

/**
 * The add-on music sorting used the Morph menu, which was removed. This is only a stub, so the
 * Music page keeps its original sorting and menu. The add-on sort code is in the git history
 * (it is re-added together with the new Liquid Morph).
 */
internal class AddonMusicSort(
    val songs: List<Song>,
    val albums: List<Album>,
    val artists: List<Artist>,
    val isDefault: Boolean,
)

/** Hook for MusicPage. Always null: the original sorting and menu are used. */
@Composable
internal fun rememberAddonMusicSort(
    tab: Int,
    songs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
): AddonMusicSort? = null
