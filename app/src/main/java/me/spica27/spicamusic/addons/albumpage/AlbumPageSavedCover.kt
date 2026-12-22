package me.spica27.spicamusic.addons.albumpage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.ArtworkLoader
import me.spica27.spicamusic.artwork.MusicArtwork
import timber.log.Timber
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/**
 * The saved "Cover Album" picture of an album. When it is not built yet it is made from the
 * original once. Such a copy is kept in its own subfolder, so it does not make the automatic
 * thumbnail build think the whole group was built. An empty file means "no artwork".
 */
internal object AlbumPageSavedCover {
    private val gate = Mutex()

    private fun onDemand(built: File) = File(File(built.parentFile, "ondemand"), built.name)

    /** The saved picture if there is one already. */
    fun peek(
        artwork: MusicArtwork,
        px: Int,
    ): File? {
        val built = ThumbStore.file(ThumbGroup.CoverAlbum, px, artwork)
        return built.takeIf { it.exists() } ?: onDemand(built).takeIf { it.exists() }
    }

    /** The saved picture, made now if needed. null = it could not be made. */
    suspend fun get(
        artwork: MusicArtwork,
        px: Int,
    ): File? =
        withContext(Dispatchers.IO) {
            // The cover and its blur ask at the same time: only one of them reads the original.
            gate.withLock {
                peek(artwork, px) ?: make(artwork, px)
            }
        }

    private suspend fun make(
        artwork: MusicArtwork,
        px: Int,
    ): File? =
        try {
            ArtworkLoader.musicFetcher?.let { fetcher ->
                val bytes = fetcher.loadArtworkBytes(artwork)
                val data = bytes?.let { ThumbStore.encode(it, px) } ?: ByteArray(0)
                val target = onDemand(ThumbStore.file(ThumbGroup.CoverAlbum, px, artwork))
                target.parentFile?.mkdirs()
                val temp = File(target.parentFile, target.name + ".tmp")
                temp.writeBytes(data)
                if (temp.renameTo(target)) target else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Saved cover failed: %s", artwork)
            null
        }
}
