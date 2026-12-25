package me.spica27.spicamusic.addons.colorfulx

import androidx.datastore.preferences.core.Preferences
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.SideEffect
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

private const val ARTIST_SAVE_DELAY_MS = 300L

private class ArtistGradient(
    val settings: ColorfulXSettings,
    val colors: List<ColorfulXColor>,
)

/** null = ColorfulX is not used on this page. */
private val LocalArtistGradient = staticCompositionLocalOf<ArtistGradient?> { null }

/**
 * The page's own colors: [first] for main text and icons, [second] for second lines, [third] for the
 * artist name and bubbles. [featured] is for featured artists, [logo] tints the logo (null = not).
 */
internal data class PageTextPalette(
    val first: Color,
    val second: Color,
    val third: Color,
    val featured: Color,
    val logo: Color?,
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
) = ColorfulXPageTheme(
    pageId = ArtistViewUi.artistPage(artist.artistId),
    viewKey = remember(artist.name) { ArtistView.key(artist.name) },
    applies = { it.applyArtist },
    thumb = ThumbGroup.Artist,
    artwork = { artist.artwork() },
    content = content,
)

/** The same for the new album page, while "Apply to: Album page" is on. */
@Composable
internal fun ColorfulXAlbumTheme(
    album: Album,
    content: @Composable () -> Unit,
) = ColorfulXPageTheme(
    pageId = ArtistViewUi.albumPage(album.id),
    viewKey = remember(album.title, album.artist) { ArtistView.albumKey(album.title, album.artist) },
    applies = { it.applyAlbum },
    thumb = ThumbGroup.Album,
    artwork = { album.artwork() },
    content = content,
)

@Composable
private fun ColorfulXPageTheme(
    pageId: String,
    viewKey: Preferences.Key<String>,
    applies: (ColorfulXSettings) -> Boolean,
    thumb: ThumbGroup,
    artwork: () -> MusicArtwork?,
    content: @Composable () -> Unit,
) {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val activeFlow = remember(manager) { manager.isActive(ColorfulXAddon) }
    val active by activeFlow.collectWarm("warm_colorfulx_active", false)
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    val on = active && applies(settings)

    // This page's own settings ("Edit view"). [edit] follows the editor before it is saved.
    val scope = rememberCoroutineScope()
    val savedFlow = remember(prefs, viewKey) { prefs.getString(viewKey, "") }
    val savedText by savedFlow.collectWarm(viewKey.name, "")
    var edit by remember(viewKey) { mutableStateOf<ArtistView?>(null) }
    val view = edit ?: ArtistView.decode(savedText)
    val live = view.applyTo(settings)

    fun save() {
        val text = edit?.encode() ?: return
        scope.launch { prefs.setString(viewKey, text) }
    }
    LaunchedEffect(edit) {
        if (edit != null) {
            delay(ARTIST_SAVE_DELAY_MS)
            save()
        }
    }

    val look = if (on) rememberCoverLook(artwork(), live, thumb) else null
    val gradient =
        look?.let { found ->
            val colors = remember(found, live.artBackground) { live.artBackground?.let { backgroundVariants(it) } ?: found.colors }
            ArtistGradient(live, colors)
        }
    val palette =
        look?.let {
            val first = live.artTitle?.let { argb -> Color(argb) } ?: it.title.toColor()
            // Automatic third color = the First color.
            val third = live.artThird?.let { argb -> Color(argb) } ?: first
            PageTextPalette(
                first = first,
                second = live.artBody?.let { argb -> Color(argb) } ?: it.body.toColor(),
                third = third,
                featured = first.copy(alpha = live.featuredAlpha),
                logo = third.takeIf { live.tintLogo },
            )
        }

    val current = MaterialTheme.colorScheme
    val scheme = if (gradient != null && palette != null) pageScheme(gradient.colors.first(), palette) else current
    val fonts = LocalFontRoles.current
    val pageFonts = remember(fonts, on) { if (on) fonts?.mapValues { it.value.withoutColor() } else fonts }
    val contentColor = palette?.first ?: LocalContentColor.current

    if (on) LightStatusIcons(lightTheme = current.background.luminance() >= 0.5f)

    // The bottom bar and mini player take the same colors while this page is on top.
    if (on) {
        DisposableEffect(pageId) {
            val id = pageId
            ArtistViewUi.users[id] = (ArtistViewUi.users[id] ?: 0) + 1
            onDispose {
                val left = (ArtistViewUi.users[id] ?: 1) - 1
                if (left > 0) {
                    ArtistViewUi.users[id] = left
                } else {
                    ArtistViewUi.users.remove(id)
                    ArtistViewUi.bars.remove(id)
                }
            }
        }
        SideEffect {
            if (palette != null) {
                val colors = BarColors(palette, scheme)
                val old = ArtistViewUi.bars[pageId]
                if (old?.palette != palette || old?.scheme?.background != scheme.background) {
                    ArtistViewUi.bars[pageId] = colors
                }
            }
        }
    }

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

    // "Edit view" is offered in the bottom bar menu while the page uses ColorfulX.
    if (on) {
        DisposableEffect(Unit) {
            ArtistViewUi.pages++
            onDispose {
                ArtistViewUi.pages--
                ArtistViewUi.open = false
            }
        }
    }
    if (look != null && ArtistViewUi.open) {
        // Outside the page's colors, so the editor itself looks like the rest of the app.
        ArtworkEditSheet(
            live = live,
            look = look,
            onChange = { edit = ArtistView.of(it, settings) },
            artistView = true,
            onDismiss = {
                save()
                ArtistViewUi.open = false
            },
        )
    }
}

