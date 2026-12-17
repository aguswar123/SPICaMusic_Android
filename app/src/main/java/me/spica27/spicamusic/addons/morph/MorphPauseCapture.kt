package me.spica27.spicamusic.addons.morph

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

internal val PauseCaptureKey = stringPreferencesKey("morph_pause_capture")

/** Whether the glass keeps its old capture while a Morph menu opens or closes. Off by default. */
@Composable
internal fun rememberPauseCapture(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val value by remember { prefs.getFloat(PauseCaptureKey, 0f) }.collectAsStateWithLifecycle(initialValue = 0f)
    return value > 0.5f
}
