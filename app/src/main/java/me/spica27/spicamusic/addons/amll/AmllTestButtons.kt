package me.spica27.spicamusic.addons.amll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.widget.LyricsDisplayMode
import me.spica27.spicamusic.ui.widget.LyricsDisplayOptions

/**
 * Temporary: two floating buttons to try the switching animation. To remove them, delete this file and
 * strings_amll_test.xml, and call AmllLyricsView from LyricsUI again.
 */
@Composable
internal fun AmllLyricsWithTestButtons(
    modifier: Modifier,
    lyric: List<LyricItem>,
    currentTimeProvider: () -> Long,
    displayMode: LyricsDisplayMode,
    options: LyricsDisplayOptions,
    onSeekToTime: (Long) -> Unit,
) {
    var translation by rememberSaveable { mutableStateOf(true) }
    var romanization by rememberSaveable { mutableStateOf(true) }
    Box(modifier) {
        AmllLyricsView(
            modifier = Modifier.fillMaxSize(),
            lyric = lyric,
            currentTimeProvider = currentTimeProvider,
            displayMode = displayMode,
            options = options,
            onSeekToTime = onSeekToTime,
            showTranslation = translation,
            showRomanization = romanization,
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = translation,
                onClick = { translation = !translation },
                label = { Text(stringResource(R.string.amll_test_translation)) },
            )
            FilterChip(
                selected = romanization,
                onClick = { romanization = !romanization },
                label = { Text(stringResource(R.string.amll_test_romanization)) },
            )
        }
    }
}
