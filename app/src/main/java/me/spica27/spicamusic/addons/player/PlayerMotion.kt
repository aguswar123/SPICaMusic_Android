package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** How long opening and closing the player takes, in ms. */
internal const val PLAYER_DURATION = 400

/** The card's corner while it moves, in dp. */
internal const val PLAYER_CORNER = 34

private val DurationKey = intPreferencesKey("player_open_duration")
private val CornerKey = intPreferencesKey("player_card_corner")

@Composable
internal fun rememberPlayerDuration(): Int {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(DurationKey, PLAYER_DURATION) }
    val value by flow.collectWarm(DurationKey.name, PLAYER_DURATION)
    return value.coerceIn(200, 800)
}

@Composable
internal fun rememberPlayerCorner(): Int {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(CornerKey, PLAYER_CORNER) }
    val value by flow.collectWarm(CornerKey.name, PLAYER_CORNER)
    return value.coerceIn(0, 60)
}

/** The row in the Animations list. */
@Composable
fun PlayerDurationRow() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val saved = rememberPlayerDuration()
    var drag by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.player_motion_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.player_motion_time, drag.roundToInt()), style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = drag,
            onValueChange = { drag = (it / 50f).roundToInt() * 50f },
            valueRange = 200f..800f,
            onValueChangeFinished = { scope.launch { prefs.setInt(DurationKey, drag.roundToInt()) } },
        )
    }
}

/** The slider in the player's Customize sheet. */
@Composable
internal fun PlayerCornerSetting() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val saved = rememberPlayerCorner()
    var drag by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
    Text(stringResource(R.string.player_motion_corner, drag.roundToInt()), style = MaterialTheme.typography.titleSmall)
    Slider(
        value = drag,
        onValueChange = { drag = it.roundToInt().toFloat() },
        valueRange = 0f..60f,
        onValueChangeFinished = { scope.launch { prefs.setInt(CornerKey, drag.roundToInt()) } },
    )
}
