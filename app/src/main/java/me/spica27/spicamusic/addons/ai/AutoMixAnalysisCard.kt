package me.spica27.spicamusic.addons.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        val analysis: SongAnalysis,
    ) : AnalysisState

    data class Failed(
        val message: String,
    ) : AnalysisState
}

/** Analyzes [song] as soon as it is picked. Null while no song is picked. */
@Composable
internal fun rememberAnalysis(song: Song?): AnalysisState? {
    val context = LocalContext.current.applicationContext
    // A finished download or a deleted model analyzes again.
    val model by AutoMixModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AutoMixModel.refresh(context) }
    val hasModel = model == AutoMixModel.State.Ready
    var state by remember(song?.mediaStoreId) { mutableStateOf<AnalysisState?>(null) }
    LaunchedEffect(song?.mediaStoreId, hasModel) {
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
        is AnalysisState.Done -> {
            val analysis = state.analysis
            listOf(
                song.displayName,
                beatNetLine(analysis.beatNet),
                beatThisLine(analysis.beatThis),
                stringResource(R.string.automix_test_decode_time, seconds(analysis.decodeMs)),
            ).joinToString("\n")
        }
        is AnalysisState.Failed ->
            stringResource(R.string.automix_test_analysis_failed, song.displayName, state.message)
        else ->
            stringResource(
                R.string.automix_test_analysis_running,
                song.displayName,
                (state as? AnalysisState.Running)?.percent ?: 0,
            )
    }

@Composable
private fun beatNetLine(timed: Timed<SongBeat>): String {
    val beat = timed.result.getOrNull()
    return if (beat != null) {
        stringResource(
            R.string.automix_test_beatnet,
            String.format(Locale.US, "%.1f", beat.bpm),
            (beat.confidence * 100).toInt(),
            seconds(timed.tookMs),
        )
    } else {
        stringResource(R.string.automix_test_analysis_failed, "BeatNet", message(timed.result))
    }
}

@Composable
private fun beatThisLine(timed: Timed<BeatGrid>?): String {
    if (timed == null) return stringResource(R.string.automix_test_beatthis_missing)
    val grid = timed.result.getOrNull()
    return if (grid != null) {
        stringResource(
            R.string.automix_test_beatthis,
            String.format(Locale.US, "%.1f", grid.bpm),
            grid.beats.size,
            grid.regularPercent,
            seconds(timed.tookMs),
        )
    } else {
        stringResource(R.string.automix_test_analysis_failed, "Beat This!", message(timed.result))
    }
}

private fun message(result: Result<*>): String =
    result.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }.orEmpty()

private fun seconds(ms: Long): String = String.format(Locale.US, "%.1f", ms / 1000.0)
