// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import kotlin.math.roundToInt

/** Everything that can be set about the Coda player, in one place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodaSettingsSheet(onDismiss: () -> Unit) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()

    fun save(
        key: Preferences.Key<Int>,
        value: Int,
    ) {
        scope.launch { prefs.setInt(key, value) }
    }

    // No shade, so a layout change can be seen behind the sheet.
    ModalBottomSheet(onDismissRequest = onDismiss, scrimColor = Color.Transparent) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.coda_player_settings), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.coda_player_style), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { save(CodaStyleKey, 0) },
                    label = { Text(stringResource(R.string.coda_style_stemfy)) },
                )
                FilterChip(selected = true, onClick = {}, label = { Text(stringResource(R.string.coda_style_coda)) })
            }
            // The stored flags say what is switched off.
            CodaSwitch(R.string.coda_setting_playlist, !rememberCodaPlaylistHidden()) {
                save(CodaHidePlaylistKey, if (it) 0 else 1)
            }

            CodaChoice(R.string.coda_cover_mode, CodaCoverMode, listOf(R.string.coda_cover_normal, R.string.coda_cover_full)) {
                save(CodaCoverMode.key, it)
            }
            CodaChoice(R.string.coda_cover_animation, CodaCoverAnimation, listOf(R.string.coda_off, R.string.coda_on)) {
                save(CodaCoverAnimation.key, it)
            }
            val page =
                listOf(
                    R.string.coda_layout_title to CodaTitleMove,
                    R.string.coda_layout_progress to CodaProgressMove,
                    R.string.coda_layout_volume to CodaVolumeMove,
                    R.string.coda_size_title to CodaTitleSize,
                    R.string.coda_size_artist to CodaArtistSize,
                    R.string.coda_paused_cover to CodaPausedCover,
                    R.string.coda_cover_radius to CodaCoverRadius,
                    R.string.coda_circle_opacity to CodaCircle,
                    R.string.coda_button_size to CodaButtonSize,
                    R.string.coda_icon_size to CodaIconSize,
                    R.string.coda_button_gap to CodaButtonGap,
                    R.string.coda_side_padding to CodaSidePadding,
                )
            val head =
                listOf(
                    R.string.coda_header_move to CodaHeaderMove,
                    R.string.coda_header_cover to CodaHeaderCover,
                    R.string.coda_size_title to CodaHeaderTitleSize,
                    R.string.coda_size_artist to CodaHeaderArtistSize,
                    R.string.coda_cover_radius to CodaHeaderRadius,
                )
            listOf(R.string.coda_page_player to page, R.string.coda_page_header to head).forEach { (title, numbers) ->
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                numbers.forEach { (label, number) -> CodaSlide(label, number) { save(number.key, it) } }
                TextButton(onClick = { numbers.forEach { save(it.second.key, it.second.default) } }) {
                    Text(stringResource(R.string.coda_layout_reset))
                }
            }

            Text(stringResource(R.string.coda_setting_lyrics), style = MaterialTheme.typography.titleSmall)
            CodaSwitch(R.string.coda_translation, !rememberCodaFlag(CodaNoTranslationKey)) {
                save(CodaNoTranslationKey, if (it) 0 else 1)
            }
            CodaSwitch(R.string.coda_romanization, !rememberCodaFlag(CodaNoRomanKey)) {
                save(CodaNoRomanKey, if (it) 0 else 1)
            }
            CodaSwitch(R.string.coda_parts_player, rememberCodaFlag(CodaPartsPlayerKey)) {
                save(CodaPartsPlayerKey, if (it) 1 else 0)
            }
            CodaSwitch(R.string.coda_parts_lyrics, rememberCodaFlag(CodaPartsLyricsKey)) {
                save(CodaPartsLyricsKey, if (it) 1 else 0)
            }
            CodaSwitch(R.string.coda_auto_hide, !rememberCodaFlag(CodaNoAutoHideKey)) {
                save(CodaNoAutoHideKey, if (it) 0 else 1)
            }
            CodaSwitch(R.string.coda_singer_header, rememberCodaFlag(CodaSingersKey)) {
                save(CodaSingersKey, if (it) 1 else 0)
            }
            if (rememberCodaFlag(CodaSingersKey)) {
                val singerSizes =
                    listOf(
                        R.string.coda_singer_cover to CodaSingerCoverSize,
                        R.string.coda_singer_artist to CodaSingerArtistSize,
                        R.string.coda_singer_title_move to CodaSingerTitleMove,
                        R.string.coda_singer_dim to CodaSingerDim,
                        R.string.coda_singer_glow_strength to CodaSingerGlowStrength,
                        R.string.coda_singer_glow_radius to CodaSingerGlowRadius,
                        R.string.coda_singer_title_text to CodaSingerTitleText,
                        R.string.coda_singer_title_alpha to CodaSingerTitleAlpha,
                        R.string.coda_singer_title_weight to CodaSingerTitleWeight,
                        R.string.coda_singer_name_text to CodaSingerNameText,
                        R.string.coda_singer_name_alpha to CodaSingerNameAlpha,
                        R.string.coda_singer_name_weight to CodaSingerNameWeight,
                        R.string.coda_singer_outline_alpha to CodaSingerOutlineAlpha,
                        R.string.coda_singer_outline_width to CodaSingerOutlineWidth,
                    )
                CodaChoice(
                    R.string.coda_singer_style,
                    CodaSingerStyle,
                    listOf(
                        R.string.coda_singer_style_current,
                        R.string.coda_singer_style_mix,
                        R.string.coda_singer_style_arc,
                        R.string.coda_singer_style_stack,
                    ),
                ) { save(CodaSingerStyle.key, it) }
                val adjust =
                    when (rememberCoda(CodaSingerStyle)) {
                        2 ->
                            listOf(
                                R.string.coda_singer_arc_spacing to CodaSingerArcSpacing,
                                R.string.coda_singer_arc_curve to CodaSingerArcCurve,
                            )
                        3 -> listOf(R.string.coda_singer_stack_spacing to CodaSingerStackSpacing)
                        else -> emptyList()
                    }
                adjust.forEach { (label, number) -> CodaSlide(label, number) { save(number.key, it) } }
                val cast = rememberCodaCast()
                var picking by remember { mutableStateOf(false) }
                if (picking) CodaVoiceDialog(cast) { picking = false }
                TextButton(onClick = { picking = true }, enabled = cast.voices.isNotEmpty() || cast.hasBackground) {
                    Text(stringResource(R.string.coda_singer_pick))
                }
                CodaSwitch(R.string.coda_singer_glow, rememberCoda(CodaSingerGlow) == 1) {
                    save(CodaSingerGlow.key, if (it) 1 else 0)
                }
                singerSizes.forEach { (label, number) -> CodaSlide(label, number) { save(number.key, it) } }
                TextButton(onClick = { (adjust + singerSizes).forEach { save(it.second.key, it.second.default) } }) {
                    Text(stringResource(R.string.coda_layout_reset))
                }
            }
            CodaSlide(R.string.coda_lyrics_progress, CodaLyricsProgressMove) { save(CodaLyricsProgressMove.key, it) }
            TextButton(onClick = { save(CodaLyricsProgressMove.key, CodaLyricsProgressMove.default) }) {
                Text(stringResource(R.string.coda_layout_reset))
            }
            CodaChoice(
                R.string.coda_header_align,
                CodaHeaderAlign,
                listOf(R.string.coda_align_left, R.string.coda_align_center, R.string.coda_align_right),
            ) { save(CodaHeaderAlign.key, it) }
            CodaChoice(R.string.coda_play_from, CodaPlayFromTag, listOf(R.string.coda_from_bar, R.string.coda_from_tag)) {
                save(CodaPlayFromTag.key, it)
            }
            if (!state.lyricsSuppressed) {
                val offset = state.lyricsOffsetMs
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.coda_setting_timing), Modifier.weight(1f))
                    Text("%+.1f s".format(offset / 1000f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { lyrics.updateOffset(offset + 500) }) {
                        Text(stringResource(R.string.coda_setting_sooner))
                    }
                    TextButton(onClick = { lyrics.updateOffset(offset - 500) }) {
                        Text(stringResource(R.string.coda_setting_later))
                    }
                    TextButton(onClick = { lyrics.updateOffset(0L) }) { Text(stringResource(R.string.coda_setting_reset)) }
                }
            }
        }
    }
}

@Composable
private fun CodaSlide(
    label: Int,
    number: CodaNumber,
    onChange: (Int) -> Unit,
) {
    val value = rememberCoda(number)
    Row(Modifier.fillMaxWidth()) {
        Text(stringResource(label), Modifier.weight(1f))
        Text(value.toString())
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.roundToInt()) },
        valueRange = number.range.first.toFloat()..number.range.last.toFloat(),
    )
}

/** One of a few named values, numbered from 0. */
@Composable
private fun CodaChoice(
    label: Int,
    number: CodaNumber,
    names: List<Int>,
    onChange: (Int) -> Unit,
) {
    val value = rememberCoda(number)
    Text(stringResource(label))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, name ->
            FilterChip(selected = value == i, onClick = { onChange(i) }, label = { Text(stringResource(name)) })
        }
    }
}

@Composable
private fun CodaSwitch(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
