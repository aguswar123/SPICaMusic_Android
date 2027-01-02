package me.spica27.spicamusic.addons.ai

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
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
 * Crossfades into the next song with two players that take turns. The outgoing song stays on its
 * own player and is never restarted. The next song starts on the other player, which then becomes
 * the session's player, so the queue, notification and UI follow it. Runs on the main thread.
 */
@OptIn(UnstableApi::class)
class AutoMixController(
    first: ExoPlayer,
    second: ExoPlayer,
    private val music: IMusicPlayer,
    private val preferences: PreferencesManager,
    private val onSwitch: (ExoPlayer) -> Unit,
) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val restarts = MutableStateFlow(0)

    /** The session's player, and the one that waits for the next mix. */
    private var active = first
    private var standby = second
    private var activeDeck = 0
    private var released = false

    fun start() {
        active.addListener(this)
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
        released = true
        active.removeListener(this)
        scope.cancel()
    }

    // A seek, skip or new queue by the user ends the current mix.
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_REMOVE) restarts.value++
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) restarts.value++
    }

    private suspend fun watch(settings: AutoMixSettings) {
        var failed: String? = null
        while (true) {
            delay(200)
            val current = active.currentMediaItem ?: continue
            val next = nextItem() ?: continue
            val duration = active.duration
            val position = active.currentPosition
            if (!active.isPlaying || duration <= 0 || current.mediaId == failed) continue
            val plan = autoMixPlan(settings, duration, position, next.mediaMetadata.durationMs ?: 0L) ?: continue
            val lead = maxOf((settings.prepareSeconds * 1000).toLong(), duration - plan.startMs + 5_000)
            if (duration - position > lead) continue
            try {
                if (!mix(current, next, plan, settings.fadeCurve)) failed = current.mediaId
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
        if (active.repeatMode == Player.REPEAT_MODE_ONE || music.pauseWhenCompletion.value) return null
        val index = active.nextMediaItemIndex
        if (index < 0) return null
        return active.getMediaItemAt(index).takeIf { it.mediaId != active.currentMediaItem?.mediaId }
    }

    /** Loads the whole queue into the waiting player, paused at the start of the next song. */
    private fun prepareStandby(nextIndex: Int) {
        val items = List(active.mediaItemCount) { active.getMediaItemAt(it) }
        standby.playWhenReady = false
        standby.volume = 0f
        standby.setMediaItems(items, nextIndex, 0L)
        standby.setShuffleOrder(DefaultShuffleOrder(shuffleOrder(), System.nanoTime()))
        standby.shuffleModeEnabled = active.shuffleModeEnabled
        standby.repeatMode = active.repeatMode
        standby.playlistMetadata = active.playlistMetadata
        standby.playbackParameters = active.playbackParameters
        standby.skipSilenceEnabled = active.skipSilenceEnabled
        standby.prepare()
    }

    /** The shuffle order of the queue, so it stays the same after the swap. */
    private fun shuffleOrder(): IntArray {
        val timeline = active.currentTimeline
        val order = IntArray(timeline.windowCount)
        var index = timeline.getFirstWindowIndex(true)
        for (i in order.indices) {
            order[i] = index
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
        }
        return order
    }

    private fun idle(deck: ExoPlayer) {
        deck.playWhenReady = false
        deck.stop()
        deck.clearMediaItems()
        deck.pauseAtEndOfMediaItems = false
        deck.volume = 1f
    }

    /** Makes the waiting player the session's player. The old one keeps playing its song. */
    private fun swap() {
        val old = active
        val new = standby
        old.removeListener(this)
        // Stop at the end of this song instead of going on to the next.
        old.pauseAtEndOfMediaItems = true
        // Move the audio focus: drop it first, so the old player is not told to pause.
        val attributes = old.audioAttributes
        old.setAudioAttributes(attributes, false)
        new.setAudioAttributes(attributes, true)
        activeDeck = 1 - activeDeck
        active = new
        standby = old
        music.setActiveDeck(activeDeck)
        onSwitch(new)
        new.addListener(this)
    }

    /** Prepares the next song, waits for the start and fades. False when it could not mix. */
    private suspend fun mix(
        outgoing: MediaItem,
        incoming: MediaItem,
        plan: AutoMixPlan,
        curve: Int,
    ): Boolean {
        val volume = active.volume
        var swapped = false
        val incomingDeck = 1 - activeDeck
        val outgoingDeck = activeDeck
        val incomingFrames = music.handoverFrames(incomingDeck)
        val outgoingFrames = music.handoverFrames(outgoingDeck)
        AutoMixReport.latest.value =
            AutoMixReport(AutoMixReport.State.PREPARING, outgoing.mediaId, incoming.mediaId, plan)
        fun queueChanged() =
            active.currentMediaItem?.mediaId != outgoing.mediaId || nextItem()?.mediaId != incoming.mediaId
        try {
            val nextIndex = active.nextMediaItemIndex
            val count = active.mediaItemCount
            val repeat = active.repeatMode
            val shuffle = active.shuffleModeEnabled
            music.setDeckAlbum(1 - activeDeck, incoming.mediaMetadata.albumTitle?.toString())
            // Set before loading, so the first buffered audio of the next song already has low bass.
            equalize(1 - activeDeck, autoMixBands(0f).second)
            prepareStandby(nextIndex)

            while (active.currentPosition < plan.startMs) {
                // The queue or a mode changed: plan again.
                if (queueChanged() || active.mediaItemCount != count || active.repeatMode != repeat ||
                    active.shuffleModeEnabled != shuffle || active.nextMediaItemIndex != nextIndex
                ) {
                    return true
                }
                if (standby.playerError != null) return fail("load", standby)
                delay((plan.startMs - active.currentPosition).coerceIn(5, 200))
            }
            if (!active.isPlaying) return true
            if (standby.playbackState != Player.STATE_READY) return fail("not ready in time", standby)

            standby.playbackParameters = active.playbackParameters
            val startedAt = active.currentPosition
            standby.play()
            var waited = 0
            while (!standby.isPlaying) {
                if (standby.playerError != null || waited >= 100) return fail("did not start", standby)
                delay(10)
                waited++
            }
            if (!active.isPlaying || queueChanged()) return true
            val startDelay = active.currentPosition - startedAt

            swap()
            swapped = true
            report { it.copy(state = AutoMixReport.State.MIXING, startDelayMs = startDelay) }

            // Progress follows the incoming song, so pause and buffering hold the fade.
            while (active.currentPosition < plan.lengthMs) {
                val error = active.playerError
                if (error != null || active.currentMediaItem?.mediaId != incoming.mediaId) {
                    val what = "next song: " + (error?.errorCodeName ?: "changed during the mix")
                    report { it.copy(state = AutoMixReport.State.FAILED, error = what) }
                    break
                }
                val progress = active.currentPosition.toFloat() / plan.lengthMs
                val (out, into) = autoMixGains(progress, curve)
                val (outBands, inBands) = autoMixBands(progress)
                equalize(outgoingDeck, outBands)
                equalize(incomingDeck, inBands)
                standby.volume = volume * out
                active.volume = volume * into
                // The old song pauses and resumes with the new one. Never restart it at its end:
                // that would move on to its next song.
                val wanted = active.playWhenReady &&
                    active.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
                if (standby.playWhenReady != wanted && standby.duration - standby.currentPosition > 200) {
                    standby.playWhenReady = wanted
                }
                delay(20)
            }
            if (AutoMixReport.latest.value.state == AutoMixReport.State.MIXING) {
                val bass =
                    music.handoverFrames(incomingDeck) > incomingFrames &&
                        music.handoverFrames(outgoingDeck) > outgoingFrames
                report { it.copy(state = AutoMixReport.State.DONE, bassSwap = bass) }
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
            if (swapped) active.volume = volume
            // Not while the service is shutting down and both players are released.
            if (!released) idle(standby)
            // Back to the normal sound on both players.
            val flat = AutoMixBands(0f, 0f, 0f)
            equalize(incomingDeck, flat)
            equalize(outgoingDeck, flat)
        }
    }

    private fun equalize(
        deck: Int,
        bands: AutoMixBands,
    ) {
        music.setDeckHandoverEq(deck, bands.low, bands.mid, bands.high)
    }

    private fun report(change: (AutoMixReport) -> AutoMixReport) {
        AutoMixReport.latest.value = change(AutoMixReport.latest.value)
    }

    private fun fail(
        what: String,
        deck: ExoPlayer,
    ): Boolean {
        Timber.tag(TAG).w(deck.playerError, "second player: $what")
        val detail = deck.playerError?.errorCodeName?.let { " ($it)" }.orEmpty()
        report { it.copy(state = AutoMixReport.State.FAILED, error = "second player: $what$detail") }
        return false
    }

    private companion object {
        const val TAG = "AutoMix"
    }
}
