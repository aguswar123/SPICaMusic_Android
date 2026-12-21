package me.spica27.spicamusic.addons.fonts

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager

/** A font file added by the user. [wMin]..[wMax] = real weight range, both 0 for a single weight font. */
internal data class UserFont(
    val id: String,
    val name: String,
    val file: String,
    val wMin: Float,
    val wMax: Float,
    /** True when the weight axis was made by the app (see [WeightAxisMaker]). */
    val synth: Boolean = false,
    /** Weights made with "Make all weights": a font file `<id>-w<weight>.ttf` for each. */
    val baked: List<Int> = emptyList(),
)

/** Fonts added by the user. Files live in `files/fonts`, the list in the preferences. */
internal object UserFonts {
    private val ListKey = stringPreferencesKey("fonts_user_list")
    private const val MaxBytes = 30L * 1024 * 1024

    fun dir(context: Context): File = File(context.filesDir, "fonts").apply { mkdirs() }

    fun flow(prefs: PreferencesManager): Flow<List<UserFont>> = prefs.getString(ListKey, "").map { parse(it) }

    private fun parse(text: String): List<UserFont> =
        text.lines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 5) null else UserFont(p[0], p[1], p[2], p[3].toFloatOrNull() ?: 0f, p[4].toFloatOrNull() ?: 0f, p.getOrNull(5) == "1", p.getOrNull(6).orEmpty().split(',').mapNotNull { it.toIntOrNull() })
        }

    private fun serialize(list: List<UserFont>): String =
        list.joinToString("\n") { listOf(it.id, it.name, it.file, it.wMin, it.wMax, if (it.synth) "1" else "0", it.baked.joinToString(",")).joinToString("\t") }

    private fun cleanName(raw: String): String =
        raw.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim().take(40).ifBlank { "Font" }

    /** Copies the picked .ttf / .otf into the app. Returns null when it worked, or an error text id. */
    suspend fun add(
        context: Context,
        prefs: PreferencesManager,
        uri: Uri,
    ): Int? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val display =
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    } ?: "Font.ttf"
                val ext = display.substringAfterLast('.', "").lowercase()
                if (ext != "ttf" && ext != "otf") return@withContext R.string.fonts_error_type
                val id = "u" + System.currentTimeMillis().toString(36)
                val target = File(dir(context), "$id.$ext")
                val input = resolver.openInputStream(uri) ?: return@withContext R.string.fonts_error_read
                input.use { src -> target.outputStream().use { out -> copyLimited(src, out) } }
                if (!looksLikeFont(target)) {
                    target.delete()
                    return@withContext R.string.fonts_error_file
                }
                val axis = readWeightAxis(target)
                val font = UserFont(id, cleanName(display.substringBeforeLast('.')), target.name, axis?.first ?: 0f, axis?.second ?: 0f)
                val current = parse(prefs.getString(ListKey, "").first())
                prefs.setString(ListKey, serialize(current + font))
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                R.string.fonts_error_read
            }
        }

    suspend fun remove(
        context: Context,
        prefs: PreferencesManager,
        font: UserFont,
    ) {
        withContext(Dispatchers.IO) {
            File(dir(context), font.file).delete()
            dir(context).listFiles { f -> f.name.startsWith("${font.id}-") }?.forEach { it.delete() }
        }
        val current = parse(prefs.getString(ListKey, "").first())
        prefs.setString(ListKey, serialize(current.filter { it.id != font.id }))
    }

    /**
     * "Make all weights": writes a font file for each of the nine weights (Thin to Black) from a single
     * weight font. Returns null when it worked, or an error text id. Needs TrueType outlines.
     */
    suspend fun makeWeights(
        context: Context,
        prefs: PreferencesManager,
        font: UserFont,
    ): Int? =
        withContext(Dispatchers.IO) {
            val written = mutableListOf<File>()
            try {
                // A font with CFF outlines (many .otf files) is turned into TrueType once, then used for all weights.
                val bytes = WeightAxisMaker.toTrueType(File(dir(context), font.file).readBytes()) ?: return@withContext R.string.fonts_error_weights
                val weights = (1..9).map { it * 100 }
                for (w in weights) {
                    val made = WeightAxisMaker.instance(bytes, w) ?: return@withContext R.string.fonts_error_weights
                    val out = File(dir(context), "${font.id}-w$w.ttf")
                    out.writeBytes(made)
                    written.add(out)
                    if (runCatching { Typeface.createFromFile(out) }.getOrNull() == null) {
                        written.forEach { it.delete() }
                        return@withContext R.string.fonts_error_weights
                    }
                }
                val current = parse(prefs.getString(ListKey, "").first())
                prefs.setString(ListKey, serialize(current.map { if (it.id == font.id) it.copy(baked = weights) else it }))
                null
            } catch (e: CancellationException) {
                written.forEach { it.delete() }
                throw e
            } catch (e: Exception) {
                written.forEach { it.delete() }
                R.string.fonts_error_weights
            }
        }

    suspend fun rename(
        prefs: PreferencesManager,
        font: UserFont,
        name: String,
    ) {
        val current = parse(prefs.getString(ListKey, "").first())
        prefs.setString(ListKey, serialize(current.map { if (it.id == font.id) it.copy(name = cleanName(name)) else it }))
    }

    private fun copyLimited(
        input: InputStream,
        out: OutputStream,
    ) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > MaxBytes) throw IOException("Font file is too big")
            out.write(buffer, 0, n)
        }
    }

    private fun looksLikeFont(file: File): Boolean {
        val magic =
            runCatching {
                RandomAccessFile(file, "r").use { raf ->
                    val b = ByteArray(4)
                    raf.readFully(b)
                    ByteBuffer.wrap(b).int
                }
            }.getOrNull() ?: return false
        // 0x00010000 = TrueType, 'OTTO' = CFF, 'true' = old Apple TrueType. Collections (.ttc) are not supported.
        val known = magic == 0x00010000 || magic == 0x4F54544F || magic == 0x74727565
        return known && runCatching { Typeface.createFromFile(file) }.getOrNull() != null
    }

    /** Min and max of the weight axis when the font is a variable font with one, else null (single weight). */
    private fun readWeightAxis(file: File): Pair<Float, Float>? =
        runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(12)
                raf.readFully(head)
                val count = ByteBuffer.wrap(head).getShort(4).toInt() and 0xFFFF
                val dir = ByteArray(count * 16)
                raf.readFully(dir)
                val d = ByteBuffer.wrap(dir)
                for (i in 0 until count) {
                    if (d.getInt(i * 16) != 0x66766172) continue // 'fvar'
                    val offset = d.getInt(i * 16 + 8).toLong() and 0xFFFFFFFFL
                    val length = (d.getInt(i * 16 + 12).toLong() and 0xFFFFFFFFL).coerceAtMost(4096L).toInt()
                    val table = ByteArray(length)
                    raf.seek(offset)
                    raf.readFully(table)
                    val t = ByteBuffer.wrap(table)
                    val axesOffset = t.getShort(4).toInt() and 0xFFFF
                    val axisCount = t.getShort(8).toInt() and 0xFFFF
                    val axisSize = t.getShort(10).toInt() and 0xFFFF
                    for (a in 0 until axisCount) {
                        val p = axesOffset + a * axisSize
                        if (t.getInt(p) == 0x77676874) { // 'wght'
                            val min = t.getInt(p + 4) / 65536f
                            val max = t.getInt(p + 12) / 65536f
                            return@use if (max > min) min to max else null
                        }
                    }
                    return@use null
                }
                null
            }
        }.getOrNull()
}
