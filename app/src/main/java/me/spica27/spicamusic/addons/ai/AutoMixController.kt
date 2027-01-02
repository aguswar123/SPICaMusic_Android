package me.spica27.spicamusic.addons.ai

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.player.api.IMusicPlayer
import timber.log.Timber

/**
 * Crossfades into the next song. Just before the mix a second player takes over the outgoing song
 * at the same position, then the main player jumps to the next one, so the queue, notification and
 * UI stay with the main player. Runs on the main thread.
 */
@OptIn(UnstableApi::class)
class AutoMixController(
    private val context: Context,
    private val player: ExoPlayer,
    private val music: IMusicPlayer,
    private val preferences: PreferencesManager,
) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val restarts = MutableStateFlow(0)
    private var ownSeek = false

    /** How long the second player needs to make sound. Corrected after every mix. */
    private var startDelayMs = 120L

    fun start() {
        player.addListener(this)
        val addons = AddonManager(AddonPreferences(preferences))
        scope.launch {
            combine(
                addons.isActive(AutoMixAddon).distinctUntilChanged(),
                AutoMixStore(preferences).flow,
                restarts,
            ) { on, settings, _ -> on to settings }
                // A new value cancels the running mix, which then cleans up.
                .collectLatest { (on, settings) -> if (on) watch(settings) }
        }
    }

    fun release() {
        player.removeListener(this)
        scope.cancel()
    }

    // A seek, skip or new queue by the user ends the current mix.
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (ownSeek) return
        if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_REMOVE) restarts.value++
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        if (ownSeek) return
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) restarts.value++
    }

    private suspend fun watch(settings: AutoMixSettings) {
        var failed: String? = null
        while (true) {
            delay(200)
            val current = player.currentMediaItem ?: continue
            val next = nextItem() ?: continue
            val duration = player.duration
            val position = player.currentPosition
            if (!player.isPlaying || duration <= 0 || current.mediaId == failed) continue
            val plan = autoMixPlan(settings, duration, position, next.mediaMetadata.durationMs ?: 0L) ?: continue
            val lead = maxOf((settings.prepareSeconds * 1000).toLong(), duration - plan.startMs + 5_000)
            if (duration - position > lead) continue
            try {
                if (!mix(current, next.mediaId, plan, settings.fadeCurve)) failed = current.mediaId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "mix failed")
                report { it.copy(state = AutoMixReport.State.FAILED, error = e.toString()) }
                failed = current.mediaId
            }
        }
    }

    private fun nextItem(): MediaItem? {
        if (player.repeatMode == Player.REPEAT_MODE_ONE || music.pauseWhenCompletion.value) return null
        val index = player.nextMediaItemIndex
        if (index < 0) return null
        return player.getMediaItemAt(index).takeIf { it.mediaId != player.currentMediaItem?.mediaId }
    }

    /** Prepares the second player, waits for the start and fades. False when it could not mix. */
    private suspend fun mix(
        outgoing: MediaItem,
        incomingId: String,
        plan: AutoMixPlan,
        curve: Int,
    ): Boolean {
        val deck = AutoMixDeck(context, music, outgoing.mediaMetadata.albumTitle?.toString())
        val volume = player.volume
        var fading = false
        AutoMixReport.latest.value =
            AutoMixReport(AutoMixReport.State.PREPARING, outgoing.mediaId, incomingId, plan)
        try {
            val second = deck.player
            val from = plan.startMs + startDelayMs
            second.setMediaItem(outgoing, from)
            second.playbackParameters = player.playbackParameters
            second.volume = 0f
            second.prepare()

            while (player.currentPosition < plan.startMs) {
                // The queue or repeat mode changed: plan again.
                if (player.currentMediaItem?.mediaId != outgoing.mediaId || nextItem()?.mediaId != incomingId) return true
                if (second.playerError != null) return fail("load", second)
                delay((plan.startMs - player.currentPosition).coerceIn(5, 200))
            }
            if (!player.isPlaying) return true
            if (second.playbackState != Player.STATE_READY) return fail("not ready in time", second)

            second.play()
            var waited = 0
            while (!second.isPlaying || second.currentPosition <= from) {
                if (second.playerError != null || waited >= 100) return fail("did not start", second)
                delay(10)
                waited++
            }
            val behind = player.currentPosition - second.currentPosition
            startDelayMs = (startDelayMs + behind).coerceIn(0, 500)
            // The second player is a little ahead: let the main one catch up.
            if (behind < 0) delay(-behind)
            if (player.currentMediaItem?.mediaId != outgoing.mediaId || nextItem()?.mediaId != incomingId) return true

            fading = true
            second.volume = volume
            player.volume = 0f
            ownSeek = true
            try {
                player.seekTo(player.nextMediaItemIndex, 0L)
            } finally {
                ownSeek = false
            }
            Timber.tag(TAG).d("mix at ${plan.startMs} ms for ${plan.lengthMs} ms, start offset $behind ms")
            report { it.copy(state = AutoMixReport.State.MIXING, startOffsetMs = behind) }

            // Progress follows the incoming song, so pause and buffering hold the fade.
            while (player.currentPosition < plan.lengthMs) {
                val error = player.playerError
                if (error != null || player.currentMediaItem?.mediaId != incomingId) {
                    val what = "next song: " + (error?.errorCodeName ?: "changed during the mix")
                    report { it.copy(state = AutoMixReport.State.FAILED, error = what) }
                    break
                }
                val (out, into) = autoMixGains(player.currentPosition.toFloat() / plan.lengthMs, curve)
                second.volume = volume * out
                player.volume = volume * into
                val wanted = player.playWhenReady && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
                if (second.playWhenReady != wanted) second.playWhenReady = wanted
                delay(20)
            }
            if (AutoMixReport.latest.value.state == AutoMixReport.State.MIXING) {
                report { it.copy(state = AutoMixReport.State.DONE) }
            }
            return true
        } finally {
            // Left early without a result: a seek, skip, pause or queue change.
            report {
                if (it.state == AutoMixReport.State.PREPARING || it.state == AutoMixReport.State.MIXING) {
                    it.copy(state = AutoMixReport.State.CANCELLED)
                } else {
                    it
                }
            }
            if (fading) player.volume = volume
            deck.release()
        }
    }

    private fun report(change: (AutoMixReport) -> AutoMixReport) {
        AutoMixReport.latest.value = change(AutoMixReport.latest.value)
    }

    private fun fail(
        what: String,
        second: ExoPlayer,
    ): Boolean {
        Timber.tag(TAG).w(second.playerError, "second player: $what")
        val detail = second.playerError?.errorCodeName?.let { " ($it)" }.orEmpty()
        report { it.copy(state = AutoMixReport.State.FAILED, error = "second player: $what$detail") }
        return false
    }

    private companion object {
        const val TAG = "AutoMix"
    }
}