/** Connects the bottom bar menu with the artist page. */
internal object ArtistViewUi {
    var pages by mutableIntStateOf(0)
    var open by mutableStateOf(false)

    /** Colors of the open artist and album pages, by page. */
    val bars = mutableStateMapOf<String, BarColors>()
    val users = HashMap<String, Int>()

    fun artistPage(id: Long) = "artist:$id"

    fun albumPage(id: Long) = "album:$id"
}

internal class BarColors(
    val palette: PageTextPalette,
    val scheme: ColorScheme,
)

/** Gives the bottom bar and mini player the artist or album page's colors while that page is on top. */
@Composable
internal fun ColorfulXBarTheme(content: @Composable () -> Unit) {
    val page =
        when (val route = LocalBackStack.current.lastScreenOrNull()) {
            is ArtistDetailRoute -> ArtistViewUi.artistPage(route.artist.artistId)
            is AlbumDetailRoute -> ArtistViewUi.albumPage(route.album.id)
            else -> null
        }
    val bar = page?.let { ArtistViewUi.bars[it] }
    val contentColor = bar?.palette?.first ?: LocalContentColor.current
    MaterialTheme(colorScheme = bar?.scheme ?: MaterialTheme.colorScheme) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalPageTextPalette provides bar?.palette,
            content = content,
        )
    }
}

private fun ColorfulXColor.toColor() = Color(r, g, b)

/** A color scheme made only from the cover colors. It never depends on the app theme. */
private fun pageScheme(
    background: ColorfulXColor,
    palette: PageTextPalette,
): ColorScheme {
    val page = lerp(background.toColor(), Color.Black, 0.85f)
    val raised = lerp(page, Color.White, 0.08f)
    val first = palette.first
    val second = palette.second
    // A very dark First color picked by hand still needs readable text on the Play button.
    val onFirst = if (first.luminance() < 0.18f) Color.White else page
    return darkColorScheme(
        primary = first,
        onPrimary = onFirst,
        primaryContainer = first,
        onPrimaryContainer = onFirst,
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
    thumb: ThumbGroup,
): ColorfulXArtworkLook {
    val config by ThumbRuntime.config.collectAsStateWithLifecycle()
    val thumbPx = if (config.active) config.choice[thumb] else null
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
                        thumbPx?.let { ThumbStore.load(thumb, it, artwork) }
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
