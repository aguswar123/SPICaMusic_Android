package me.spica27.spicamusic.addons.ai

import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.player.api.IMusicPlayer
import me.spica27.spicamusic.player.api.PlayMode
import me.spica27.spicamusic.player.api.PlayerAction

/**
 * Plays two songs with the real player, just before their mix, and puts the old queue back
 * afterwards. Lives outside the screen so the restore finishes after the screen is closed.
 */
internal object AutoMixTestSession {
    enum class State { IDLE, LOADING, RUNNING, LOAD_FAILED, NO_MIX }

    private class Saved(
        val ids: List<String>,
        val currentId: String?,
        val positionMs: Long,
        val playing: Boolean,
        val mode: PlayMode,
    )

    private const val LEAD_MS = 5_000L

    val state = MutableStateFlow(State.IDLE)

    /** The report of the tested pair. Kept, because the next song's own mix replaces the latest one. */
    val result = MutableStateFlow<AutoMixReport?>(null)

    /** The plan expected for the running test. */
    var plan: AutoMixPlan? = null
        private set

    private val scope = MainScope()
    private var job: Job? = null
    private var saved: Saved? = null

    fun start(
        music: IMusicPlayer,
        first: Song,
        second: Song,
        settings: AutoMixSettings,
    ) {
        val previous = job
        state.value = State.LOADING
        job =
            scope.launch {
                previous?.cancelAndJoin()
                if (saved == null) {
                    saved =
                        Saved(
                            ids = music.currentTimelineItems.value.map { it.mediaId },
                            currentId = music.currentMediaItem.value?.mediaId,
                            positionMs = music.currentPosition,
                            playing = music.isPlaying.value,
                            mode = music.playMode.value,
                        )
                }
                AutoMixReport.latest.value = AutoMixReport()
                result.value = null
                plan = null
                val ids = listOf(first.mediaStoreId.toString(), second.mediaStoreId.toString())
                music.doAction(PlayerAction.Pause)
                // "Repeat one" would block the mix.
                music.doAction(PlayerAction.SetPlayMode(PlayMode.LOOP))
                music.doAction(PlayerAction.UpdateList(ids, ids[0], start = false))
                if (!awaitQueue(music, ids, ids[0])) {
                    state.value = State.LOAD_FAILED
                    return@launch
                }
                delay(500)
                val duration = music.currentDuration.value.takeIf { it > 0 } ?: first.duration
                val next = autoMixPlan(settings, duration, 0L, second.duration)
                plan = next
                if (next == null) {
                    state.value = State.NO_MIX
                    return@launch
                }
                music.doAction(PlayerAction.SeekTo((next.startMs - LEAD_MS).coerceAtLeast(0L)))
                music.doAction(PlayerAction.Play)
                state.value = State.RUNNING
                AutoMixReport.latest
                    .filter { it.outgoingId == ids[0] && it.incomingId == ids[1] }
                    .onEach { result.value = it }
                    .first { it.state == AutoMixReport.State.DONE || it.state == AutoMixReport.State.FAILED }
            }
    }

    /** Stops the test and puts the old queue, position and play mode back. */
    fun close(music: IMusicPlayer) {
        val previous = job
        job =
            scope.launch {
                previous?.cancelAndJoin()
                state.value = State.IDLE
                val old = saved ?: return@launch
                music.doAction(PlayerAction.Pause)
                music.doAction(PlayerAction.SetPlayMode(old.mode))
                music.doAction(PlayerAction.UpdateList(old.ids, old.currentId, start = false))
                if (old.ids.isNotEmpty() && awaitQueue(music, old.ids, old.currentId)) {
                    music.doAction(PlayerAction.SeekTo(old.positionMs))
                    if (old.playing) music.doAction(PlayerAction.Play)
                }
                // Kept until here, so a cancelled restore can run again.
                saved = null
            }
    }

    private suspend fun awaitQueue(
        music: IMusicPlayer,
        ids: List<String>,
        currentId: String?,
    ): Boolean =
        withTimeoutOrNull(5_000) {
            while (
                music.currentTimelineItems.value.map { it.mediaId } != ids ||
                (currentId != null && music.currentMediaItem.value?.mediaId != currentId)
            ) {
                delay(50)
            }
            true
        } ?: false
}
