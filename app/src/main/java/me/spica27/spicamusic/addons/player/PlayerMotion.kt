package me.spica27.spicamusic.addons.player

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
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
private val CoverStyleKey = intPreferencesKey("player_cover_style")
private val ScreenCornerKey = intPreferencesKey("player_card_corner_screen")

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

/** The radius this phone reports for its screen's corners, in px. 0 if it reports none. */
@Composable
private fun rememberScreenCorner(): Int {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    return remember(view, configuration) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            0
        } else {
            val display = view.display
            listOf(
                RoundedCorner.POSITION_TOP_LEFT,
                RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT,
            ).maxOf { display?.getRoundedCorner(it)?.radius ?: 0 }
        }
    }
}

@Composable
private fun rememberMatchScreen(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(ScreenCornerKey, 1) }
    val value by flow.collectWarm(ScreenCornerKey.name, 1)
    return value == 1
}

/** The moving card's corner in px: the screen's own, or else the one set with the slider. */
@Composable
internal fun rememberPlayerCornerPx(): Float {
    val screen = rememberScreenCorner()
    val match = rememberMatchScreen()
    val chosen = rememberPlayerCorner()
    val density = LocalDensity.current.density
    return if (match && screen > 0) screen.toFloat() else chosen * density
}

/** True for the "Ride and drop" cover animation, false for "Morph". */
@Composable
internal fun rememberCoverRide(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(CoverStyleKey, 0) }
    val value by flow.collectWarm(CoverStyleKey.name, 0)
    return value == 1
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
        val ride = rememberCoverRide()
        Text(stringResource(R.string.player_motion_cover), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !ride,
                onClick = { scope.launch { prefs.setInt(CoverStyleKey, 0) } },
                label = { Text(stringResource(R.string.player_motion_cover_morph)) },
            )
            FilterChip(
                selected = ride,
                onClick = { scope.launch { prefs.setInt(CoverStyleKey, 1) } },
                label = { Text(stringResource(R.string.player_motion_cover_ride)) },
            )
        }
    }
}

/** The slider in the player's Customize sheet. */
@Composable
internal fun PlayerCornerSetting() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val saved = rememberPlayerCorner()
    var drag by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
    val screen = rememberScreenCorner()
    val match = rememberMatchScreen()
    // Offered only where the phone says what its corner is.
    if (screen > 0) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.player_motion_match_screen),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = match,
                onCheckedChange = { on -> scope.launch { prefs.setInt(ScreenCornerKey, if (on) 1 else 0) } },
            )
        }
    }
    Text(stringResource(R.string.player_motion_corner, drag.roundToInt()), style = MaterialTheme.typography.titleSmall)
    Slider(
        value = drag,
        enabled = !(match && screen > 0),
        onValueChange = { drag = it.roundToInt().toFloat() },
        valueRange = 0f..60f,
        onValueChangeFinished = { scope.launch { prefs.setInt(CornerKey, drag.roundToInt()) } },
    )
}
