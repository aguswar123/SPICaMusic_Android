package me.spica27.spicamusic.addons.thumbnails

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.artwork.MusicArtwork
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

/**
 * Saved thumbnails: `files/thumbs/<group>_<px>/<mediaStoreId>_<size>.webp`.
 * It lives in filesDir (not cacheDir) so Android never clears it. A 0 byte file means
 * "this song has no artwork" so it is not tried again on every build.
 */
internal object ThumbStore {
    private val cache =
        object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 16).toInt()) {
            override fun sizeOf(
                key: String,
                value: Bitmap,
            ): Int = value.byteCount
        }

    private fun root() = File(ThumbRuntime.appContext.filesDir, "thumbs")

    fun dir(
        group: ThumbGroup,
        px: Int,
    ) = File(root(), "${group.id}_$px")

    fun file(
        group: ThumbGroup,
        px: Int,
        artwork: MusicArtwork,
    ) = File(dir(group, px), "${artwork.mediaStoreId}_${artwork.size}.webp")

    private fun key(
        group: ThumbGroup,
        px: Int,
        artwork: MusicArtwork,
    ) = "${group.id}_$px:${artwork.mediaStoreId}_${artwork.size}"

    fun cached(
        group: ThumbGroup,
        px: Int,
        artwork: MusicArtwork,
    ): Bitmap? = cache.get(key(group, px, artwork))

    /** null = not saved yet (or the song has no artwork). */
    suspend fun load(
        group: ThumbGroup,
        px: Int,
        artwork: MusicArtwork,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            val k = key(group, px, artwork)
            val hit = cache.get(k)
            if (hit != null) return@withContext hit
            val f = file(group, px, artwork)
            if (!f.exists() || f.length() == 0L) return@withContext null
            val bmp = BitmapFactory.decodeFile(f.path)
            if (bmp != null) cache.put(k, bmp)
            bmp
        }

    /** Empty [data] writes the "no artwork" marker. Written to a temp file first. */
    fun write(
        group: ThumbGroup,
        px: Int,
        artwork: MusicArtwork,
        data: ByteArray,
    ) {
        val target = file(group, px, artwork)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(data)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    /** All saved sizes of [group] except [keepPx] (after the size was changed). */
    fun clearOthers(
        group: ThumbGroup,
        keepPx: Int,
    ) {
        root().listFiles()?.forEach { d ->
            if (d.name.startsWith(group.id + "_") && d.name != "${group.id}_$keepPx") d.deleteRecursively()
        }
        cache.evictAll()
        AlbumBlurBake.evict()
    }

    /** Saved files of groups that no longer exist (the old Album 3 row group). */
    fun clearRetired() {
        root().listFiles()?.forEach { d ->
            if (d.name.startsWith("album3_")) d.deleteRecursively()
        }
    }

    /** null = every group. */
    fun clear(group: ThumbGroup?) {
        root().listFiles()?.forEach { d ->
            if (group == null || d.name.startsWith(group.id + "_")) d.deleteRecursively()
        }
        cache.evictAll()
        AlbumBlurBake.evict()
    }

    /** Crop to a square, scale down to [px] and save as WebP. null = not a readable image. */
    fun encode(
        bytes: ByteArray,
        px: Int,
    ): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val side = min(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (side / (sample * 2) >= px) sample *= 2
        val decoded =
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
        val s = min(decoded.width, decoded.height)
        val square = if (decoded.width == decoded.height) decoded else Bitmap.createBitmap(decoded, (decoded.width - s) / 2, (decoded.height - s) / 2, s, s)
        val scaled = if (s > px) Bitmap.createScaledBitmap(square, px, px, true) else square
        val out = ByteArrayOutputStream()
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        scaled.compress(format, 85, out)
        if (scaled !== square) scaled.recycle()
        if (square !== decoded) square.recycle()
        decoded.recycle()
        return out.toByteArray()
    }
}
