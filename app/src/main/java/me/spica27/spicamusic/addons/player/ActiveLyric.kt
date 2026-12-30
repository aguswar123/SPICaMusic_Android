package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.findPlayingIndex
import me.spica27.spicamusic.common.entity.getSentenceContent
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.viewmodel.koinActivityViewModel

/** The line being sung, same source and masking as the app's MiniLyric. */
@Composable
internal fun rememberActiveLyric(): String {
    val viewModel: LyricsViewModel = koinActivityViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var time by remember { mutableLongStateOf(0L) }
    val live = LocalPlayerLive.current
    LaunchedEffect(viewModel, live) {
        do {
            time = viewModel.getCurrentPositionMs()
            delay(100)
        } while (live)
    }
    val lyrics = uiState.displayed?.items
    if (lyrics.isNullOrEmpty()) {
        return if (uiState.isLoading) "…" else stringResource(R.string.pl_no_lyrics)
    }
    val index =
        if (uiState.displayed?.isSynced == true) {
            val found = lyrics.findPlayingIndex(time + uiState.lyricsOffsetMs)
            if (found == Int.MAX_VALUE) 0 else found
        } else {
            0
        }
    return when (val item = lyrics.getOrNull(index)) {
        is LyricItem.NormalLyric -> item.content
        is LyricItem.WordsLyric ->
            if (item.words.none { it.obscene }) {
                item.getSentenceContent()
            } else {
                item.words.joinToString("") { word ->
                    if (word.obscene) {
                        word.content.map { if (it.isWhitespace()) it else '*' }.joinToString("")
                    } else {
                        word.content
                    }
                }
            }
        null -> ""
    }
}
