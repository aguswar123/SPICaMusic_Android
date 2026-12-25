package me.spica27.spicamusic.addons.colorfulx

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.artwork.ArtistArtworkStore
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.core.putWarm
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.ArtworkLoader
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import org.koin.core.context.GlobalContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal data class LookKey(
    val artwork: String,
    val maxColors: Int,
    val saturation: Float,
    val brightness: Float,
    val repeats: Boolean,
) {
    companion object {
        fun of(
            artwork: MusicArtwork?,
            s: ColorfulXSettings,
        ) = LookKey(artwork?.let { "${it.mediaStoreId}:${it.size}" }.orEmpty(), s.maxColors, s.saturationBoost, s.brightnessLimit, s.repeats)
    }
}

/**
 * The cover colors of every artist and album page, worked out ahead of time and saved, so a page
 * opens in its colors on the first frame. Also reads the ColorfulX settings and each page's
 * "Edit view" at app start for the same reason.
 */
internal object ColorfulXLookIndex {
    private const val SAVE_EVERY = 25
    private const val MAX_ENTRIES = 4000
    private val looks = ConcurrentHashMap<LookKey, ColorfulXArtworkLook>()

    private class Wanted(
        val artwork: MusicArtwork,
        val settings: ColorfulXSettings,
        val group: ThumbGroup,
    )

    fun get(key: LookKey): ColorfulXArtworkLook? = looks[key]

    /** Reads the cover (saved thumbnail first) and picks its colors. null = it could not be read. */
    suspend fun compute(
        artwork: MusicArtwork,
        s: ColorfulXSettings,
        group: ThumbGroup,
    ): ColorfulXArtworkLook? =
        withContext(Dispatchers.Default) {
            val key = LookKey.of(artwork, s)
            looks[key] ?: try {
                val config = ThumbRuntime.config.value
                val thumbPx = if (config.active) config.choice[group] else null
                val bitmap =
                    thumbPx?.let { ThumbStore.load(group, it, artwork) }
                        ?: ArtworkLoader.musicFetcher?.loadArtworkBytes(artwork)?.let { decodeSmall(it) }
                bitmap
                    ?.let { ColorfulXArtworkPalette.lookFromBitmap(it, s.maxColors, s.saturationBoost, s.brightnessLimit, s.repeats) }
                    ?.also { looks[key] = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Cover colors failed: %s", artwork)
                null
            }
        }

    /** Started once from App.onCreate (after Koin). */
    @OptIn(FlowPreview::class)
    fun start(
        scope: CoroutineScope,
        context: Context,
        albums: IAlbumRepository,
        artists: IArtistRepository,
    ) {
        val file = File(context.applicationContext.filesDir, "colorfulx_looks.tsv")
        val prefs = GlobalContext.get().get<PreferencesManager>()
        val active = AddonManager(AddonPreferences(prefs)).isActive(ColorfulXAddon)
        val settings = ColorfulXStore(prefs).flow
        // Same keys as the page reads, so its first frame already has them.
        scope.launch(Dispatchers.Main) { active.collect { putWarm("warm_colorfulx_active", it) } }
        scope.launch(Dispatchers.Main) { settings.collect { putWarm("warm_colorfulx_settings", it) } }
        scope.launch(Dispatchers.Default) {
            load(file)
            combine(
                active,
                settings,
                albums.getAllAlbumsFlow(),
                artists.getAllArtistsFlow(),
                // A new or restored picture from the Artwork add-on.
                snapshotFlow { ArtistArtworkStore.pictureState() },
            ) { on, s, albumList, artistList, _ ->
                if (!on) {
                    emptyList()
                } else {
                    val pages = ArrayList<Wanted>()
                    if (s.applyArtist) {
                        artistList.forEach { artist ->
                            val view = view(prefs, ArtistView.key(artist.name))
                            artist.artwork()?.let { pages += Wanted(it, view.applyTo(s), ThumbGroup.Artist) }
                        }
                    }
                    if (s.applyAlbum) {
                        albumList.forEach { album ->
                            val view = view(prefs, ArtistView.albumKey(album.title, album.artist))
                            album.artwork()?.let { pages += Wanted(it, view.applyTo(s), ThumbGroup.Album) }
                        }
                    }
                    pages
                }
            }.distinctUntilChanged { old, new ->
                old.size == new.size &&
                    old.indices.all { LookKey.of(old[it].artwork, old[it].settings) == LookKey.of(new[it].artwork, new[it].settings) }
            }.debounce(1_500)
                .collectLatest { build(file, it) }
        }
    }

    /** The page's "Edit view", also remembered for its first frame. */
    private suspend fun view(
        prefs: PreferencesManager,
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
    ): ArtistView {
        val text = prefs.getString(key, "").first()
        withContext(Dispatchers.Main) { putWarm(key.name, text) }
        return ArtistView.decode(text)
    }

    private suspend fun build(
        file: File,
        pages: List<Wanted>,
    ) {
        if (pages.isEmpty()) return
        // The image loader is set up during app start.
        while (ArtworkLoader.musicFetcher == null) delay(200)
        var made = 0
        withContext(Dispatchers.Default) {
            pages.forEach { page ->
                ensureActive()
                if (looks.containsKey(LookKey.of(page.artwork, page.settings))) return@forEach
                if (compute(page.artwork, page.settings, page.group) != null && ++made % SAVE_EVERY == 0) save(file)
            }
            if (looks.size > MAX_ENTRIES) {
                looks.keys.retainAll(pages.mapTo(HashSet()) { LookKey.of(it.artwork, it.settings) })
            }
            if (made > 0) save(file)
        }
    }

    private fun save(file: File) {
        runCatching {
            val temp = File(file.path + ".tmp")
            temp.bufferedWriter().use { out ->
                looks.forEach { (key, look) ->
                    if ('\t' in key.artwork || '\n' in key.artwork) return@forEach
                    val fields =
                        listOf(
                            key.artwork,
                            key.maxColors.toString(),
                            key.saturation.toString(),
                            key.brightness.toString(),
                            key.repeats.toString(),
                            text(look.colors),
                            text(listOf(look.title)),
                            text(listOf(look.body)),
                            text(look.textSwatches),
                            text(look.backgroundSwatches),
                        )
                    out.appendLine(fields.joinToString("\t"))
                }
            }
            temp.renameTo(file)
        }.onFailure { Timber.w(it, "Cover colors not saved") }
    }

    private fun load(file: File) {
        if (!file.exists()) return
        runCatching {
            file.forEachLine { line ->
                runCatching {
                    val f = line.split('\t')
                    val key = LookKey(f[0], f[1].toInt(), f[2].toFloat(), f[3].toFloat(), f[4].toBoolean())
                    looks[key] =
                        ColorfulXArtworkLook(
                            colors = colors(f[5]),
                            title = colors(f[6]).first(),
                            body = colors(f[7]).first(),
                            textSwatches = colors(f[8]),
                            backgroundSwatches = colors(f[9]),
                        )
                }
            }
        }.onFailure { Timber.w(it, "Cover colors not read") }
    }

    private fun text(colors: List<ColorfulXColor>) = colors.joinToString(":") { "${it.r},${it.g},${it.b},${it.a}" }

    private fun colors(text: String): List<ColorfulXColor> =
        text.split(':').filter { it.isNotEmpty() }.map { color ->
            val (r, g, b, a) = color.split(',').map { it.toFloat() }
            ColorfulXColor(r, g, b, a)
        }

    private fun decodeSmall(data: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 128 && bounds.outHeight / (sample * 2) >= 128) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(data, 0, data.size, options)
    }
}
