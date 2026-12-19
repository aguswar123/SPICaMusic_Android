package me.spica27.spicamusic.addons.library

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.mainscreen.MainScreenUiAddon
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.feature.library.domain.ArtistUseCases
import me.spica27.spicamusic.ui.component.DialogMenuItem
import me.spica27.spicamusic.ui.component.PopupMenuContainer
import me.spica27.spicamusic.ui.theme.Spacing
import org.koin.compose.koinInject

private enum class SortField(
    val id: String,
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    Name("name", R.string.msort_name, Icons.Default.SortByAlpha),
    Album("album", R.string.msort_album, Icons.Default.Album),
    Artist("artist", R.string.msort_artist, Icons.Default.Person),
    Duration("duration", R.string.msort_duration, Icons.Default.Schedule),
    Year("year", R.string.msort_year, Icons.Default.Event),
    SongCount("song_count", R.string.msort_song_count, Icons.Default.FormatListNumbered),
    AlbumCount("album_count", R.string.msort_album_count, Icons.Default.FormatListNumbered),
    DateModified("date_modified", R.string.msort_date_modified, Icons.Default.Update),
    DateAdded("date_added", R.string.msort_date_added, Icons.Default.CalendarToday),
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

/** Times in seconds, from Android's media library. */
private class FileDates(val added: Long, val modified: Long)

private class ArtistInfo(val albums: Int, val added: Long)

private data class SortChoice(val field: SortField, val descending: Boolean)

private fun parseChoice(
    index: Int,
    stored: String,
): SortChoice {
    val parts = stored.split(':')
    val field = TabFields[index].firstOrNull { it.id == parts.first() } ?: SortField.Name
    return SortChoice(field, parts.getOrNull(1) == Desc)
}

/**
 * Sorted lists of the Music page and the content of its sort menu ([menu], shown by an
 * AddonSortMenuRoute).
 */
internal class AddonMusicSort(
    val songs: List<Song>,
    val albums: List<Album>,
    val artists: List<Artist>,
    val isDefault: Boolean,
    val menu: @Composable () -> Unit,
)

// Last known values. A returning Music page must use the right order on its first frame,
// otherwise the list is re-ordered after the scroll position is restored and jumps away.
private var lastMainOn = false
private val lastSort = HashMap<Any, String>()
private var lastDates: Map<Long, FileDates> = emptyMap()
private var lastArtistInfo: Map<Long, ArtistInfo> = emptyMap()

/**
 * Hook for MusicPage. Returns null (= keep the original sorting and menu) unless
 * Main screen UI is on.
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
    val mainOn by mainFlow.collectAsStateWithLifecycle(initialValue = lastMainOn)
    lastMainOn = mainOn
    if (!mainOn) return null

    val prefs = koinInject<PreferencesManager>()
    val artistUseCases = koinInject<ArtistUseCases>()
    val context = LocalContext.current

    val choices =
        SortKeys.mapIndexed { i, key ->
            val flow = remember(key) { prefs.getString(key) }
            val stored by flow.collectAsStateWithLifecycle(initialValue = lastSort[key].orEmpty())
            lastSort[key] = stored
            parseChoice(i, stored)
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

    val index = tab.coerceIn(0, 2)
    val current = choices[index]
    val menu: @Composable () -> Unit = { AddonSortMenuContent(index) }

    return AddonMusicSort(
        songs = sortedSongs,
        albums = sortedAlbums,
        artists = sortedArtists,
        isDefault = current.field == SortField.Name && !current.descending,
        menu = menu,
    )
}

/**
 * The sort menu, in the style of the original sort dialog: order, the sort fields of the tab
 * and (Albums, Artists) the grid count. Changing the grid count morphs the grid. A choice is applied at once and the menu stays open, so order and field can be changed
 * together. It reads the settings itself, so it always shows the current choice.
 */
@Composable
internal fun AddonSortMenuContent(tab: Int) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val index = tab.coerceIn(0, 2)
    val key = SortKeys[index]
    val flow = remember(key) { prefs.getString(key) }
    val stored by flow.collectAsStateWithLifecycle(initialValue = lastSort[key].orEmpty())
    val current = parseChoice(index, stored)

    fun choose(
        field: SortField,
        descending: Boolean,
    ) {
        if (field == current.field && descending == current.descending) return
        scope.launch { prefs.setString(key, "${field.id}:${if (descending) Desc else Asc}") }
    }

    // Album grid count (2 or 3 per row) and artist grid count (3 or 4 per row).
    val albumGridFlow = remember(prefs) { prefs.getFloat(AlbumOpt.Columns.key, AlbumOpt.Columns.default) }
    val albumGrid by albumGridFlow.collectWarm("lib_" + AlbumOpt.Columns.key.name, AlbumOpt.Columns.default)
    val artistGridFlow = remember(prefs) { prefs.getFloat(ArtistOpt.Columns.key, ArtistOpt.Columns.default) }
    val artistGrid by artistGridFlow.collectWarm("lib_" + ArtistOpt.Columns.key.name, ArtistOpt.Columns.default)

    PopupMenuContainer(modifier = Modifier.width(236.dp)) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = Spacing.Medium),
        ) {
            SortMenuHeading(stringResource(R.string.music_sort_cd))
            SortMenuRow(Icons.Default.ArrowUpward, stringResource(R.string.msort_ascending), !current.descending) {
                choose(current.field, false)
            }
            SortMenuRow(Icons.Default.ArrowDownward, stringResource(R.string.msort_descending), current.descending) {
                choose(current.field, true)
            }
            SortMenuHeading(stringResource(R.string.msort_menu_sort_by))
            TabFields[index].forEach { field ->
                SortMenuRow(field.icon, stringResource(field.label), field == current.field) {
                    choose(field, current.descending)
                }
            }
            if (index == 1) {
                SortMenuHeading(stringResource(R.string.albums_grid_menu_title))
                for (n in 2..3) {
                    SortMenuRow(Icons.Default.GridView, stringResource(R.string.albums_columns_n, n), (albumGrid >= 3f) == (n == 3)) {
                        scope.launch { prefs.setFloat(AlbumOpt.Columns.key, n.toFloat()) }
                    }
                }
            }
            if (index == 2) {
                SortMenuHeading(stringResource(R.string.albums_grid_menu_title))
                for (n in 3..4) {
                    SortMenuRow(Icons.Default.GridView, stringResource(R.string.albums_columns_n, n), (artistGrid >= 4f) == (n == 4)) {
                        scope.launch { prefs.setFloat(ArtistOpt.Columns.key, n.toFloat()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenuHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Spacing.Large, top = Spacing.Small, bottom = Spacing.Small),
    )
}

@Composable
private fun SortMenuRow(
    icon: ImageVector,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val check: (@Composable RowScope.() -> Unit)? =
        if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        }
    DialogMenuItem(icon = icon, title = title, onClick = onClick, trailing = check)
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
