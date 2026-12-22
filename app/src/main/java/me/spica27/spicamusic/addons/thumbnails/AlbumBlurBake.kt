package me.spica27.spicamusic.addons.thumbnails

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.artwork.MusicArtwork
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Everything that changes the pixels of a saved album card. Tint, strip line, text, corners
 * and outline are drawn live, so they are not part of it.
 * [radius] is the blur in thumbnail pixels, [share] = panel height / width in 1/1000.
 */
data class AlbumBlurSpec(
    val px: Int,
    val outside: Boolean,
    val textTop: Boolean,
    val progressive: Boolean,
    val radius: Int,
    val share: Int,
    val group: ThumbGroup = ThumbGroup.Album,
) {
    val dirName = "blur_o${if (outside) 1 else 0}t${if (textTop) 1 else 0}p${if (progressive) 1 else 0}_r${radius}_s$share"
}

/**
 * One saved picture per album or artist: cover and blurred panel together, for both grid counts.
 * Saved inside that group's thumbnail folder, so changing the size or clearing removes it too.
 */
internal object AlbumBlurBake {
    /** The settings in use, published by the UI for the thumbnail builder. */
    val current = ConcurrentHashMap<ThumbGroup, AlbumBlurSpec>()

    private val lock = Mutex()
    private val cache =
        object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = value.byteCount
        }

    fun file(
        spec: AlbumBlurSpec,
        artwork: MusicArtwork,
    ) = File(File(ThumbStore.dir(spec.group, spec.px), spec.dirName), "${artwork.mediaStoreId}_${artwork.size}.webp")

    private fun key(
        spec: AlbumBlurSpec,
        artwork: MusicArtwork,
    ) = "${spec.group.id}_${spec.px}_${spec.dirName}:${artwork.mediaStoreId}_${artwork.size}"

    fun cached(
        spec: AlbumBlurSpec,
        artwork: MusicArtwork,
    ): Bitmap? = cache.get(key(spec, artwork))

    fun evict() = cache.evictAll()

    /** Bytes of the saved cards of one thumbnail size. */
    fun bytes(
        group: ThumbGroup,
        px: Int,
    ): Long =
        ThumbStore
            .dir(group, px)
            .listFiles()
            ?.filter { it.isDirectory }
            ?.sumOf { dir -> dir.listFiles()?.sumOf { it.length() } ?: 0L } ?: 0L

    /** null = the plain thumbnail is not saved yet, so the card keeps the live blur. */
    suspend fun loadOrBake(
        spec: AlbumBlurSpec,
        artwork: MusicArtwork,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            cached(spec, artwork) ?: lock.withLock {
                ensureActive()
                try {
                    val target = file(spec, artwork)
                    val saved = if (target.exists()) BitmapFactory.decodeFile(target.path) else null
                    val result = saved ?: bake(spec, artwork, target)
                    if (result != null) cache.put(key(spec, artwork), result)
                    result
                } catch (e: Exception) {
                    Timber.w(e, "Blur thumbnail failed: %s", artwork)
                    null
                }
            }
        }

    private fun bake(
        spec: AlbumBlurSpec,
        artwork: MusicArtwork,
        target: File,
    ): Bitmap? {
        val plain = ThumbStore.file(spec.group, spec.px, artwork)
        if (!plain.exists() || plain.length() == 0L) return null
        val decoded = BitmapFactory.decodeFile(plain.path) ?: return null
        val size = spec.px
        val square = Bitmap.createScaledBitmap(decoded, size, size, true)
        val src = IntArray(size * size)
        square.getPixels(src, 0, size, 0, 0, size, size)

        val panelH = (size * spec.share / 1000f).roundToInt().coerceIn(1, size)
        val panel = IntArray(size * panelH)
        for (y in 0 until panelH) {
            val from =
                when {
                    // Outside: mirrored at the edge that touches the cover.
                    spec.outside && spec.textTop -> panelH - 1 - y
                    spec.outside -> size - 1 - y
                    spec.textTop -> y
                    else -> size - panelH + y
                }
            src.copyInto(panel, y * size, from * size, (from + 1) * size)
        }
        val soft = blurPanel(spec, panel, size, panelH)

        val height = if (spec.outside) size + panelH else size
        val out = Bitmap.createBitmap(size, height, Bitmap.Config.ARGB_8888)
        val coverY = if (spec.outside && spec.textTop) panelH else 0
        val panelY = if (spec.textTop) 0 else height - panelH
        out.setPixels(src, 0, size, 0, coverY, size, size)
        out.setPixels(soft, 0, size, 0, panelY, size, panelH)

        // First card of new settings: drop the cards of the old settings.
        val folder = target.parentFile
        if (folder != null && !folder.exists()) {
            folder.parentFile
                ?.listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("blur_") }
                ?.forEach { it.deleteRecursively() }
            folder.mkdirs()
        }
        val tmp = File(folder, target.name + ".tmp")
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        tmp.outputStream().use { out.compress(format, 90, it) }
        tmp.renameTo(target)
        return out
    }

    private fun blurPanel(
        spec: AlbumBlurSpec,
        panel: IntArray,
        width: Int,
        height: Int,
    ): IntArray {
        // Same radius to sigma rule as Android's own blur, so it looks like the live one.
        val sigma = if (spec.radius > 0) 0.57735f * spec.radius + 0.5f else 0f
        if (!spec.progressive) return blur(panel, width, height, sigma)

        // Progressive: the blur strength grows row by row from the edge that faces the cover.
        val steps = 8
        val levels = Array(steps + 1) { blur(panel, width, height, sigma * it / steps) }
        val out = IntArray(panel.size)
        for (y in 0 until height) {
            val distance = if (spec.textTop) height - 1 - y else y
            val t = (distance / (height * 0.6f)).coerceIn(0f, 1f) * steps
            val low = t.toInt().coerceAtMost(steps)
            val high = min(low + 1, steps)
            val f = ((t - low) * 256).toInt()
            for (i in y * width until (y + 1) * width) {
                val a = levels[low][i]
                val b = levels[high][i]
                var color = 0xFF shl 24
                for (shift in intArrayOf(16, 8, 0)) {
                    val from = a shr shift and 255
                    val to = b shr shift and 255
                    color = color or ((from + (to - from) * f / 256) shl shift)
                }
                out[i] = color
            }
        }
        return out
    }

    /** Three box passes, close to a Gaussian blur. Edge pixels are repeated, so edges stay solid. */
    internal fun blur(
        src: IntArray,
        width: Int,
        height: Int,
        sigma: Float,
    ): IntArray {
        val radius = ((sqrt(4f * sigma * sigma + 1f) - 1f) / 2f).roundToInt()
        val a = src.copyOf()
        if (radius < 1) return a
        val b = IntArray(src.size)
        repeat(3) {
            boxPass(a, b, lines = height, length = width, lineStep = width, step = 1, radius = radius)
            boxPass(b, a, lines = width, length = height, lineStep = 1, step = width, radius = radius)
        }
        return a
    }

    private fun boxPass(
        from: IntArray,
        to: IntArray,
        lines: Int,
        length: Int,
        lineStep: Int,
        step: Int,
        radius: Int,
    ) {
        val window = radius * 2 + 1
        for (line in 0 until lines) {
            val start = line * lineStep
            var red = 0
            var green = 0
            var blue = 0
            for (i in -radius..radius) {
                val p = from[start + i.coerceIn(0, length - 1) * step]
                red += p shr 16 and 255
                green += p shr 8 and 255
                blue += p and 255
            }
            for (i in 0 until length) {
                to[start + i * step] = (0xFF shl 24) or ((red / window) shl 16) or ((green / window) shl 8) or (blue / window)
                val add = from[start + min(i + radius + 1, length - 1) * step]
                val drop = from[start + max(i - radius, 0) * step]
                red += (add shr 16 and 255) - (drop shr 16 and 255)
                green += (add shr 8 and 255) - (drop shr 8 and 255)
                blue += (add and 255) - (drop and 255)
            }
        }
    }
}
