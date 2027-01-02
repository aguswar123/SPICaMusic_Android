package me.spica27.spicamusic.addons.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CancellationException
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Song
import timber.log.Timber
import java.util.Locale

internal sealed interface AnalysisState {
    data class Running(
        val percent: Int,
    ) : AnalysisState

    data class Done(
        val beat: SongBeat,
    ) : AnalysisState

    data class Failed(
        val message: String,
    ) : AnalysisState
}

/** Analyzes [song] as soon as it is picked. Null while no song is picked. */
@Composable
internal fun rememberAnalysis(song: Song?): AnalysisState? {
    val context = LocalContext.current.applicationContext
    var state by remember(song?.mediaStoreId) { mutableStateOf<AnalysisState?>(null) }
    LaunchedEffect(song?.mediaStoreId) {
        if (song == null) return@LaunchedEffect
        state = AnalysisState.Running(0)
        state =
            try {
                AnalysisState.Done(
                    AutoMixAnalyzer.analyze(context, song) { state = AnalysisState.Running(it) },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Also a missing native library or too little memory.
                Timber.tag("AutoMix").w(e, "analysis failed")
                AnalysisState.Failed(e.message ?: e.javaClass.simpleName)
            }
    }
    return state
}

@Composable
internal fun analysisText(
    song: Song,
    state: AnalysisState?,
): String =
    when (state) {
        is AnalysisState.Done ->
            stringResource(
                R.string.automix_test_analysis_done,
                song.displayName,
                String.format(Locale.US, "%.1f", state.beat.bpm),
                (state.beat.confidence * 100).toInt(),
                String.format(Locale.US, "%.1f", state.beat.tookMs / 1000.0),
            )
        is AnalysisState.Failed ->
            stringResource(R.string.automix_test_analysis_failed, song.displayName, state.message)
        else ->
            stringResource(
                R.string.automix_test_analysis_running,
                song.displayName,
                (state as? AnalysisState.Running)?.percent ?: 0,
            )
    }
