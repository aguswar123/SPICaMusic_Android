package me.spica27.spicamusic.addons.debug

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** One saved recording. */
internal class DebugLogInfo(
    val name: String,
    val label: String,
    val sizeText: String,
)

/** The saved recordings (text files in the app's private folder). */
internal object DebugStore {
    private const val KEEP = 40

    fun dir(context: Context): File = File(context.filesDir, "debug_logs")

    private fun files(context: Context): List<File> =
        (dir(context).listFiles() ?: emptyArray()).filter { it.name.endsWith(".txt") }.sortedByDescending { it.name }

    fun list(context: Context): List<DebugLogInfo> =
        files(context).map { f ->
            val m = Regex("rec_(\\d{4})(\\d{2})(\\d{2})_(\\d{2})(\\d{2})(\\d{2})(_crash)?\\.txt").matchEntire(f.name)
            val label =
                if (m != null) {
                    val g = m.groupValues
                    "${g[1]}-${g[2]}-${g[3]} ${g[4]}:${g[5]}:${g[6]}" + if (g[7].isNotEmpty()) " (crash)" else ""
                } else {
                    f.name
                }
            val kb = f.length() / 1024
            DebugLogInfo(f.name, label, if (kb >= 1024) "${kb / 1024} MB" else "$kb KB")
        }

    private fun safe(
        context: Context,
        name: String,
    ): File? = if (name.contains('/') || name.contains('\\')) null else File(dir(context), name)

    fun read(
        context: Context,
        name: String,
    ): String = safe(context, name)?.takeIf { it.exists() }?.readText() ?: ""

    fun delete(
        context: Context,
        name: String,
    ) {
        safe(context, name)?.delete()
    }

    fun prune(context: Context) {
        files(context).drop(KEEP).forEach { it.delete() }
    }

    /** Copies the file into the Downloads folder (no permission needed on Android 10+). */
    fun saveToDownloads(
        context: Context,
        name: String,
    ): Boolean =
        try {
            val bytes = read(context, name).toByteArray()
            val values =
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri == null) {
                false
            } else {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                true
            }
        } catch (e: Exception) {
            false
        }
}
