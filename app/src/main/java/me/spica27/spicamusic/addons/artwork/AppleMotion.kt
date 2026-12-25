package me.spica27.spicamusic.addons.artwork

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Base64

internal data class MotionVariant(
    val artist: String,
    val shape: String,
    val width: Int,
    val height: Int,
    val codec: String,
    val bandwidth: Long,
    val playlist: String,
)

/** The files a variant consists of. Usually it is one single MP4. */
internal data class MotionFiles(
    val urls: List<String>,
)

/** [url] is null when Apple sent no logo. */
internal data class AppleLogo(
    val artist: String,
    val candidates: List<AppleLogoCandidate>,
    val fields: List<String>,
)

internal data class AppleLogoCandidate(
    val field: String,
    /** The end of Apple's own address, to tell what kind of picture it is. */
    val source: String,
    val url: String,
)

/**
 * Apple Music's moving artist pictures and logos. Unofficial: it borrows the public token of Apple's web
 * player (the method of the coverpy tool), so Apple can break it at any time.
 */
internal object AppleMotion {
    private const val ORIGIN = "https://music.apple.com"
    private const val MAX_VIDEO = 300L * 1024 * 1024
    private var token: String? = null

    suspend fun search(
        target: ArtworkTarget,
        link: AppleAlbumLink? = null,
    ): List<MotionVariant> =
        withContext(Dispatchers.IO) {
            if (!target.isAlbum) {
                artists(target.name).flatMap { (id, artist) -> variants("artists", id, artist, "us") }
            } else if (link != null) {
                variants("albums", link.id, target.name, link.country)
            } else {
                // Editions differ: take the first one that has a video.
                albums(target)
                    .asSequence()
                    .map { (id, label) -> variants("albums", id, label, "us") }
                    .firstOrNull { it.isNotEmpty() }
                    .orEmpty()
            }
        }

    /** Ids and labels of albums with exactly this title, or else Apple's first answer. */
    private fun albums(target: ArtworkTarget): List<Pair<Long, String>> {
        val query = URLEncoder.encode(target.query, "UTF-8")
        val results =
            JSONObject(text("https://itunes.apple.com/search?media=music&entity=album&limit=8&term=$query"))
                .getJSONArray("results")
        val items = (0 until results.length()).map { results.getJSONObject(it) }
        val exact = items.filter { it.optString("collectionName").equals(target.name, ignoreCase = true) }
        return exact.ifEmpty { items.take(1) }.take(4).map {
            it.optLong("collectionId") to "${it.optString("collectionName")} · ${it.optString("artistName")}"
        }
    }

    /** Ids and names: only artists with exactly this name, or else Apple's first answer. */
    private fun artists(name: String): List<Pair<Long, String>> {
        val query = URLEncoder.encode(name, "UTF-8")
        val results =
            JSONObject(text("https://itunes.apple.com/search?media=music&entity=musicArtist&limit=4&term=$query"))
                .getJSONArray("results")
        val found =
            (0 until results.length())
                .map { results.getJSONObject(it) }
                .map { it.optLong("artistId") to it.optString("artistName") }
        return found.filter { it.second.equals(name, ignoreCase = true) }.ifEmpty { found.take(1) }
    }

    /**
     * The name logo from Apple's artist data. Apple does not document where it is, so every field
     * with "logo" in its name is accepted. [AppleLogo.fields] lists what came back, for when none does.
     */
    suspend fun logo(name: String): AppleLogo =
        withContext(Dispatchers.IO) {
            val fields = LinkedHashSet<String>()
            artists(name).forEach { (id, artist) ->
                val attributes = attributes("artists", id, "editorialArtwork,editorialVideo") ?: return@forEach
                attributes.optJSONObject("editorialArtwork")?.keys()?.forEach { fields.add(it) }
                val found = ArrayList<AppleLogoCandidate>()
                findLogos(attributes, "", found)
                if (found.isNotEmpty()) return@withContext AppleLogo(artist, found, fields.toList())
            }
            AppleLogo("", emptyList(), fields.toList())
        }

    private fun findLogos(
        node: JSONObject,
        path: String,
        found: MutableList<AppleLogoCandidate>,
    ) {
        val template = node.optString("url")
        if (path.contains("logo", ignoreCase = true) && template.startsWith("https://")) {
            val fullWidth = maxOf(1, node.optInt("width", 1200))
            val width = fullWidth.coerceAtMost(1600)
            val height = maxOf(1, width * node.optInt("height", 600) / fullWidth)
            // The last part picks size and format. Apple often writes "jpg" there, which has no
            // clear background, so it is replaced to get a PNG.
            val url = template.substringBeforeLast('/') + "/${width}x${height}bb.png"
            found += AppleLogoCandidate(path, template.substringAfterLast('/'), url)
        }
        node.keys().forEach { key ->
            node.optJSONObject(key)?.let { findLogos(it, if (path.isEmpty()) key else "$path.$key", found) }
        }
    }

