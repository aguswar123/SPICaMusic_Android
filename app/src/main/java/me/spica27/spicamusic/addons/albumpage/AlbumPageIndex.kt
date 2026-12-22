package me.spica27.spicamusic.addons.albumpage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.storage.api.ISongRepository
import timber.log.Timber

/**
 * The songs of every album, held in memory so the album page has its list, count and duration on
 * the first frame. Built from the library database when the app starts and rebuilt when it
 * changes. No audio file is read.
 */
object AlbumPageIndex {
    @Volatile
    private var albums: Map<Long, List<Song>> = emptyMap()

    /** Same order as the album songs query of the database. */
    private val albumOrder =
        compareBy<Song> { it.discNumber == 0 }
            .thenBy { it.discNumber }
            .thenBy { it.trackNumber == 0 }
            .thenBy { it.trackNumber }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
            .thenBy { it.songId ?: 0L }

    fun start(
        scope: CoroutineScope,
        songs: ISongRepository,
    ) {
        scope.launch {
            songs
                .getAllSongsFlow()
                .conflate()
                .map { all ->
                    all
                        .filter { it.albumId != null && !it.isIgnore }
                        .groupBy { it.albumId!! }
                        .mapValues { (_, list) -> list.sortedWith(albumOrder) }
                }.flowOn(Dispatchers.Default)
                // Without the index the page loads its songs itself, as before.
                .catch { Timber.w(it, "Album page index failed") }
                .collect { albums = it }
        }
    }

    /** Empty while the index is not ready yet. */
    fun songs(albumId: Long): List<Song> = albums[albumId].orEmpty()
}
