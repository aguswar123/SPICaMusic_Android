package me.spica27.spicamusic.addons.ai

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import me.spica27.spicamusic.dsp.InteractiveAudioTrackBufferSizeProvider
import me.spica27.spicamusic.player.api.IMusicPlayer

/** The second player. It plays the end of the outgoing song while the main player starts the next. */
@OptIn(UnstableApi::class)
internal class AutoMixDeck(
    context: Context,
    music: IMusicPlayer,
    album: String?,
) {
    private var dsp: AutoCloseable? = null

    val player: ExoPlayer =
        ExoPlayer
            .Builder(context, renderers(context, music, album))
            // The main player keeps the audio focus for both.
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            ).setUsePlatformDiagnostics(false)
            .build()

    fun release() {
        player.release()
        dsp?.close()
        dsp = null
    }

    // Same output setup as PlaybackService uses for the main player.
    private fun renderers(
        context: Context,
        music: IMusicPlayer,
        album: String?,
    ): DefaultRenderersFactory =
        object : DefaultRenderersFactory(context) {
            init {
                setExtensionRendererMode(EXTENSION_RENDERER_MODE_PREFER)
            }

            @OptIn(ExperimentalApi::class)
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                val output =
                    DefaultAudioSink
                        .Builder(context)
                        .setEnableFloatOutput(true)
                        .setEnableAudioOutputPlaybackParameters(true)
                        .setAudioOutputProvider(
                            AudioTrackAudioOutputProvider
                                .Builder(context)
                                .setMaxPlaybackSpeed(InteractiveAudioTrackBufferSizeProvider.MAX_PLAYBACK_SPEED)
                                .setAudioTrackBufferSizeProvider(InteractiveAudioTrackBufferSizeProvider())
                                .build(),
                        ).build()
                val (sink, handle) = music.createDeckSink(output, album)
                dsp = handle
                return sink
            }
        }
}
