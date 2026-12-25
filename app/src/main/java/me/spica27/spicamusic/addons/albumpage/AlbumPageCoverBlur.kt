package me.spica27.spicamusic.addons.albumpage

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.thumbnails.AlbumBlurBake
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.artwork.ArtworkLoader
import me.spica27.spicamusic.artwork.MusicArtwork
import timber.log.Timber
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The "Cover blur" settings. [top] and [down] are dp from the top of the cover (the blur may end
 * below the cover, behind the song list), [amount] is the blur radius in dp.
 */
@Immutable
internal data class AlbumCoverBlur(
    val top: Float,
    val down: Float,
    val amount: Float,
    val tint: Float,
    val noise: Float,
    val progressive: Boolean,
    val start: Float,
    val end: Float,
)

/** null = the cover blur is switched off. */
@Composable
internal fun rememberAlbumCoverBlur(values: Map<AlbumPageOpt, Float>): AlbumCoverBlur? {
    if (values.getValue(AlbumPageOpt.CoverBlurOn) < 0.5f) return null
    // The two positions were chosen on a 3:4 cover, so they shrink with the shorter cover.
    val fit = COVER_RATIO / (4f / 3f)
    val blur =
        AlbumCoverBlur(
            top = values.getValue(AlbumPageOpt.CoverBlurTop) * fit,
            down = values.getValue(AlbumPageOpt.CoverBlurDown) * fit,
            amount = values.getValue(AlbumPageOpt.CoverBlurAmount),
            tint = values.getValue(AlbumPageOpt.CoverBlurTint),
            noise = values.getValue(AlbumPageOpt.CoverBlurNoise),
            progressive = values.getValue(AlbumPageOpt.CoverBlurProgressive) >= 0.5f,
            start = values.getValue(AlbumPageOpt.CoverBlurStart),
            end = values.getValue(AlbumPageOpt.CoverBlurEnd),
        )
    return blur.takeIf { it.down > it.top }
}

/**
 * The blurred bottom of the cover: one still picture, made once and only kept in memory.
 * Scrolling just moves it, nothing is blurred live. It fills the band from [AlbumCoverBlur.top]
 * to [AlbumCoverBlur.down].
 */
@Composable
internal fun AlbumCoverBlurBand(
    artwork: MusicArtwork?,
    blur: AlbumCoverBlur,
) {
    val background = MaterialTheme.colorScheme.background.toArgb()
    val density = LocalDensity.current.density
    val resources = LocalContext.current.resources
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth
        val config by ThumbRuntime.config.collectAsStateWithLifecycle()
        // 0 = saved pictures are off, so the original is the only source.
        val group = LocalCoverGroups.current.big
        val savedPx = if (config.active) config.choice[group] ?: 0 else 0
        val key = CoverBlurKey(artwork?.toString().orEmpty(), blur, background, widthPx, density, savedPx, group)
        var image by remember(key) { mutableStateOf(CoverBlurBaker.cached(key)) }
        val fade = remember(key) { Animatable(if (image != null) 1f else 0f) }
        LaunchedEffect(key) {
            if (image == null) image = CoverBlurBaker.bake(key, artwork, resources)
            if (image != null) fade.animateTo(1f, tween(250))
        }
        image?.let { bitmap ->
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fade.value },
            )
        }
    }
}

private data class CoverBlurKey(
    val artwork: String,
    val blur: AlbumCoverBlur,
    val background: Int,
    val widthPx: Int,
    val density: Float,
    val savedPx: Int,
    val group: ThumbGroup,
)

private object CoverBlurBaker {
    /** Width of the working picture. It is blurred anyway, so it can be small. */
    private const val WIDTH = 360
    private const val STEPS = 8

