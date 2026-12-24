package me.spica27.spicamusic.addons.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntSize
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.core.context.GlobalContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

internal val IconsTintKey = booleanPreferencesKey("custom_icons_tint")

/** Draws a custom PNG into whatever size the icon gets. Has no own size, so Icon keeps its 24 dp default. */
internal class CustomIconPainter(
    private val bitmap: ImageBitmap,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawImage(
            bitmap,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.High,
        )
    }
}

/** Process wide state of the custom icons. Read by every replaced Icon. */
internal object IconsState {
    /** Master switch AND the add-on's own switch. */
    var active by mutableStateOf(false)
    var tint by mutableStateOf(true)
    val bitmaps = mutableStateMapOf<String, ImageBitmap>()

    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch(Dispatchers.IO) {
            val loaded = IconFiles.loadAll(app)
            withContext(Dispatchers.Main) { loaded.forEach { (k, v) -> bitmaps[k] = v } }
        }
        scope.launch {
            val prefs = GlobalContext.get().get<PreferencesManager>()
            val addonPrefs = AddonPreferences(prefs)
            launch {
                combine(addonPrefs.masterEnabled, addonPrefs.isAddonEnabled(IconsAddon.id, false)) { m, o -> m && o }
                    .collect { active = it }
            }
            launch { prefs.getBoolean(IconsTintKey, true).collect { tint = it } }
        }
    }
}

internal enum class SaveResult { OK, NOT_SQUARE, FAILED }

internal class SaveOutcome(
    val result: SaveResult,
    val bitmap: ImageBitmap? = null,
)

/** The picked PNGs, one file per icon in the app's private folder. They stay when the add-on is off. */
internal object IconFiles {
    private const val MAX_SIZE = 256

    private fun dir(context: Context) = File(context.filesDir, "addon_icons")

    private fun file(
        context: Context,
        id: String,
    ) = File(dir(context), "$id.png")

    fun loadAll(context: Context): Map<String, ImageBitmap> {
        val out = HashMap<String, ImageBitmap>()
        dir(context).listFiles()?.forEach { f ->
            if (f.extension != "png") return@forEach
            val bmp = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() ?: return@forEach
            out[f.name.removeSuffix(".png")] = bmp.asImageBitmap()
        }
        return out
    }

    fun delete(
        context: Context,
        id: String,
    ) {
        file(context, id).delete()
    }

    fun save(
        context: Context,
        id: String,
        uri: Uri,
    ): SaveOutcome =
        try {
            val bitmap =
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: return SaveOutcome(SaveResult.FAILED)
            // Audio logos are drawn in their own shape; every other icon must be square.
            if (bitmap.width != bitmap.height && !id.startsWith("audio.")) return SaveOutcome(SaveResult.NOT_SQUARE)
            val longest = maxOf(bitmap.width, bitmap.height)
            val scaled =
                if (longest > MAX_SIZE) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * MAX_SIZE / longest).coerceAtLeast(1),
                        (bitmap.height * MAX_SIZE / longest).coerceAtLeast(1),
                        true,
                    )
                } else {
                    bitmap
                }
            val target = file(context, id)
            target.parentFile?.mkdirs()
            FileOutputStream(target).use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            SaveOutcome(SaveResult.OK, scaled.asImageBitmap())
        } catch (e: Exception) {
            SaveOutcome(SaveResult.FAILED)
        }
}
