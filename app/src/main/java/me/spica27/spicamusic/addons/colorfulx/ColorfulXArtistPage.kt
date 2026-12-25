package me.spica27.spicamusic.addons.colorfulx

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.addons.fonts.LookColour
import me.spica27.spicamusic.addons.fonts.LookOpt
import me.spica27.spicamusic.addons.fonts.RoleStyle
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

/** The page's own text and icon colors: [first] for main text and icons, [second] for second lines. */
internal class PageTextPalette(
    val first: Color,
    val second: Color,
)

/** null = the page keeps its normal colors. */
internal val LocalPageTextPalette = staticCompositionLocalOf<PageTextPalette?> { null }

/** Used for the moment the cover is still being read. */
private val Placeholder =
    ColorfulXArtworkLook(
        colors = listOf(ColorfulXColor(0.12f, 0.12f, 0.14f)),
        title = ColorfulXColor(1f, 1f, 1f),
        body = ColorfulXColor(0.8f, 0.8f, 0.82f),
        textSwatches = emptyList(),
        backgroundSwatches = emptyList(),
    )

private data class LookKey(
    val artwork: String,
    val maxColors: Int,
    val saturation: Float,
    val brightness: Float,
    val repeats: Boolean,
)

/** So a page that is opened again has its colors on the first frame. */
private val looks = LruCache<LookKey, ColorfulXArtworkLook>(64)

/**
 * Wraps the new artist page. While "Apply to: Artist page" is on, every color of the page comes
 * from the artist cover, so the app's light or dark theme has no effect on it. The Fonts add-on
 * keeps its fonts, sizes and shadows, but not its text colors.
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

    val look = if (on) rememberCoverLook(artist.artwork(), settings) else null
    val gradient = look?.let { ArtistGradient(settings, it.colors) }
    val palette = look?.let { PageTextPalette(it.title.toColor(), it.body.toColor()) }

    val current = MaterialTheme.colorScheme
    val scheme = if (look != null && palette != null) pageScheme(look, palette) else current
    val fonts = LocalFontRoles.current
    val pageFonts = remember(fonts, on) { if (on) fonts?.mapValues { it.value.withoutColor() } else fonts }
    val contentColor = palette?.first ?: LocalContentColor.current

    if (on) LightStatusIcons(lightTheme = current.background.luminance() >= 0.5f)

    // Always the same tree, so switching it on or off does not rebuild the page.
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalArtistGradient provides gradient,
            LocalPageTextPalette provides palette,
            LocalFontRoles provides pageFonts,
            content = content,
        )
    }
}

private fun ColorfulXColor.toColor() = Color(r, g, b)

/** A color scheme made only from the cover colors. It never depends on the app theme. */
private fun pageScheme(
    look: ColorfulXArtworkLook,
    palette: PageTextPalette,
): ColorScheme {
    val page = lerp(look.colors.first().toColor(), Color.Black, 0.85f)
    val raised = lerp(page, Color.White, 0.08f)
    val first = palette.first
    val second = palette.second
    return darkColorScheme(
        primary = first,
        onPrimary = page,
        primaryContainer = first,
        onPrimaryContainer = page,
        secondary = second,
        onSecondary = page,
        secondaryContainer = first.copy(alpha = 0.18f),
        onSecondaryContainer = first,
        background = page,
        onBackground = first,
        surface = page,
        onSurface = first,
        surfaceVariant = raised,
        onSurfaceVariant = second,
        surfaceContainerLowest = page,
        surfaceContainerLow = raised,
        surfaceContainer = raised,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
        outline = second,
        outlineVariant = second.copy(alpha = 0.3f),
    )
}

/** The same font style, with its own color choice switched off. */
private fun RoleStyle.withoutColor(): RoleStyle {
    val textLook = look ?: return this
    return RoleStyle(
        family = family,
        weight = weight,
        synthesis = synthesis,
        scale = scale,
        script = script,
        look = textLook.copy(values = textLook.values + (LookOpt.Colour to LookColour.Current.toFloat())),
        def = def,
    )
}

// How many artist pages want light status bar icons, so a page that closes late does not undo it.
private var lightIconPages = 0

/** White status bar icons while the page is shown, also in the light theme. */
@Composable
private fun LightStatusIcons(lightTheme: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, lightTheme) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        lightIconPages++
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            lightIconPages--
            if (lightIconPages == 0) controller?.isAppearanceLightStatusBars = lightTheme
        }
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
private fun rememberCoverLook(
    artwork: MusicArtwork?,
    s: ColorfulXSettings,
): ColorfulXArtworkLook {
    val config by ThumbRuntime.config.collectAsStateWithLifecycle()
    val thumbPx = if (config.active) config.choice[ThumbGroup.Album] else null
    val key = LookKey(artwork?.toString().orEmpty(), s.maxColors, s.saturationBoost, s.brightnessLimit, s.repeats)
    val result by produceState(looks.get(key) ?: Placeholder, key) {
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
                        ColorfulXArtworkPalette.lookFromBitmap(it, s.maxColors, s.saturationBoost, s.brightnessLimit, s.repeats)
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
    return result
}

private fun decodeSmall(data: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 128 && bounds.outHeight / (sample * 2) >= 128) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(data, 0, data.size, options)
}
