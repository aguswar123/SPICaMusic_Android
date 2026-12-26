package me.spica27.spicamusic.addons.artwork

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.io.DataInputStream
import java.io.File

internal data class VideoMoveState(
    val running: Boolean,
    val done: Int,
    val total: Int,
    val moved: Int,
    val kept: Int,
)

/**
 * Moves videos of earlier versions to the user's folder. An app copy is deleted only after the
 * folder holds exactly the same bytes; on any problem it stays in the app.
 */
internal object VideoMove {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var state by mutableStateOf<VideoMoveState?>(null)
        private set

    fun start(
        context: Context,
        targets: suspend () -> List<ArtworkTarget>,
    ) {
        if (state?.running == true) return
        state = VideoMoveState(true, 0, 0, 0, 0)
        val app = context.applicationContext
        scope.launch {
            try {
                run(app, targets())
            } catch (e: Exception) {
                Timber.w(e, "Moving videos failed")
            } finally {
                state = state?.copy(running = false)
            }
        }
    }

    private suspend fun run(
        context: Context,
        targets: List<ArtworkTarget>,
    ) {
        val store = ArtistArtworkStore
        val byKey = targets.associateBy { store.key(it.identity) }
        val copies =
            store.videoDir().listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(".tmp") }
        val folder = ArtworkFolder.videos(context) ?: return
        var moved = 0
        copies.forEachIndexed { index, copy ->
            state = VideoMoveState(true, index + 1, copies.size, moved, index - moved)
            val target = byKey[copy.name] ?: return@forEachIndexed
            val name = ArtworkFolder.safeName(target.folder.last())
            // Two names that end up in one folder would overwrite each other: keep those in the app.
            val shared =
                byKey.any { (key, other) ->
                    key != copy.name &&
                        other.isAlbum == target.isAlbum &&
                        ArtworkFolder.safeName(other.folder.last()).equals(name, ignoreCase = true) &&
                        (File(store.videoDir(), key).exists() || key in store.links)
                }
            if (shared) return@forEachIndexed
            val ok =
                runCatching {
                    store.videoLock.withLock {
                        if (!copy.exists()) return@withLock false
                        val linked = store.links[copy.name]?.let { Uri.parse(it) }
                        if (linked != null && readable(context, linked)) {
                            // A newer video already plays from the folder.
                            copy.delete()
                        } else {
                            val found =
                                folder
                                    .filter { it.isAlbum == target.isAlbum && it.folder.equals(name, ignoreCase = true) }
                                    .filter { it.bytes == copy.length() }
                                    .mapNotNull { ArtworkFolder.uriOf(context, it.id) }
                                    .firstOrNull { same(context, copy, it) }
                            val uri =
                                found
                                    ?: ArtworkFolder.saveVideo(context, target.folder) { out ->
                                        copy.inputStream().use { it.copyTo(out) }
                                    }
                            if (!same(context, copy, uri)) return@withLock false
                            store.saveLink(copy.name, uri)
                            true
                        }
                    }
                }.onFailure { Timber.w(it, "Video stays in the app") }.getOrDefault(false)
            if (ok) moved++
        }
        state = VideoMoveState(true, copies.size, copies.size, moved, copies.size - moved)
    }

    private fun readable(
        context: Context,
        uri: Uri,
    ): Boolean = runCatching { context.contentResolver.openInputStream(uri)?.use { it.read() >= 0 } == true }.getOrDefault(false)

    private fun same(
        context: Context,
        file: File,
        uri: Uri,
    ): Boolean =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val other = DataInputStream(stream)
                val a = ByteArray(64 * 1024)
                val b = ByteArray(64 * 1024)
                file.inputStream().use { own ->
                    var read = own.read(a)
                    while (read >= 0) {
                        other.readFully(b, 0, read)
                        for (i in 0 until read) if (a[i] != b[i]) return@runCatching false
                        read = own.read(a)
                    }
                }
                other.read() < 0
            } == true
        }.getOrDefault(false)
}
