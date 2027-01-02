package me.spica27.spicamusic.addons.lyricsplus

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.spica27.spicamusic.addons.betterlyrics.BetterLyricsState
import me.spica27.spicamusic.addons.betterlyrics.BetterLyricsTrack
import me.spica27.spicamusic.common.entity.LyricSource
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Asks public LyricsPlus (YouLy+) servers for TTML. No key is sent.
 * Found lyrics are kept in `files/lyrics_plus`. Track and state types are shared with Better Lyrics.
 */
class LyricsPlusSource(
    context: Context,
    private val active: Flow<Boolean>,
    /** The player does not carry the album name, so it is looked up in the library. */
    private val albumOf: suspend (Long) -> String?,
) {
    private val dir = File(context.filesDir, "lyrics_plus")

    suspend fun search(playing: BetterLyricsTrack): BetterLyricsState {
        if (!active.first()) return BetterLyricsState()
        if (playing.title.isBlank()) return BetterLyricsState(enabled = true)
        return withContext(Dispatchers.IO) {
            try {
                val album = playing.album.ifBlank { albumOf(playing.mediaStoreId).orEmpty() }
                val track = playing.copy(album = album)
                val file = File(dir, cacheName(track))
                val ttml =
                    if (file.exists()) {
                        file.readText()
                    } else {
                        fetch(track)?.also { save(file, it) }
                    }
                BetterLyricsState(enabled = true, source = ttml?.let { source(track, it) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "LyricsPlus request failed")
                BetterLyricsState(enabled = true, failed = true)
            }
        }
    }

    private fun source(
        track: BetterLyricsTrack,
        ttml: String,
    ) = LyricSource.Online(
        id = 0,
        title = track.title,
        subtitle = listOf(track.artist, "LyricsPlus").filter { it.isNotBlank() }.joinToString(" · "),
        album = track.album,
        rawLyrics = ttml,
        stableKey = "lyricsplus:${cacheName(track)}",
    )

    /** The second server is only asked when the first one cannot be reached or is failing. */
    private suspend fun fetch(track: BetterLyricsTrack): String? {
        var error: Exception? = null
        for (host in HOSTS) {
            currentCoroutineContext().ensureActive()
            try {
                return request(host, track)
            } catch (e: Exception) {
                Timber.w(e, "LyricsPlus server failed: $host")
                error = e
            }
        }
        throw error ?: IllegalStateException("No LyricsPlus server")
    }

    /** Null = the server answered that it has no lyrics. */
    private fun request(
        host: String,
        track: BetterLyricsTrack,
    ): String? {
        val artist = track.artist.takeUnless { it.contains("<unknown>", ignoreCase = true) }.orEmpty()
        val url =
            Uri
                .parse("$host/v1/ttml/get")
                .buildUpon()
                .appendQueryParameter("title", track.title)
                .appendQueryParameter("artist", artist)
                .apply {
                    if (track.album.isNotBlank()) appendQueryParameter("album", track.album)
                    if (track.durationMs > 0) {
                        appendQueryParameter("duration", ((track.durationMs + 500) / 1000).toString())
                    }
                }.build()
        val connection = URL(url.toString()).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 12_000
            connection.setRequestProperty("User-Agent", "SPICaMusic (github.com/aguswar123/SPICaMusic_Android)")
            return when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }.trim()
                    // Either the TTML itself or JSON with a "ttml" field.
                    val ttml =
                        if (body.startsWith("<")) {
                            body
                        } else {
                            Json
                                .parseToJsonElement(body)
                                .jsonObject["ttml"]
                                ?.jsonPrimitive
                                ?.content
                        }
                    ttml?.takeIf { "<tt" in it }
                }
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> error("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun save(
        file: File,
        ttml: String,
    ) {
        dir.mkdirs()
        val part = File(dir, "${file.name}.part")
        part.writeText(ttml)
        if (!part.renameTo(file)) part.delete()
    }

    private fun cacheName(track: BetterLyricsTrack): String {
        val key = listOf(track.title, track.artist, track.album, track.durationMs / 1000).joinToString("\n")
        val hash = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
        return hash.joinToString("") { "%02x".format(it) } + ".ttml"
    }

    private companion object {
        val HOSTS = listOf("https://lyricsplus.prjktla.my.id", "https://lyricsplus.prjktla.workers.dev")
    }
}
