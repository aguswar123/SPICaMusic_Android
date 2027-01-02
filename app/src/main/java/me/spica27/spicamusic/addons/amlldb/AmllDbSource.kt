package me.spica27.spicamusic.addons.amlldb

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.common.entity.LyricSource
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AmllDbResult(
    val source: LyricSource.Online,
    val autoPick: Boolean,
)

/** What the lyrics source dialog shows for this add-on. */
data class AmllDbState(
    val enabled: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val sources: List<LyricSource.Online> = emptyList(),
)

/** [failed] = something could not be downloaded, so the list may be incomplete. */
data class AmllDbSearch(
    val enabled: Boolean,
    val results: List<AmllDbResult> = emptyList(),
    val failed: Boolean = false,
)

/**
 * Downloads the amll-ttml-db index and lyric files and keeps them in app storage
 * (`files/amll_lyrics`), so a song that was fetched once also works offline.
 */
class AmllDbSource(
    context: Context,
    private val active: Flow<Boolean>,
) {
    private val dir = File(context.filesDir, "amll_lyrics")
    private val index = File(dir, "raw-lyrics-index.jsonl")
    private val writeLock = Mutex()

    suspend fun search(
        title: String,
        artist: String,
    ): AmllDbSearch {
        if (!active.first()) return AmllDbSearch(enabled = false)
        return withContext(Dispatchers.IO) {
            try {
                refreshIndex()
                val matches = index.useLines { AmllDbMatcher.match(it, title, artist) }
                val loaded =
                    coroutineScope {
                        matches.map { match -> async { load(match) } }.awaitAll()
                    }
                AmllDbSearch(
                    enabled = true,
                    results = loaded.filterNotNull().distinctBy { it.source.rawLyrics },
                    failed = loaded.any { it == null },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "AMLL TTML DB search failed")
                AmllDbSearch(enabled = true, failed = true)
            }
        }
    }

    /** Downloads the index once a day. An old copy is still used when offline. */
    private suspend fun refreshIndex() =
        writeLock.withLock {
            val age = System.currentTimeMillis() - index.lastModified()
            if (index.exists() && age in 0 until INDEX_MAX_AGE_MS) return@withLock
            try {
                download("$BASE/metadata/raw-lyrics-index.jsonl", index)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!index.exists()) throw e
                Timber.w(e, "Using the saved AMLL index")
            }
        }

    private suspend fun load(match: AmllDbMatch): AmllDbResult? {
        val entry = match.entry
        return try {
            val file = File(dir, entry.file)
            if (!file.exists()) download("$BASE/raw-lyrics/${entry.file}", file)
            val details =
                listOfNotNull(
                    entry.artists.joinToString(", ").ifBlank { null },
                    entry.platforms.joinToString(", ").ifBlank { null },
                    entry.albums.firstOrNull()?.ifBlank { null },
                    entry.author.ifBlank { null }?.let { "by $it" },
                ).joinToString(" · ")
            AmllDbResult(
                source =
                    LyricSource.Online(
                        id = 0,
                        title = entry.titles.firstOrNull() ?: entry.file,
                        subtitle = details,
                        album = entry.albums.firstOrNull().orEmpty(),
                        rawLyrics = file.readText(),
                        stableKey = "amll:${entry.file}",
                    ),
                autoPick = match.autoPick,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "AMLL lyric download failed: ${entry.file}")
            null
        }
    }

    /** Writes to a temporary file first, so a broken download never replaces a good file. */
    private suspend fun download(
        url: String,
        target: File,
    ) {
        dir.mkdirs()
        val part = File.createTempFile("download", ".part", dir)
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 15_000
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
            check(part.renameTo(target)) { "Could not save ${target.name}" }
        } finally {
            connection.disconnect()
            part.delete()
        }
    }

    private companion object {
        const val BASE = "https://raw.githubusercontent.com/amll-dev/amll-ttml-db/refs/heads/main"
        const val INDEX_MAX_AGE_MS = 24L * 60 * 60 * 1000
    }
}
