package me.spica27.spicamusic.addons.betterlyrics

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
import me.spica27.spicamusic.common.entity.LyricSource
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** What is known about the playing song. */
data class BetterLyricsTrack(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val mediaStoreId: Long = 0L,
)

/** What the lyrics source dialog shows for this add-on. */
data class BetterLyricsState(
    val enabled: Boolean = false,
    val loading: Boolean = false,
    /** Network or server problem (not the same as "no lyrics"). */
    val failed: Boolean = false,
    val source: LyricSource.Online? = null,
)

/**
 * Asks the public Better Lyrics API without a key. It then only answers songs it already stored;
 * 401 and 404 both mean "not available". Found lyrics are kept in `files/better_lyrics`.
 */
class BetterLyricsSource(
    context: Context,
    private val active: Flow<Boolean>,
    /** The player does not carry the album name, so it is looked up in the library. */
    private val albumOf: suspend (Long) -> String?,
) {
    private val dir = File(context.filesDir, "better_lyrics")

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
                Timber.w(e, "Better Lyrics request failed")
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
        subtitle = listOf(track.artist, "betterlyrics.org").filter { it.isNotBlank() }.joinToString(" · "),
        album = track.album,
        rawLyrics = ttml,
        stableKey = "better:${cacheName(track)}",
    )

    /**
     * The server stores answers per title, artist, album and duration, so a few variants are tried:
     * everything, then without the album, then with the first artist only.
     */
    private suspend fun fetch(track: BetterLyricsTrack): String? {
        val artist = track.artist.takeUnless { it.contains("<unknown>", ignoreCase = true) }.orEmpty()
        val firstArtist = artist.split('/', ';', '&', ',').first().trim()
        val variants = listOf(artist to track.album, artist to "", firstArtist to "").distinct()
        for ((name, album) in variants) {
            currentCoroutineContext().ensureActive()
            request(track, name, album)?.let { return it }
        }
        return null
    }

    private fun request(
        track: BetterLyricsTrack,
        artist: String,
        album: String,
    ): String? {
        val url =
            Uri
                .parse("https://api.betterlyrics.org/getLyrics")
                .buildUpon()
                .appendQueryParameter("s", track.title)
                .appendQueryParameter("a", artist)
                .apply {
                    if (album.isNotBlank()) appendQueryParameter("al", album)
                    if (track.durationMs > 0) appendQueryParameter("d", ((track.durationMs + 500) / 1000).toString())
                }.build()
        val connection = URL(url.toString()).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "SPICaMusic (github.com/aguswar123/SPICaMusic_Android)")
            return when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    Json
                        .parseToJsonElement(body)
                        .jsonObject["ttml"]
                        ?.jsonPrimitive
                        ?.content
                        ?.takeIf { "<tt" in it }
                }
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_NOT_FOUND -> null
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
}
