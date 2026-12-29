/*
 * Sleeve card colours. The cover light is ported from AETHER
 * (https://github.com/GHOSTxASR/AETHER, GPL-3.0), Board.kt, modified in 2026.
 */
package me.spica27.spicamusic.addons.library

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.colorfulx.ColorfulXSettings
import me.spica27.spicamusic.addons.colorfulx.ColorfulXStore
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.colorfulx.rememberAlbumColors
import me.spica27.spicamusic.addons.colorfulx.rememberHomeLook
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.artwork.ArtworkLoader
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import kotlin.math.abs

/** [board] null = AETHER's black board. */
@Immutable
internal data class SleeveColors(
    val board: Color?,
    val title: Color,
    val detail: Color,
)

internal val AetherColors = SleeveColors(null, Color.White, Color(0xFF9A9A9A))

/** What all cards share: read once for the whole grid, not once per card. */
@Immutable
internal data class SleeveSource(
    val theme: SleeveColors? = null,
    /** Set while the mode is "From cover". */
    val cover: ColorfulXSettings? = null,
    /** Set while the Glasmio highlight is on. */
    val glasmio: SleeveGlasmio? = null,
    /** The same for the cover's edge. */
    val inner: SleeveGlasmio? = null,
    /** Set while an edge takes the album's ColorfulX color. */
    val album: ColorfulXSettings? = null,
)

/** [mode]: 0 Default, 1 From cover, 2 Theme. */
@Composable
internal fun rememberSleeveSource(
    mode: Int,
    glasmio: SleeveGlasmio?,
    inner: SleeveGlasmio?,
): SleeveSource {
    var album: ColorfulXSettings? = null
    if (glasmio?.light == SleeveLightAlbum || inner?.light == SleeveLightAlbum) {
        val prefs = koinInject<PreferencesManager>()
        val flow = remember(prefs) { ColorfulXStore(prefs).flow }
        val settings by flow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
        album = settings
    }
    return rememberCardSource(mode).copy(glasmio = glasmio, inner = inner, album = album)
}

@Composable
private fun rememberCardSource(mode: Int): SleeveSource =
    when (mode) {
        1 -> {
            val prefs = koinInject<PreferencesManager>()
            val flow = remember(prefs) { ColorfulXStore(prefs).flow }
            val settings by flow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
            SleeveSource(cover = settings)
        }
        2 -> {
            // ColorfulX Dark, Light or Adaptive. Null while it is off: then the AETHER colors.
            val look = rememberHomeLook()
            SleeveSource(
                theme =
                    look?.let {
                        val c = it.colors.first()
                        SleeveColors(Color(c.r, c.g, c.b), it.palette.first, it.palette.second)
                    },
            )
        }
        else -> SleeveSource()
    }

@Composable
internal fun rememberEdgeTint(
    title: String,
    artist: String,
    artwork: MusicArtwork?,
    source: SleeveSource,
    edge: SleeveGlasmio?,
    cover: Color?,
): Color? =
    when (edge?.light) {
        SleeveLightCover -> cover
        SleeveLightAlbum ->
            source.album?.let { rememberAlbumColors(title, artist, artwork, it) }?.let {
                val c = it.colors.first()
                val hsv = FloatArray(3)
                android.graphics.Color.colorToHSV(Color(c.r, c.g, c.b).toArgb(), hsv)
                hsv[2] = 1f
                Color(android.graphics.Color.HSVToColor(hsv))
            }
        else -> null
    }

@Composable
internal fun rememberSleeveColors(
    title: String,
    artist: String,
    artwork: MusicArtwork?,
    source: SleeveSource,
): SleeveColors {
    // Album and artist pages with ColorfulX: the page's own colors win over "Card colors". The
    // board is only a light shade, so the page's gradient shows through it.
    val page = LocalPageTextPalette.current
    if (page != null) return SleeveColors(Color.Black.copy(alpha = 0.18f), page.first, page.second)
    val settings = source.cover ?: return source.theme ?: AetherColors
    // The album page's own Background, First and Second color.
    val found = rememberAlbumColors(title, artist, artwork, settings) ?: return AetherColors
    val c = found.colors.first()
    return SleeveColors(Color(c.r, c.g, c.b), found.first, found.second)
}

