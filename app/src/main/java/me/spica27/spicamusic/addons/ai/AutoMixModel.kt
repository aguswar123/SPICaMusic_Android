package me.spica27.spicamusic.addons.ai

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * The Beat This! model (CPJKU, MIT), downloaded on request instead of shipped in the APK.
 * It comes from BitChord's latest release for now; only [URL_TEXT] changes to host it elsewhere.
 * A file is kept only when its size and SHA-256 match.
 */
internal object AutoMixModel {
    const val BYTES = 23_138_816L
    private const val SHA256 = "7801f9c1adfd5ff193f37ececa3320bf1fda1ddee2bf7de341cea4c25ffd0acd"
    private const val URL_TEXT =
        "https://github.com/TeamBitChord/BitChord/releases/latest/download/model_beat_this_final0_q8.onnx"

    sealed interface State {
        data object Missing : State

        data class Downloading(
            val percent: Int,
        ) : State

        data object Ready : State

        data class Failed(
            val message: String,
        ) : State
    }

    val state = MutableStateFlow<State>(State.Missing)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    fun file(context: Context) = File(context.filesDir, "automix_models/beat_this_final0_q8.onnx")

    fun isReady(context: Context) = file(context).length() == BYTES

    /** Reads the state from disk, unless a download is running. */
    fun refresh(context: Context) {
        if (job?.isActive == true) return
        state.value = if (isReady(context)) State.Ready else State.Missing
    }

    fun download(context: Context) {
        if (state.value is State.Downloading) return
        val app = context.applicationContext
        val previous = job
        state.value = State.Downloading(0)
        job =
            scope.launch {
                previous?.join()
                val target = file(app)
                val part = File(target.path + ".part")
                try {
                    target.parentFile?.mkdirs()
                    val connection = URL(URL_TEXT).openConnection() as HttpURLConnection
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 30_000
                    val digest = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    try {
                        val code = connection.responseCode
                        check(code == HttpURLConnection.HTTP_OK) { "The server answered $code." }
                        connection.inputStream.use { input ->
                            part.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var shown = 0
                                while (true) {
                                    ensureActive()
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    check(total <= BYTES) { "The file is not the expected model." }
                                    output.write(buffer, 0, read)
                                    digest.update(buffer, 0, read)
                                    val percent = (total * 100 / BYTES).toInt().coerceAtMost(99)
                                    if (percent != shown) {
                                        ensureActive()
                                        shown = percent
                                        state.value = State.Downloading(percent)
                                    }
                                }
                            }
                        }
                    } finally {
                        connection.disconnect()
                    }
                    val hash = digest.digest().joinToString("") { "%02x".format(it) }
                    check(total == BYTES && hash == SHA256) { "The file is not the expected model." }
                    ensureActive()
                    check(part.renameTo(target)) { "Could not save the file." }
                    state.value = State.Ready
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag("AutoMix").w(e, "model download failed")
                    ensureActive()
                    state.value = State.Failed(e.message ?: e.javaClass.simpleName)
                } finally {
                    part.delete()
                }
            }
    }

    fun cancel(context: Context) {
        job?.cancel()
        state.value = if (isReady(context)) State.Ready else State.Missing
    }

    fun delete(context: Context) {
        job?.cancel()
        file(context).delete()
        state.value = State.Missing
    }
}
