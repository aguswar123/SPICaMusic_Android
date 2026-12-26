package me.spica27.spicamusic.addons.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.albumpage.AlbumPageSavedCover
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.core.context.GlobalContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

// Far above every MediaStore id, so a custom picture never shares saved thumbnails with a song.
private const val CUSTOM_ID_BASE = 1L shl 52
private const val MAX_BYTES = 30 * 1024 * 1024
private const val MAX_SIDE = 3000

/**
 * The pictures, videos and logos the user chose for artists and albums. The app keeps its own display copy (so it still works
 * when the save folder is moved); the original file is also written to the user's folder.
 */
internal object ArtistArtworkStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keys = ConcurrentHashMap<String, String>()
    private lateinit var app: Context

    /** Master AND add-on switch. */
    var active by mutableStateOf(false)
        private set

    /** Key of artist -> time the picture was set. */
    private var saved by mutableStateOf(emptyMap<String, Long>())

    /** Key of artist -> time the name logo was set. */
    private var logos by mutableStateOf(emptyMap<String, Long>())

    /** Key of artist -> time the video was set. */
    private var videos by mutableStateOf(emptyMap<String, Long>())

    private fun dir() = File(app.filesDir, "artist_art")

    private fun logoDir() = File(app.filesDir, "artist_logo")

    private fun stamps(folder: File): Map<String, Long> =
        folder
            .listFiles()
            .orEmpty()
            .filter { !it.name.endsWith(".tmp") }
            .associate { it.name to it.lastModified() }

    /** null = no logo, show the name as text. */
    fun logoStamp(target: ArtworkTarget): Long? = if (!active || logos.isEmpty()) null else logos[key(target.identity)]

    fun logoFile(target: ArtworkTarget): File = File(logoDir(), key(target.identity))

    suspend fun applyLogo(
        target: ArtworkTarget,
        source: Uri,
    ) {
        val bytes =
            withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(source)?.use { it.readNBytesCompat(MAX_BYTES) }
                    ?: throw IOException("Cannot read")
            }
        applyLogo(target, bytes)
    }

    /** Saves [original] to the user's folder and shows it in place of the artist's name. */
    suspend fun applyLogo(
        target: ArtworkTarget,
        original: ByteArray,
    ): Unit =
        withContext(Dispatchers.IO) {
            val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(original, 0, original.size, info)
            val mime = info.outMimeType.orEmpty()
            val extension =
                when (mime) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    else -> throw IOException("Use a PNG or WebP picture with a clear background")
                }
            ArtworkFolder.save(app, target.folder, "logo", extension, mime, original)
            val key = key(target.identity)
            logoDir().mkdirs()
            val temp = File(logoDir(), "$key.tmp")
            temp.writeBytes(original)
            val file = File(logoDir(), key)
            if (!temp.renameTo(file)) throw IOException("Cannot save")
            logos = logos + (key to file.lastModified())
        }

    /** Back to the name as text. The file in the user's folder stays. */
    fun removeLogo(target: ArtworkTarget) {
        val key = key(target.identity)
        File(logoDir(), key).delete()
        logos = logos - key
    }

    fun key(name: String): String =
        keys.getOrPut(name) {
            MessageDigest.getInstance("SHA-1").digest(name.toByteArray()).joinToString("") { "%02x".format(it) }
        }

    /** Started once from App.onCreate (after Koin). */
    fun start(context: Context) {
        app = context.applicationContext
        ArtworkFolder.load(app)
        saved = stamps(dir())
        logos = stamps(logoDir())
        links = readLinks()
        videos = stamps(videoDir()) + stamps(linkDir())
        scope.launch {
            // Previews left over from earlier runs.
            deleteArtworkPreviews(app)
            // Videos saved by the earlier version still have the 10 second gap.
            videoDir().listFiles().orEmpty().filter { !it.name.endsWith(".tmp") }.forEach { file ->
                if (runCatching { VideoStartFix.apply(file) }.getOrDefault(false)) {
                    videos = videos + (file.name to file.lastModified())
                }
            }
            val manager = AddonManager(AddonPreferences(GlobalContext.get().get<PreferencesManager>()))
            manager.isActive(ArtworkAddon).collect { active = it }
        }
    }

    /** null = use the original picture. Reading this in a composable updates it on changes. */
    fun override(target: ArtworkTarget): MusicArtwork? {
        if (!active || saved.isEmpty()) return null
        val key = key(target.identity)
        val time = saved[key] ?: return null
        return MusicArtwork(
            mediaStoreId = CUSTOM_ID_BASE + key.take(10).toLong(16),
            path = File(dir(), key).path,
            size = time,
        )
    }

    /** Changes whenever some picture changes. For snapshotFlow. */
    fun pictureState(): Any = active to saved

    fun has(target: ArtworkTarget): Boolean = key(target.identity) in saved

    fun isCustom(artwork: MusicArtwork): Boolean = artwork.mediaStoreId >= CUSTOM_ID_BASE

    fun bytes(artwork: MusicArtwork): ByteArray? = runCatching { File(artwork.path).readBytes() }.getOrNull()

    /** A picture from the user's files. */
    suspend fun apply(
        target: ArtworkTarget,
        source: Uri,
    ) {
        val bytes =
            withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(source)?.use { it.readNBytesCompat(MAX_BYTES) }
                    ?: throw IOException("Cannot read")
            }
        apply(target, bytes)
    }

    /**
     * Saves [original] to the user's folder and makes it the picture and thumbnail of [target].
     * Returns the picture's width and height.
     */
    suspend fun apply(
        target: ArtworkTarget,
        original: ByteArray,
    ): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(original, 0, original.size, info)
            val mime = info.outMimeType.orEmpty()
            val extension =
                when (mime) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/jpeg" -> "jpg"
                    else -> throw IOException("Use a JPG, PNG or WebP picture")
                }
            // ImageDecoder also turns camera photos the right way up.
            val bitmap =
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(original))) { decoder, header, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val side = maxOf(header.size.width, header.size.height)
                    if (side > MAX_SIDE) {
                        decoder.setTargetSize(
                            maxOf(1, header.size.width * MAX_SIDE / side),
                            maxOf(1, header.size.height * MAX_SIDE / side),
                        )
                    }
                }
            ArtworkFolder.save(app, target.folder, "photo", extension, mime, original)
            removeVideo(target)
            setPicture(target, bitmap, bigCover = true)
            info.outWidth to info.outHeight
        }

    /**
     * Makes [bitmap] the picture and thumbnail of [target], then recycles it. With [bigCover] the
     * "Cover Album" or "Cover Artist" picture is made now too, not when its page is first opened.
     */
    private suspend fun setPicture(
        target: ArtworkTarget,
        bitmap: Bitmap,
        bigCover: Boolean,
    ) {
        val key = key(target.identity)
        dir().mkdirs()
        val file = File(dir(), key)
        val temp = File(dir(), "$key.tmp")
        temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        if (!temp.renameTo(file)) throw IOException("Cannot save")
        saved = saved + (key to file.lastModified())
        override(target)?.let { art ->
            val group = if (target.isAlbum) ThumbGroup.Album else ThumbGroup.Artist
            val px = ThumbRuntime.px(group)
            bytes(art)?.let { ThumbStore.encode(it, px) }?.let { ThumbStore.write(group, px, art, it) }
            if (bigCover) {
                val big = if (target.isAlbum) ThumbGroup.CoverAlbum else ThumbGroup.CoverArtist
                AlbumPageSavedCover.get(art, ThumbRuntime.px(big), big)
            }
        }
        ThumbRuntime.bump()
    }

    /** One video change at a time: saving a new one and moving old ones. */
    val videoLock = Mutex()

    fun videoDir() = File(app.filesDir, "artist_video")

    // One small text file per artist or album: where its video is in the user's folder.
    private fun linkDir() = File(app.filesDir, "artist_video_link")

    /** Key of artist -> address of the video in the user's folder. */
    var links = emptyMap<String, String>()
        private set

    private fun readLinks(): Map<String, String> =
        stamps(linkDir()).keys.associateWith { File(linkDir(), it).readText() }

    fun saveLink(
        key: String,
        uri: Uri,
    ) {
        linkDir().mkdirs()
        val temp = File(linkDir(), "$key.tmp")
        temp.writeText(uri.toString())
        val file = File(linkDir(), key)
        if (!temp.renameTo(file)) throw IOException("Cannot save")
        links = links + (key to uri.toString())
        // Only now is the older app copy not needed any more.
        File(videoDir(), key).delete()
        videos = videos + (key to file.lastModified())
    }

    /** null = no video. */
    fun videoStamp(target: ArtworkTarget): Long? = if (!active || videos.isEmpty()) null else videos[key(target.identity)]

    /** The video in the user's folder, or the app copy of a video saved by an earlier version. */
    fun videoUri(target: ArtworkTarget): Uri {
        val key = key(target.identity)
        return links[key]?.let { Uri.parse(it) } ?: Uri.fromFile(File(videoDir(), key))
    }

    private fun removeVideo(target: ArtworkTarget) {
        val key = key(target.identity)
        File(videoDir(), key).delete()
        File(linkDir(), key).delete()
        links = links - key
        videos = videos - key
    }

    /** A downloaded preview, or an MP4 from the user's files. */
    suspend fun applyVideo(
        target: ArtworkTarget,
        source: Uri,
    ) = installVideo(target) { temp ->
        val input = app.contentResolver.openInputStream(source) ?: throw IOException("Cannot read")
        input.use { from -> temp.outputStream().use { from.copyTo(it) } }
    }

    /**
     * Saves the video to the user's folder, shows it on the artist page and makes its first frame
     * the artist's picture and thumbnail.
     */
    private suspend fun installVideo(
        target: ArtworkTarget,
        fetch: suspend (File) -> Unit,
    ): Unit =
        withContext(Dispatchers.IO) {
            val key = key(target.identity)
            videoDir().mkdirs()
            val temp = File(videoDir(), "$key.tmp")
            try {
                fetch(temp)
                VideoStartFix.apply(temp)
                val retriever = MediaMetadataRetriever()
                val frame =
                    try {
                        retriever.setDataSource(temp.path)
                        retriever.getFrameAtTime(0)
                    } catch (e: RuntimeException) {
                        null
                    } finally {
                        retriever.release()
                    } ?: throw IOException("This phone cannot read that video. Try an H.264 one.")
                // Saved in the user's folder only: no second copy inside the app.
                videoLock.withLock {
                    val uri =
                        ArtworkFolder.saveVideo(app, target.folder) { out ->
                            temp.inputStream().use { it.copyTo(out) }
                        }
                    saveLink(key, uri)
                }
                setPicture(target, frame, bigCover = false)
            } finally {
                temp.delete()
            }
        }

    /** Back to the original picture. The file in the user's folder stays. */
    fun restore(target: ArtworkTarget) {
        val key = key(target.identity)
        File(dir(), key).delete()
        saved = saved - key
        removeVideo(target)
        ThumbRuntime.bump()
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = read(buffer)
            if (read < 0) return out.toByteArray()
            if (out.size() + read > limit) throw IOException("Picture is larger than 30 MB")
            out.write(buffer, 0, read)
        }
    }
}