    private fun attributes(
        kind: String,
        id: Long,
        extend: String,
        country: String = "us",
    ): JSONObject? {
        val url = "https://amp-api.music.apple.com/v1/catalog/$country/$kind/$id?extend=$extend"
        val body =
            try {
                text(url, mapOf("Authorization" to "Bearer ${token()}", "Origin" to ORIGIN))
            } catch (e: IOException) {
                token = null
                throw e
            }
        return JSONObject(body)
            .optJSONArray("data")
            ?.optJSONObject(0)
            ?.optJSONObject("attributes")
    }

    private fun variants(
        kind: String,
        id: Long,
        artist: String,
        country: String,
    ): List<MotionVariant> {
        val videos = attributes(kind, id, "editorialVideo", country)?.optJSONObject("editorialVideo") ?: return emptyList()
        val streams = LinkedHashMap<String, String>()
        videos.keys().forEach { key ->
            val video = videos.optJSONObject(key)?.optString("video").orEmpty()
            if (video.startsWith("https://")) streams.putIfAbsent(video, shapeOf(key))
        }
        return streams
            .flatMap { (stream, shape) -> parse(stream, text(stream), artist, shape) }
            // One entry for each size and codec: the best bitrate.
            .groupBy { listOf(it.shape, it.width, it.height, it.codec) }
            .map { group -> group.value.maxBy { it.bandwidth } }
            .sortedWith(compareBy<MotionVariant> { it.shape != "Square" }.thenBy { it.shape }.thenByDescending { it.width })
    }

    private fun shapeOf(key: String): String =
        when {
            "Square" in key || "1x1" in key -> "Square"
            "Tall" in key || "3x4" in key -> "Tall"
            else -> "Wide"
        }

    private fun parse(
        master: String,
        text: String,
        artist: String,
        shape: String,
    ): List<MotionVariant> {
        val lines = text.lines().map { it.trim() }
        return lines.mapIndexedNotNull { index, line ->
            if (!line.startsWith("#EXT-X-STREAM-INF:")) return@mapIndexedNotNull null
            val size = Regex("RESOLUTION=(\\d+)x(\\d+)").find(line) ?: return@mapIndexedNotNull null
            val next =
                lines.drop(index + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                    ?: return@mapIndexedNotNull null
            val codecs = Regex("CODECS=\"([^\"]*)\"").find(line)?.groupValues?.get(1).orEmpty()
            val bandwidth = Regex("[:,]BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLong() ?: 0L
            MotionVariant(
                artist = artist,
                shape = shape,
                width = size.groupValues[1].toInt(),
                height = size.groupValues[2].toInt(),
                codec = if ("avc1" in codecs) "H.264" else if ("hvc1" in codecs || "hev1" in codecs) "HEVC" else codecs,
                bandwidth = bandwidth,
                playlist = URI(master).resolve(next).toString(),
            )
        }
    }

    suspend fun files(variant: MotionVariant): MotionFiles =
        withContext(Dispatchers.IO) {
            val lines = text(variant.playlist).lines().map { it.trim() }
            val init =
                lines.firstOrNull { it.startsWith("#EXT-X-MAP:") }?.let { Regex("URI=\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
            val segments = lines.filter { it.isNotEmpty() && !it.startsWith("#") }
            val urls = (listOfNotNull(init) + segments).map { URI(variant.playlist).resolve(it).toString() }.distinct()
            if (urls.isEmpty()) throw IOException("No video file")
            MotionFiles(urls)
        }

    /** File size in bytes, null = unknown. */
    suspend fun size(files: MotionFiles): Long? = files.urls.singleOrNull()?.let { OnlinePhotos.size(it) }

    suspend fun download(
        files: MotionFiles,
        target: File,
        onProgress: (Float?) -> Unit,
    ) = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        target.outputStream().use { out ->
            var written = 0L
            files.urls.forEach { url ->
                written = copy(url, out, written) { done, total -> onProgress(if (files.urls.size == 1) done.toFloat() / total else null) }
            }
        }
    }

    private suspend fun copy(
        url: String,
        out: OutputStream,
        start: Long,
        progress: (Long, Long) -> Unit,
    ): Long =
        withContext(Dispatchers.IO) {
            val connection = OnlinePhotos.open(url)
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Server error ${connection.responseCode}")
                val total = connection.contentLengthLong
                var written = start
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        written += read
                        if (written > MAX_VIDEO) throw IOException("Video is too large")
                        out.write(buffer, 0, read)
                        if (total > 0) progress(written, total)
                    }
                }
                written
            } finally {
                connection.disconnect()
            }
        }

    private fun text(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): String {
        val connection = OnlinePhotos.open(url)
        headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Server error ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun token(): String {
        token?.let { return it }
        val page = text("$ORIGIN/us/album/1693323844")
        val scripts = Regex("src=\"(/assets/index[^\"]+\\.js)\"").findAll(page).map { it.groupValues[1] }
        for (script in scripts) {
            val found =
                Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+").findAll(text(ORIGIN + script)).firstOrNull {
                    runCatching {
                        val payload = String(Base64.getUrlDecoder().decode(it.value.split('.')[1]))
                        JSONObject(payload).optString("iss") == "AMPWebPlay"
                    }.getOrDefault(false)
                }
            if (found != null) return found.value.also { token = it }
        }
        throw IOException("Apple changed its web page")
    }
}
