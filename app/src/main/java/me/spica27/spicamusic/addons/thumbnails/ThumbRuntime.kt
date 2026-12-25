package me.spica27.spicamusic.addons.thumbnails

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.artwork.ArtworkLoader
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import org.koin.core.context.GlobalContext
import timber.log.Timber
import java.util.concurrent.atomic.AtomicInteger

/** [active] = master AND add-on switch. [choice] = saved px of each group. [version] changes after a build/clear. */
data class ThumbConfig(
    val active: Boolean = false,
    val choice: Map<ThumbGroup, Int> = emptyMap(),
    val version: Int = 0,
)

data class ThumbStats(
    val done: Int,
    val total: Int,
    val bytes: Long,
)

data class GroupProgress(
    val busy: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
)

/** Process-wide state. Started once from App.onCreate (after Koin). */
object ThumbRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _config = MutableStateFlow(ThumbConfig())
    val config: StateFlow<ThumbConfig> = _config.asStateFlow()

    internal lateinit var appContext: Context

    fun px(group: ThumbGroup): Int = _config.value.choice[group] ?: group.sizes[1]

    internal fun bump() = _config.update { it.copy(version = it.version + 1) }

    @OptIn(FlowPreview::class)
    fun start(context: Context) {
        appContext = context.applicationContext
        scope.launch {
            // The old "Album 3 row" group was merged into Album: remove its saved files.
            ThumbStore.clearRetired()
            val koin = GlobalContext.get()
            val prefs = koin.get<PreferencesManager>()
            val manager = AddonManager(AddonPreferences(prefs))
            val sizeFlows =
                ThumbGroup.entries.map { g ->
                    prefs.getFloat(g.sizeKey, 1f).map { g to g.sizes[it.toInt().coerceIn(0, 2)] }
                }
            launch {
                combine(manager.isActive(ThumbnailsAddon), combine(sizeFlows) { it.toMap() }) { a, m -> a to m }
                    .collect { (a, m) -> _config.update { it.copy(active = a, choice = m) } }
            }
            // New songs: keep every group that was built once up to date.
            val songs = koin.get<ISongRepository>()
            val albums = koin.get<IAlbumRepository>()
            combine(
                _config.map { it.active }.distinctUntilChanged(),
                prefs.getFloat(ThumbAutoKey, 1f).map { it >= 0.5f },
                songs.getAllSongsFlow().map { it.size }.distinctUntilChanged(),
                albums.getAllAlbumsFlow().map { it.size }.distinctUntilChanged(),
            ) { active, auto, _, _ -> active && auto }
                .debounce(5_000)
                .collectLatest { go -> if (go) ThumbBuilder.buildBuilt() }
        }
    }
}

/** Where the covers of each group come from (distinct by saved key). */
internal object ThumbSource {
    suspend fun items(group: ThumbGroup): List<MusicArtwork> {
        val koin = GlobalContext.get()
        return when (group) {
            ThumbGroup.Song ->
                koin
                    .get<ISongRepository>()
                    .getAllSongs()
                    .map { it.artwork() }
                    .filter { !it.isEmpty }
                    .distinctBy { it.mediaStoreId to it.size }
            ThumbGroup.Album, ThumbGroup.CoverAlbum ->
                koin
                    .get<IAlbumRepository>()
                    .getAllAlbumsFlow()
                    .first()
                    .mapNotNull { it.artwork() }
                    .distinctBy { it.mediaStoreId }
            ThumbGroup.Artist, ThumbGroup.CoverArtist ->
                koin
                    .get<IArtistRepository>()
                    .getAllArtistsFlow()
                    .first()
                    .mapNotNull { it.artwork() }
                    .distinctBy { it.mediaStoreId }
        }
    }

    suspend fun stats(group: ThumbGroup): ThumbStats {
        val px = ThumbRuntime.px(group)
        var done = 0
        var bytes = 0L
        val items = items(group)
        items.forEach { a ->
            val f = ThumbStore.file(group, px, a)
            if (f.exists()) {
                done++
                bytes += f.length()
            }
        }
        bytes += AlbumBlurBake.bytes(group, px)
        return ThumbStats(done, items.size, bytes)
    }
}

/** Builds only the missing thumbnails; saved ones are skipped. */
object ThumbBuilder {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _progress = MutableStateFlow<Map<ThumbGroup, GroupProgress>>(emptyMap())
    val progress: StateFlow<Map<ThumbGroup, GroupProgress>> = _progress.asStateFlow()
    private val jobs = HashMap<ThumbGroup, Job>()

    fun build(groups: Collection<ThumbGroup>) {
        groups.filter { !it.soon }.forEach { g ->
            synchronized(jobs) {
                val running = jobs[g]?.isActive == true
                if (!running) {
                    jobs[g] = scope.launch { runGroup(g) }
                }
                Unit
            }
        }
    }

    /** Auto build: only groups that already have saved thumbnails. */
    internal suspend fun buildBuilt() {
        val todo = ThumbGroup.entries.filter { !it.soon && ThumbSource.stats(it).done > 0 }
        build(todo)
    }

    fun cancelAll() {
        synchronized(jobs) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
        }
        _progress.value = emptyMap()
    }

    private suspend fun runGroup(group: ThumbGroup) {
        val px = ThumbRuntime.px(group)
        try {
            val items = ThumbSource.items(group)
            val missing = items.filter { !ThumbStore.file(group, px, it).exists() }
            val total = missing.size
            val count = AtomicInteger(0)
            if (total > 0) _progress.update { it + (group to GroupProgress(true, 0, total)) }
            val fetcher = ArtworkLoader.musicFetcher
            val gate = Semaphore(2)
            coroutineScope {
                missing
                    .map { artwork ->
                        async {
                            gate.withPermit {
                                try {
                                    val bytes = fetcher?.loadArtworkBytes(artwork)
                                    // no artwork -> empty marker, so it is not retried every build
                                    val data = if (bytes == null) ByteArray(0) else ThumbStore.encode(bytes, px) ?: ByteArray(0)
                                    ThumbStore.write(group, px, artwork, data)
                                } catch (e: Exception) {
                                    Timber.w(e, "Thumbnail failed: %s", artwork)
                                }
                                val n = count.incrementAndGet()
                                _progress.update { it + (group to GroupProgress(true, n, total)) }
                            }
                        }
                    }.awaitAll()
            }
            // Album and Artist cards with the blur built in, after the plain thumbnails they are made from.
            val spec = AlbumBlurBake.current[group]
            if (spec != null && spec.px == px) {
                val todo = items.filter { !AlbumBlurBake.file(spec, it).exists() }
                todo.forEachIndexed { index, artwork ->
                    _progress.update { it + (group to GroupProgress(true, index, todo.size)) }
                    AlbumBlurBake.loadOrBake(spec, artwork)
                }
            }
        } finally {
            _progress.update { it - group }
            ThumbRuntime.bump()
        }
    }
}
