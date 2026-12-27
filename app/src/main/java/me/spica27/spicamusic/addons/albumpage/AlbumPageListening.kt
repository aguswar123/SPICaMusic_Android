package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artistpage.ArtistPageIndex
import me.spica27.spicamusic.addons.artistpage.AudioLineLook
import me.spica27.spicamusic.addons.artistpage.SongListSwitch
import me.spica27.spicamusic.addons.artistpage.SteppedSlider
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.feature.library.domain.PlayHistoryUseCases
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt
import me.spica27.spicamusic.addons.artistpage.ALBUM_ROWS
import me.spica27.spicamusic.addons.artistpage.FeaturedSettings
import me.spica27.spicamusic.addons.artistpage.LogoPositionChips
import me.spica27.spicamusic.addons.artistpage.ROW_LOGO_BEFORE_TITLE
import me.spica27.spicamusic.addons.artistpage.ROW_LOGO_LEFT
import me.spica27.spicamusic.addons.artistpage.resetFeaturedLook

/* The second row of the album page songs: listening time and quality tag, saved apart from the artist page. */

private val ShowKey = stringPreferencesKey("album_page_listening_time")
private val IconSizeKey = stringPreferencesKey("album_page_audio_icon_size")
private val DolbyWeightKey = stringPreferencesKey("album_page_dolby_weight")
private val LogoOffsetKey = stringPreferencesKey("album_page_logo_offset")
private val LogoLeftKey = stringPreferencesKey("album_page_logo_left")
private val LogoOnlyKey = stringPreferencesKey("album_page_logo_only")

@Composable
private fun warm(
    key: androidx.datastore.preferences.core.Preferences.Key<String>,
    default: Float,
): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(key) { prefs.getFloat(key, default) }
    return flow.collectWarm(key.name, default).value
}

@Composable
private fun rememberShow() = warm(ShowKey, 0f) >= 0.5f

@Composable
internal fun rememberAlbumAudioLook() =
    AudioLineLook(
        iconSize = warm(IconSizeKey, 100f),
        dolbyWeight = warm(DolbyWeightKey, 0f),
        logoOffset = warm(LogoOffsetKey, 0f),
        logoLeft = warm(LogoLeftKey, 0f).roundToInt() == ROW_LOGO_LEFT,
        logoBeforeTitle = warm(LogoLeftKey, 0f).roundToInt() == ROW_LOGO_BEFORE_TITLE,
        logoOnly = warm(LogoOnlyKey, 0f) >= 0.5f,
    )

/** What the album page's second row needs: time listened per song and how the tag looks. */
internal class AlbumListening(
    val times: Map<Long, Long>,
    val look: AudioLineLook,
)

/** null while the switch is off, or until the times are loaded. */
@Composable
internal fun rememberAlbumListening(): AlbumListening? {
    if (!rememberShow()) return null
    val history = koinInject<PlayHistoryUseCases>()
    val times by produceState(ArtistPageIndex.listened, history) {
        val loaded = history.getTopSongsByDuration(Int.MAX_VALUE).associate { it.songId to it.totalDuration }
        ArtistPageIndex.listened = loaded
        value = loaded
    }
    val look = rememberAlbumAudioLook()
    return times?.let { AlbumListening(it, look) }
}

internal suspend fun resetAlbumListening(prefs: PreferencesManager) {
    prefs.setFloat(ShowKey, 0f)
    prefs.setFloat(IconSizeKey, 100f)
    prefs.setFloat(DolbyWeightKey, 0f)
    prefs.setFloat(LogoOffsetKey, 0f)
    prefs.setFloat(LogoLeftKey, 0f)
    prefs.setFloat(LogoOnlyKey, 0f)
    resetFeaturedLook(prefs, ALBUM_ROWS)
}

/** The settings card on Album page settings. */
@Composable
internal fun AlbumListeningSettings() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val show = rememberShow()
    val look = rememberAlbumAudioLook()
    AboutSectionCard(title = stringResource(R.string.album_page_listening_title)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SongListSwitch(R.string.artist_page_show_listening_time, show) { on ->
                scope.launch { prefs.setFloat(ShowKey, if (on) 1f else 0f) }
            }
            SongListSwitch(R.string.audio_logo_only, look.logoOnly) { on ->
                scope.launch { prefs.setFloat(LogoOnlyKey, if (on) 1f else 0f) }
            }
            SteppedSlider(
                saved = look.iconSize,
                range = 50f..200f,
                step = 5f,
                label = { stringResource(R.string.artist_page_audio_icon_size, it.roundToInt()) },
                onSave = { value -> scope.launch { prefs.setFloat(IconSizeKey, value) } },
            )
            SteppedSlider(
                saved = look.dolbyWeight,
                range = 0f..900f,
                step = 100f,
                label = {
                    if (it <= 0f) {
                        stringResource(R.string.artist_page_dolby_weight_same)
                    } else {
                        stringResource(R.string.artist_page_dolby_weight, it.roundToInt())
                    }
                },
                onSave = { value -> scope.launch { prefs.setFloat(DolbyWeightKey, value) } },
            )
            SteppedSlider(
                saved = look.logoOffset,
                range = -6f..6f,
                step = 0.1f,
                label = { stringResource(R.string.artist_page_logo_offset, it) },
                onSave = { value -> scope.launch { prefs.setFloat(LogoOffsetKey, value) } },
            )
            Text(stringResource(R.string.artist_page_logo_position))
            val position = warm(LogoLeftKey, 0f).roundToInt()
            LogoPositionChips(position) { value -> scope.launch { prefs.setFloat(LogoLeftKey, value.toFloat()) } }
            FeaturedSettings(ALBUM_ROWS)
        }
    }
}