/** What a cover gives its card: the grey glow, and one bright color for the Glasmio edge. */
@Immutable
internal data class CoverLightInfo(
    val glow: ImageBitmap,
    val color: Color,
)

private val lights = LruCache<MusicArtwork, CoverLightInfo>(64)

/** The soft grey light a cover throws on its board, or null while it is made. */
@Composable
internal fun rememberCoverLight(artwork: MusicArtwork?): CoverLightInfo? {
    val light by produceState(artwork?.let { lights.get(it) }, artwork) {
        value = artwork?.let { lights.get(it) }
        if (artwork == null || artwork.isEmpty || value != null) return@produceState
        value =
            withContext(Dispatchers.Default) {
                try {
                    ArtworkLoader.musicFetcher?.loadArtworkBytes(artwork)?.let { bytes ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        val options = BitmapFactory.Options()
                        options.inSampleSize = (minOf(bounds.outWidth, bounds.outHeight) / 32).coerceAtLeast(1)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { CoverLightInfo(coverLight(it), coverColor(it)) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }?.also { lights.put(artwork, it) }
            }
    }
    return light
}

/** The cover's average color, leaning to its colorful pixels, at full brightness. */
private fun coverColor(input: Bitmap): Color {
    val px = IntArray(input.width * input.height)
    input.getPixels(px, 0, input.width, 0, 0, input.width, input.height)
    val hsv = FloatArray(3)
    var r = 0f
    var g = 0f
    var b = 0f
    var total = 0f
    for (c in px) {
        android.graphics.Color.colorToHSV(c, hsv)
        val weight = 0.02f + hsv[1] * hsv[1] * hsv[2]
        r += ((c shr 16) and 0xFF) * weight
        g += ((c shr 8) and 0xFF) * weight
        b += (c and 0xFF) * weight
        total += weight
    }
    android.graphics.Color.RGBToHSV((r / total).toInt(), (g / total).toInt(), (b / total).toInt(), hsv)
    hsv[2] = 1f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private const val WIDE = 20
private const val TALL = 24

private fun coverLight(input: Bitmap): ImageBitmap {
    val w = input.width
    val h = input.height
    val px = IntArray(w * h)
    input.getPixels(px, 0, w, 0, 0, w, h)
    var light = FloatArray(WIDE * TALL)
    for (y in 0 until TALL) {
        // From the bottom edge up, whichever side of it this row is on.
        val from = ((1f - abs(y - (TALL - 1) / 2f) / TALL) * (h - 1)).toInt().coerceIn(0, h - 1)
        for (x in 0 until WIDE) {
            val c = px[from * w + (x * (w - 1)) / (WIDE - 1)]
            light[y * WIDE + x] = 0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)
        }
    }
    repeat(3) { light = soften(soften(light, 1, 0), 0, 1) }
    val out = IntArray(WIDE * TALL)
    for (y in 0 until TALL) {
        val away = abs(y - (TALL - 1) / 2f) / ((TALL - 1) / 2f)
        val left = 1f - away * away * (3f - 2f * away)
        for (x in 0 until WIDE) {
            val v = (light[y * WIDE + x] * left).toInt().coerceIn(0, 255)
            out[y * WIDE + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
    }
    return Bitmap.createBitmap(out, WIDE, TALL, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Each point as the middle of five along one way, the edges held. */
private fun soften(
    from: FloatArray,
    dx: Int,
    dy: Int,
): FloatArray =
    FloatArray(from.size) { i ->
        val x = i % WIDE
        val y = i / WIDE
        var sum = 0f
        for (k in -2..2) sum += from[(y + k * dy).coerceIn(0, TALL - 1) * WIDE + (x + k * dx).coerceIn(0, WIDE - 1)]
        sum / 5f
    }
