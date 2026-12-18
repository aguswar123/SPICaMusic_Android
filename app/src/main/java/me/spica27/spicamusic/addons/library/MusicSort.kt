package me.spica27.spicamusic.addons.library

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.mainscreen.MainScreenUiAddon
import me.spica27.spicamusic.addons.morph.MorphAddon
import me.spica27.spicamusic.addons.morph.MorphSortSpec
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.feature.library.domain.ArtistUseCases
import org.koin.compose.koinInject

private enum class SortField(val id: String, @StringRes val label: Int) {
    Name("name", R.string.msort_name),
    Album("album", R.string.msort_album),
    Artist("artist", R.string.msort_artist),
    Duration("duration", R.string.msort_duration),
    Year("year", R.string.msort_year),
    SongCount("song_count", R.string.msort_song_count),
    AlbumCount("album_count", R.string.msort_album_count),
    DateModified("date_modified", R.string.msort_date_modified),
    DateAdded("date_added", R.string.msort_date_added),
}

/** Fields per tab, in the tab order of the Music page: Songs, Albums, Artists. */
private val TabFields =
    listOf(
        listOf(SortField.Name, SortField.Album, SortField.Artist, SortField.Duration, SortField.Year, SortField.DateModified, SortField.DateAdded),
        listOf(SortField.Name, SortField.Artist, SortField.Year, SortField.SongCount, SortField.DateAdded),
        listOf(SortField.Name, SortField.SongCount, SortField.AlbumCount, SortField.DateAdded),
    )

/** Stored separately from the original sort settings, so those stay untouched. */
private val SortKeys = listOf("songs", "albums", "artists").map { stringPreferencesKey("morph_sort_$it") }

private const val Asc = "asc"
private const val Desc = "desc"
private const val GridTwo = "grid_2"
private const val GridThree = "grid_3"
private const val GridArtist3 = "grid_a3"
private const val GridArtist4 = "grid_a4"

/** Times in seconds, from Android's media library. */
private class FileDates(val added: Long, val modified: Long)

private class ArtistInfo(val albums: Int, val added: Long)

private data class SortChoice(val field: SortField, val descending: Boolean)

internal class AddonMusicSort(
    val songs: List<Song>,
    val albums: List<Album>,
    val artists: List<Artist>,
    val isDefault: Boolean,
    val menu: MorphSortSpec,
)

// Last known values. A returning Music page must use the right order on its first frame,
// otherwise the list is re-ordered after the scroll position is restored and jumps away.
private var lastMainOn = false
private var lastMorphOn = false
private val lastSort = HashMap<Any, String>()
private var lastDates: Map<Long, FileDates> = emptyMap()
private var lastArtistInfo: Map<Long, ArtistInfo> = emptyMap()

/**
 * Hook for MusicPage. Returns null (= keep the original sorting and menu) unless both
 * Main screen UI and Morph are on.
 */