    private val cache =
        object : LruCache<CoverBlurKey, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(
                key: CoverBlurKey,
                value: Bitmap,
            ): Int = value.byteCount
        }

    fun cached(key: CoverBlurKey): Bitmap? = cache.get(key)

    suspend fun bake(
        key: CoverBlurKey,
        artwork: MusicArtwork?,
        resources: Resources,
    ): Bitmap? {
        cache.get(key)?.let { return it }
        if (key.widthPx <= 0) return null
        return withContext(Dispatchers.Default) {
            try {
                val picture =
                    when {
                        artwork == null || artwork.isEmpty -> null
                        key.savedPx > 0 -> {
                            // No saved picture could be made: no blur, rather than the original.
                            val file = AlbumPageSavedCover.get(artwork, key.savedPx, key.group) ?: return@withContext null
                            if (file.length() > 0L) decode(file.readBytes()) else null
                        }
                        else -> ArtworkLoader.musicFetcher?.loadArtworkBytes(artwork)?.let { decode(it) }
                    }
                ensureActive()
                // No cover of its own: blur the default cover, as it is what the page shows.
                val source =
                    picture
                        ?: BitmapFactory.decodeResource(resources, R.drawable.default_cover)
                        ?: return@withContext null
                render(key, source).also {
                    ensureActive()
                    cache.put(key, it)
                }
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Cover blur failed: %s", artwork)
                null
            }
        }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= WIDTH && bounds.outHeight / (sample * 2) >= (WIDTH * COVER_RATIO).toInt()) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun render(
        key: CoverBlurKey,
        source: Bitmap,
    ): Bitmap {
        val spec = key.blur
        // Working pixels per dp.
        val scale = WIDTH * key.density / key.widthPx
        val top = (spec.top * scale).roundToInt()
        val height = ((spec.down - spec.top) * scale).roundToInt().coerceAtLeast(1)
        // Same radius to sigma rule as Android's own blur, then down to the working size.
        val sigma =
            if (spec.amount > 0f) (0.57735f * spec.amount * key.density + 0.5f) * WIDTH / key.widthPx else 0f
        val pad = ceil(2f * sigma).toInt()
        val from = (top - pad).coerceAtLeast(0)
        val rows = top + height + pad - from

        // The page as it is under the band: the cover (centre crop), then the background.
        val page = Bitmap.createBitmap(WIDTH, rows, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(page)
        canvas.drawColor(key.background)
        val cropW = min(source.width, (source.height / COVER_RATIO).roundToInt())
        val cropH = min(source.height, (source.width * COVER_RATIO).roundToInt())
        val left = (source.width - cropW) / 2
        val upper = (source.height - cropH) / 2
        canvas.drawBitmap(
            source,
            Rect(left, upper, left + cropW, upper + cropH),
            Rect(0, -from, WIDTH, (WIDTH * COVER_RATIO).roundToInt() - from),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        val src = IntArray(WIDTH * rows)
        page.getPixels(src, 0, WIDTH, 0, 0, WIDTH, rows)

        val steps = if (spec.progressive) STEPS else 1
        val levels = Array(steps + 1) { AlbumBlurBake.blur(src, WIDTH, rows, sigma * it / steps) }
        // Start and end are counted from the bottom edge of the band.
        val none = height * (1f - spec.end / 100f)
        val full = (height * (1f - spec.start / 100f)).coerceAtLeast(none + 1f)
        val random = Random(1)
        val out = IntArray(WIDTH * height)
        for (y in 0 until height) {
            val intensity = if (spec.progressive) ((y - none) / (full - none)).coerceIn(0f, 1f) else 1f
            val position = intensity * steps
            val low = position.toInt().coerceAtMost(steps)
            val high = min(low + 1, steps)
            val f = position - low
            val tint = spec.tint / 100f * intensity
            val noise = spec.noise / 100f * intensity
            // Fades in over the sharp cover, so the small picture never replaces sharp pixels at once.
            val alpha = if (spec.progressive) (intensity / 0.15f).coerceAtMost(1f) else 1f
            val line = (top - from + y) * WIDTH
            for (x in 0 until WIDTH) {
                val a = levels[low][line + x]
                val b = levels[high][line + x]
                val grain = if (noise > 0f) (random.nextInt(256) - 128) * noise else 0f
                var color = (alpha * 255).roundToInt() shl 24
                for (shift in intArrayOf(16, 8, 0)) {
                    var c = (a shr shift and 255) * (1f - f) + (b shr shift and 255) * f
                    c += ((key.background shr shift and 255) - c) * tint
                    color = color or ((c + grain).roundToInt().coerceIn(0, 255) shl shift)
                }
                out[y * WIDTH + x] = color
            }
        }
        return Bitmap.createBitmap(out, WIDTH, height, Bitmap.Config.ARGB_8888)
    }
}
