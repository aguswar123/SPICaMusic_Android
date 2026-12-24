package me.spica27.spicamusic.addons.artistpage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import me.spica27.spicamusic.common.entity.ArtistRole
import me.spica27.spicamusic.feature.library.domain.PlayHistoryUseCases
import me.spica27.spicamusic.storage.api.ArtistLink
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.artistdetail.ArtistDetailContent
import timber.log.Timber

/**
 * Every artist's page lists and the time listened per song, held in memory so the artist page is
 * filled on the first frame. Built when the app starts and rebuilt when the library changes. No
 * audio file is read.
 */
object ArtistPageIndex {
    @Volatile
    private var artists: Map<Long, ArtistDetailContent> = emptyMap()

    /** Time listened per song (ms), null until loaded. The artist page writes back what it reloads. */
    @Volatile
    internal var listened: Map<Long, Long>? = null

    fun start(
        scope: CoroutineScope,
        songs: ISongRepository,
        albums: IAlbumRepository,
        artistRepository: IArtistRepository,
        history: PlayHistoryUseCases,
    ) {
        scope.launch {
            runCatching { history.getTopSongsByDuration(Int.MAX_VALUE).associate { it.songId to it.totalDuration } }
                .onSuccess { if (listened == null) listened = it }
                .onFailure { Timber.w(it, "Artist page listening times failed") }
        }
        scope.launch {
            val links =
                combine(
                    artistRepository.getArtistSongLinksFlow(),
                    artistRepository.getArtistAlbumLinksFlow(),
                    artistRepository.getAppearanceLinksFlow(),
                    artistRepository.getRoleSongLinksFlow(ArtistRole.COMPOSER),
                    artistRepository.getRoleSongLinksFlow(ArtistRole.LYRICIST),
                ) { own, ownAlbums, appearances, composed, written ->
                    listOf(own, ownAlbums, appearances, composed, written).map { it.byArtist() }
                }
            combine(songs.getAllSongsFlow(), albums.getAllAlbumsFlow(), links) { allSongs, allAlbums, lists ->
                val songById = allSongs.associateBy { it.songId }
                val albumById = allAlbums.associateBy { it.id }
                val (own, ownAlbums, appearances, composed, written) = lists
                lists.flatMap { it.keys }.toSet().associateWith { id ->
                    ArtistDetailContent(
                        songs = own[id].orEmpty().mapNotNull { songById[it] },
                        albums = ownAlbums[id].orEmpty().mapNotNull { albumById[it] },
                        appearances = appearances[id].orEmpty().mapNotNull { albumById[it] },
                        composedSongs = composed[id].orEmpty().mapNotNull { songById[it] },
                        writtenSongs = written[id].orEmpty().mapNotNull { songById[it] },
                    )
                }
            }.conflate()
                .flowOn(Dispatchers.Default)
                // Without the index the page loads its lists itself, as before.
                .catch { Timber.w(it, "Artist page index failed") }
                .collect { artists = it }
        }
    }

    private fun List<ArtistLink>.byArtist(): Map<Long, List<Long>> =
        groupBy({ it.artistId }, { it.targetId }).mapValues { (_, ids) -> ids.distinct() }

    /** null while the index is not ready yet. */
    fun content(artistId: Long): ArtistDetailContent? = artists[artistId]
}
