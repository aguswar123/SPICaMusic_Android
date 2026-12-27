package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.delay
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

/* The second row of the Songs list: listening time and quality tag, saved apart from the artist and album pages. */

private val ShowKey = stringPreferencesKey("songs_list_listening_time")
private val IconSizeKey = stringPreferencesKey("songs_list_audio_icon_size")
private val DolbyWeightKey = stringPreferencesKey("songs_list_dolby_weight")
private val LogoOffsetKey = stringPreferencesKey("songs_list_logo_offset")
private val LogoLeftKey = stringPreferencesKey("songs_list_logo_left")
private val LogoOnlyKey = stringPreferencesKey("songs_list_logo_only")

@Composable
private fun warm(
    key: Preferences.Key<String>,
    default: Float,
): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(key) { prefs.getFloat(key, default) }
    return flow.collectWarm(key.name, default).value
}

@Composable
private fun rememberShow() = warm(ShowKey, 0f) >= 0.5f

@Composable
private fun rememberLook() =
    AudioLineLook(
        iconSize = warm(IconSizeKey, 100f),
        dolbyWeight = warm(DolbyWeightKey, 0f),
        logoOffset = warm(LogoOffsetKey, 0f),
        logoLeft = warm(LogoLeftKey, 0f) >= 0.5f,
        logoOnly = warm(LogoOnlyKey, 0f) >= 0.5f,
    )

/** What the second row needs: time listened per song and how the tag looks. */
@Immutable
internal data class SongsListening(
    val times: Map<Long, Long>,
    val look: AudioLineLook,
)

/**
 * null while the switch is off, or until the times are loaded. The times are read again when
 * [playing] changes, so a song that just ended gets its new time.
 */
@Composable
internal fun rememberSongsListening(playing: Any? = null): SongsListening? {
    if (!rememberShow()) return null
    val history = koinInject<PlayHistoryUseCases>()
    val times by produceState(ArtistPageIndex.listened, history, playing) {
        // Read again shortly after: the play that just ended may be saved a moment after the song changes.
        repeat(2) { round ->
            if (round > 0) delay(2_000)
            val loaded = history.getTopSongsByDuration(Int.MAX_VALUE).associate { it.songId to it.totalDuration }
            ArtistPageIndex.listened = loaded
            value = loaded
        }
    }
    val look = rememberLook()
    return times?.let { SongsListening(it, look) }
}

internal suspend fun resetSongsListening(prefs: PreferencesManager) {
    prefs.setFloat(ShowKey, 0f)
    prefs.setFloat(IconSizeKey, 100f)
    prefs.setFloat(DolbyWeightKey, 0f)
    prefs.setFloat(LogoOffsetKey, 0f)
    prefs.setFloat(LogoLeftKey, 0f)
    prefs.setFloat(LogoOnlyKey, 0f)
}

/** The settings card on Songs view settings. */
@Composable
internal fun SongsListeningSettings() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val show = rememberShow()
    val look = rememberLook()

    fun save(
        key: Preferences.Key<String>,
        value: Float,
    ) {
        scope.launch { prefs.setFloat(key, value) }
    }
    AboutSectionCard(title = stringResource(R.string.songs_listening_title)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SongListSwitch(R.string.artist_page_show_listening_time, show) { save(ShowKey, if (it) 1f else 0f) }
            SongListSwitch(R.string.audio_logo_only, look.logoOnly) { save(LogoOnlyKey, if (it) 1f else 0f) }
            SteppedSlider(
                saved = look.iconSize,
                range = 50f..200f,
                step = 5f,
                label = { stringResource(R.string.artist_page_audio_icon_size, it.roundToInt()) },
                onSave = { save(IconSizeKey, it) },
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
                onSave = { save(DolbyWeightKey, it) },
            )
            SteppedSlider(
                saved = look.logoOffset,
                range = -6f..6f,
                step = 0.1f,
                label = { stringResource(R.string.artist_page_logo_offset, it) },
                onSave = { save(LogoOffsetKey, it) },
            )
            Text(stringResource(R.string.artist_page_logo_position))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to R.string.artist_page_logo_right, true to R.string.artist_page_logo_left).forEach { (left, name) ->
                    FilterChip(
                        selected = look.logoLeft == left,
                        onClick = { save(LogoLeftKey, if (left) 1f else 0f) },
                        label = { Text(stringResource(name)) },
                    )
                }
            }
        }
    }
}
