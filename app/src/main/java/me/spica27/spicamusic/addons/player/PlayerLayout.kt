package me.spica27.spicamusic.addons.player

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Player layout values. Units are those of a 392 x 871 screen. */
internal enum class PlayerOpt(
    val id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    @StringRes val group: Int? = null,
) {
    ArtSize("art_size", R.string.pl_size, 200f, 372f, 334f, R.string.pl_group_album),
    ArtY("art_y", R.string.pl_position, 20f, 200f, 80f),
    ArtLine("art_line", R.string.pl_outline, 0f, 8f, 0f),
    ArtLineAlpha("art_line_alpha", R.string.pl_outline_alpha, 0f, 100f, 30f),
    ArtRadius("art_radius", R.string.pl_corner, 0f, 80f, 14f),
    TitleY("title_y", R.string.pl_position, 300f, 560f, 437f, R.string.pl_group_title),
    TitleSize("title_size", R.string.pl_title_size, 14f, 30f, 18f),
    ArtistSize("artist_size", R.string.pl_artist_size, 12f, 26f, 16f),
    TitleGap("title_gap", R.string.pl_title_gap, -16f, 32f, 0f),
    ButtonY("button_y", R.string.pl_button_position, 300f, 620f, 460f),
    ButtonSize("button_size", R.string.pl_button_size, 28f, 56f, 39f),
    IconSize("icon_size", R.string.pl_icon_size, 12f, 32f, 22f),
    ButtonRadius("button_radius", R.string.pl_button_radius, 0f, 28f, 28f),
    BarY("bar_y", R.string.pl_position, 420f, 660f, 524f, R.string.pl_group_progress),
    BarPad("bar_pad", R.string.pl_bar_padding, 0f, 24f, 6f),
    BarWeight("bar_weight", R.string.pl_bar_weight, 2f, 16f, 7f),
    LyricSize("lyric_size", R.string.pl_lyric_size, 9f, 30f, 13f),
    TextSize("text_size", R.string.pl_text_size, 9f, 22f, 13f),
    ControlY("control_y", R.string.pl_position, 540f, 760f, 645f, R.string.pl_group_controls),
    SkipSize("skip_size", R.string.pl_skip_size, 24f, 72f, 40f),
    PlaySize("play_size", R.string.pl_play_size, 32f, 96f, 57f),
    VolumeY("volume_y", R.string.pl_position, 680f, 850f, 769f, R.string.pl_group_volume),
    VolumeWeight("volume_weight", R.string.pl_bar_weight, 2f, 16f, 7f),
    Side("side", R.string.pl_side, 0f, 70f, 29f, R.string.pl_group_padding),
    ;

    val key = stringPreferencesKey("player_layout_$id")
}

/** Saved values, plus the ones being dragged right now. */
@Stable
internal class PlayerLayout {
    var saved by mutableStateOf(emptyMap<PlayerOpt, Float>())
    val drafts = mutableStateMapOf<PlayerOpt, Float>()

    operator fun get(opt: PlayerOpt): Float = drafts[opt] ?: saved[opt] ?: opt.default
}

@Composable
internal fun rememberPlayerLayout(): PlayerLayout {
    val prefs = koinInject<PreferencesManager>()
    val layout = remember { PlayerLayout() }
    val values =
        PlayerOpt.entries.associateWith { opt ->
            val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
            flow.collectAsStateWithLifecycle(initialValue = opt.default).value
        }
    SideEffect { layout.saved = values }
    return layout
}

/** The settings sheet over the lower part of the player. */
@Composable
internal fun PlayerLayoutPanel(
    layout: PlayerLayout,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    Column(
        modifier
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(Color(0xFF17151C))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row {
            TextButton(onClick = onDone) { Text(stringResource(R.string.pl_done)) }
            TextButton(
                onClick = {
                    layout.drafts.clear()
                    scope.launch { PlayerOpt.entries.forEach { prefs.setFloat(it.key, it.default) } }
                },
            ) { Text(stringResource(R.string.pl_reset)) }
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            PlayerLayoutSliders(layout, Color.White)
        }
    }
}

/** Every player setting with its slider, grouped. */
@Composable
private fun PlayerLayoutSliders(
    layout: PlayerLayout,
    color: Color,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    PlayerOpt.entries.forEach { opt ->
        opt.group?.let {
            Text(
                stringResource(it),
                color = color,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        Text("${stringResource(opt.label)}: ${layout[opt].roundToInt()}", color = color)
        Slider(
            value = layout[opt],
            onValueChange = { layout.drafts[opt] = it.roundToInt().toFloat() },
            valueRange = opt.min..opt.max,
            onValueChangeFinished = {
                layout.drafts[opt]?.let { end ->
                    scope.launch {
                        prefs.setFloat(opt.key, end)
                        layout.saved = layout.saved + (opt to end)
                        layout.drafts.remove(opt)
                    }
                }
            },
        )
    }
}

/** The "Player" card on the Main screen UI page. */
@Composable
internal fun PlayerLayoutSettingsCard() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val layout = rememberPlayerLayout()
    AboutSectionCard(title = stringResource(R.string.pl_group_player)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            PlayerLayoutSliders(layout, MaterialTheme.colorScheme.onSurface)
            TextButton(
                onClick = {
                    layout.drafts.clear()
                    scope.launch { PlayerOpt.entries.forEach { prefs.setFloat(it.key, it.default) } }
                },
            ) { Text(stringResource(R.string.pl_reset)) }
        }
    }
}
