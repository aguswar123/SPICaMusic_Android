package me.spica27.spicamusic.addons.colorfulx

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.ArtworkLoader
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

private class ArtistGradient(
    val settings: ColorfulXSettings,
    val colors: List<ColorfulXColor>,
)

/** null = ColorfulX is not used on this page. */
private val LocalArtistGradient = staticCompositionLocalOf<ArtistGradient?> { null }

/** Shown for the moment the cover is still being read. */
private val Placeholder = listOf(ColorfulXColor(0.12f, 0.12f, 0.14f))

private data class LookKey(
    val artwork: String,
    val maxColors: Int,
    val saturation: Float,
    val brightness: Float,
    val repeats: Boolean,
)

/** So a page that is opened again has its colors on the first frame. */
private val looks = LruCache<LookKey, List<ColorfulXColor>>(64)

/**
 * Wraps the new artist page. While "Apply to: Artist page" is on, the colors of the artist cover
 * are read for [ColorfulXArtistGradient], and the page uses dark colors so text stays readable.
 */
@Composable
internal fun ColorfulXArtistTheme(
    artist: Artist,
    content: @Composable () -> Unit,
) {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val activeFlow = remember(manager) { manager.isActive(ColorfulXAddon) }
    val active by activeFlow.collectWarm("warm_colorfulx_active", false)
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    val on = active && settings.applyArtist

    val gradient =
        if (on) {
            ArtistGradient(settings, rememberCoverColors(artist.artwork(), settings))
        } else {
            null
        }

    // Always the same tree, so switching it on or off does not rebuild the page.
    val current = MaterialTheme.colorScheme
    val scheme =
        if (on && current.background.luminance() >= 0.5f) {
            darkColorScheme(primary = current.inversePrimary)
        } else {
            current
        }
    val contentColor = if (scheme !== current) scheme.onBackground else LocalContentColor.current
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalArtistGradient provides gradient,
            content = content,
        )
    }
}

/** True while the artist page has the gradient behind it. */
@Composable
internal fun isColorfulXArtist(): Boolean = LocalArtistGradient.current != null

/** The moving gradient. Draws nothing while it is not used. */
@Composable
internal fun ColorfulXArtistGradient(modifier: Modifier = Modifier) {
    val gradient = LocalArtistGradient.current ?: return
    val s = gradient.settings
    val context = LocalContext.current
    ColorfulXBackground(
        colors = gradient.colors,
        modifier = modifier,
        speed = s.speed,
        bias = s.bias,
        noise = s.noise,
        power = s.power,
        transitionSpeed = s.transitionSpeed,
        frameLimit = s.effectiveFrameLimit(context),
        renderScale = s.renderScale,
        repeats = s.repeats,
    )
}

@Composable
private fun rememberCoverColors(
    artwork: MusicArtwork?,
    s: ColorfulXSettings,
): List<ColorfulXColor> {
    val config by ThumbRuntime.config.collectAsStateWithLifecycle()
    val thumbPx = if (config.active) config.choice[ThumbGroup.Album] else null
    val key = LookKey(artwork?.toString().orEmpty(), s.maxColors, s.saturationBoost, s.brightnessLimit, s.repeats)
    val colors by produceState(looks.get(key) ?: Placeholder, key) {
        val cached = looks.get(key)
        if (cached != null) {
            value = cached
            return@produceState
        }
        if (artwork == null || artwork.isEmpty) {
            value = Placeholder
            return@produceState
        }
        val found =
            withContext(Dispatchers.Default) {
                try {
                    // The saved thumbnail if there is one, else the cover itself, read small.
                    val bitmap =
                        thumbPx?.let { ThumbStore.load(ThumbGroup.Album, it, artwork) }
                            ?: ArtworkLoader.musicFetcher?.loadArtworkBytes(artwork)?.let { decodeSmall(it) }
                    bitmap?.let {
                        ColorfulXArtworkPalette.fromBitmap(it, s.maxColors, s.saturationBoost, s.brightnessLimit, s.repeats)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        if (found != null) looks.put(key, found)
        value = found ?: Placeholder
    }
    return colors
}

private fun decodeSmall(data: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 128 && bounds.outHeight / (sample * 2) >= 128) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(data, 0, data.size, options)
}
