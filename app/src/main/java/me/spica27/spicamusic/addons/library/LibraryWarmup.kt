package me.spica27.spicamusic.addons.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.addons.core.putWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

// True once the Songs / Albums / Artists settings were read in this app process.
private var warmed = false

/**
 * Reads every Songs, Albums and Artists view setting once, before the Music tab is drawn, so
 * its first frame already has the saved values (no flash of the default look). After the first
 * read this is true at once.
 */
@Composable
internal fun rememberLibraryStylesReady(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    var ready by remember { mutableStateOf(warmed) }
    if (!ready) {
        LaunchedEffect(Unit) {
            try {
                SongsOpt.entries.forEach { putWarm("lib_" + it.key.name, prefs.getFloat(it.key, it.default).first()) }
                AlbumOpt.entries.forEach { putWarm("lib_" + it.key.name, prefs.getFloat(it.key, it.default).first()) }
                ArtistOpt.entries.forEach { putWarm("lib_" + it.key.name, prefs.getFloat(it.key, it.default).first()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Reading failed: the pages start with the defaults like before.
            }
            warmed = true
            ready = true
        }
    }
    return ready
}