@Composable
internal fun rememberAddonMusicSort(
    tab: Int,
    songs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
): AddonMusicSort? {
    val manager = rememberAddonManager()
    val mainFlow = remember(manager) { manager.isActive(MainScreenUiAddon) }
    val morphFlow = remember(manager) { manager.isActive(MorphAddon) }
    val mainOn by mainFlow.collectAsStateWithLifecycle(initialValue = lastMainOn)
    val morphOn by morphFlow.collectAsStateWithLifecycle(initialValue = lastMorphOn)
    lastMainOn = mainOn
    lastMorphOn = morphOn
    if (!mainOn || !morphOn) return null

    val prefs = koinInject<PreferencesManager>()
    val artistUseCases = koinInject<ArtistUseCases>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val choices =
        SortKeys.mapIndexed { i, key ->
            val flow = remember(key) { prefs.getString(key) }
            val stored by flow.collectAsStateWithLifecycle(initialValue = lastSort[key].orEmpty())
            lastSort[key] = stored
            val parts = stored.split(':')
            val field = TabFields[i].firstOrNull { it.id == parts.first() } ?: SortField.Name
            SortChoice(field, parts.getOrNull(1) == Desc)
        }
    val songChoice = choices[0]
    val albumChoice = choices[1]
    val artistChoice = choices[2]

    // The media library is only read when a date order is in use.
    val needDates =
        songChoice.field == SortField.DateAdded || songChoice.field == SortField.DateModified ||
            albumChoice.field == SortField.DateAdded || artistChoice.field == SortField.DateAdded
    val dates by produceState(lastDates, needDates, songs) {
        if (needDates) {
            value = withContext(Dispatchers.IO) { readFileDates(context) }
            lastDates = value
        }
    }
    val needArtistInfo = artistChoice.field == SortField.AlbumCount || artistChoice.field == SortField.DateAdded
    val artistInfo by produceState(lastArtistInfo, needArtistInfo, artists, dates) {
        if (needArtistInfo) {
            value =
                withContext(Dispatchers.IO) {
                    artists.associate { artist ->
                        val list = artistUseCases.getArtistSongsFlow(artist.artistId).first()
                        artist.artistId to
                            ArtistInfo(
                                albums = list.mapNotNull { it.albumId }.distinct().size,
                                added = list.maxOfOrNull { dates[it.mediaStoreId]?.added ?: 0L } ?: 0L,
                            )
                    }
                }
            lastArtistInfo = value
        }
    }

    val sortedSongs =
        remember(songs, songChoice, dates) {
            val name = Comparator<Song> { a, b -> a.displayName.compareTo(b.displayName, ignoreCase = true) }
            val main: Comparator<Song> =
                when (songChoice.field) {
                    SortField.Album -> Comparator { a, b -> a.album.compareTo(b.album, ignoreCase = true) }
                    SortField.Artist -> Comparator { a, b -> a.artist.compareTo(b.artist, ignoreCase = true) }
                    SortField.Duration -> compareBy { it.duration }
                    SortField.Year -> compareBy { it.year }
                    SortField.DateModified -> compareBy { dates[it.mediaStoreId]?.modified ?: 0L }
                    SortField.DateAdded -> compareBy { dates[it.mediaStoreId]?.added ?: 0L }
                    else -> name
                }
            songs.sortedWith(main.then(name).directed(songChoice.descending))
        }
    val albumAdded =
        remember(songs, dates) {
            songs.groupBy { it.albumId }.mapValues { (_, list) -> list.maxOf { dates[it.mediaStoreId]?.added ?: 0L } }
        }
    val sortedAlbums =
        remember(albums, albumChoice, albumAdded) {
            val name = Comparator<Album> { a, b -> a.title.compareTo(b.title, ignoreCase = true) }
            val main: Comparator<Album> =
                when (albumChoice.field) {
                    SortField.Artist -> Comparator { a, b -> a.artist.compareTo(b.artist, ignoreCase = true) }
                    SortField.Year -> compareBy { it.year }
                    SortField.SongCount -> compareBy { it.numberOfSongs }
                    SortField.DateAdded -> compareBy { albumAdded[it.id] ?: 0L }
                    else -> name
                }
            albums.sortedWith(main.then(name).directed(albumChoice.descending))
        }
    val sortedArtists =
        remember(artists, artistChoice, artistInfo) {
            val name = Comparator<Artist> { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
            val main: Comparator<Artist> =
                when (artistChoice.field) {
                    SortField.SongCount -> compareBy { it.songCount }
                    SortField.AlbumCount -> compareBy { artistInfo[it.artistId]?.albums ?: 0 }
                    SortField.DateAdded -> compareBy { artistInfo[it.artistId]?.added ?: 0L }
                    else -> name
                }
            artists.sortedWith(main.then(name).directed(artistChoice.descending))
        }

    // Album grid count (2 or 3 per row), shown at the end of the Albums menu.
    val gridFlow = remember(prefs) { prefs.getFloat(AlbumOpt.Columns.key, AlbumOpt.Columns.default) }
    val gridCount by gridFlow.collectWarm("lib_" + AlbumOpt.Columns.key.name, AlbumOpt.Columns.default)
    val gridThree = gridCount >= 3f
    DebugLog.state("album_columns", gridCount.toString())
    val gridHeading = stringResource(R.string.albums_grid_menu_title)
    val gridTwoTitle = stringResource(R.string.albums_columns_n, 2)
    val gridThreeTitle = stringResource(R.string.albums_columns_n, 3)
    // Artist grid count (3 or 4 per row), shown at the end of the Artists menu.
    val artistGridFlow = remember(prefs) { prefs.getFloat(ArtistOpt.Columns.key, ArtistOpt.Columns.default) }
    val artistGridCount by artistGridFlow.collectWarm("lib_" + ArtistOpt.Columns.key.name, ArtistOpt.Columns.default)
    val artistFour = artistGridCount >= 4f
    DebugLog.state("artist_columns", artistGridCount.toString())
    val artistThreeTitle = stringResource(R.string.albums_columns_n, 3)
    val artistFourTitle = stringResource(R.string.albums_columns_n, 4)
    val index = tab.coerceIn(0, 2)
    val current = choices[index]
    val ascendingTitle = stringResource(R.string.msort_ascending)
    val descendingTitle = stringResource(R.string.msort_descending)
    val titles = TabFields[index].map { stringResource(it.label) }
    val menu =
        remember(index, current, titles, ascendingTitle, descendingTitle, gridThree, gridHeading, artistFour) {
            val items =
                buildList {
                    add(GlassMenuItemRecord(id = Asc, title = ascendingTitle, checked = !current.descending))
                    add(GlassMenuItemRecord(id = Desc, title = descendingTitle, checked = current.descending))
                    add(GlassMenuItemRecord(separator = true))
                    TabFields[index].forEachIndexed { i, field ->
                        add(GlassMenuItemRecord(id = field.id, title = titles[i], checked = field == current.field))
                    }
                    if (index == 1) {
                        add(GlassMenuItemRecord(separator = true))
                        add(GlassMenuItemRecord(title = gridHeading, heading = true))
                        add(GlassMenuItemRecord(id = GridTwo, title = gridTwoTitle, checked = !gridThree))
                        add(GlassMenuItemRecord(id = GridThree, title = gridThreeTitle, checked = gridThree))
                    }
                    if (index == 2) {
                        add(GlassMenuItemRecord(separator = true))
                        add(GlassMenuItemRecord(title = gridHeading, heading = true))
                        add(GlassMenuItemRecord(id = GridArtist3, title = artistThreeTitle, checked = !artistFour))
                        add(GlassMenuItemRecord(id = GridArtist4, title = artistFourTitle, checked = artistFour))
                    }
                }
            MorphSortSpec(items) { id ->
              if (id == GridArtist3 || id == GridArtist4) {
                scope.launch { prefs.setFloat(ArtistOpt.Columns.key, if (id == GridArtist4) 4f else 3f) }
              } else if (id == GridTwo || id == GridThree) {
                scope.launch { prefs.setFloat(AlbumOpt.Columns.key, if (id == GridThree) 3f else 2f) }
              } else {
                val field = if (id == Asc || id == Desc) current.field else TabFields[index].first { it.id == id }
                val descending = if (id == Asc) false else if (id == Desc) true else current.descending
                scope.launch { prefs.setString(SortKeys[index], "${field.id}:${if (descending) Desc else Asc}") }
              }
            }
        }

    return AddonMusicSort(
        songs = sortedSongs,
        albums = sortedAlbums,
        artists = sortedArtists,
        isDefault = current.field == SortField.Name && !current.descending,
        menu = menu,
    )
}

private fun <T> Comparator<T>.directed(descending: Boolean): Comparator<T> = if (descending) reversed() else this

private fun readFileDates(context: Context): Map<Long, FileDates> =
    runCatching {
        val uri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
        val columns =
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
            )
        buildMap {
            context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    put(cursor.getLong(0), FileDates(added = cursor.getLong(1), modified = cursor.getLong(2)))
                }
            }
        }
    }.getOrDefault(emptyMap())
