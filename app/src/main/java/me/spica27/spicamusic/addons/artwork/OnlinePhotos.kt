package me.spica27.spicamusic.addons.artwork

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal enum class PhotoSource(
    val label: String,
    val sizes: List<Int>,
) {
    Apple("Apple", listOf(600, 1200, 3000)),
    Deezer("Deezer", listOf(500, 1000)),
}

internal data class OnlinePhoto(
    val source: PhotoSource,
    val artist: String,
    /** Image address without its last "size" part. */
    private val base: String,
) {
    fun url(size: Int): String =
        when (source) {
            PhotoSource.Apple -> "$base/${size}x${size}cc.jpg"
            PhotoSource.Deezer -> "$base/${size}x$size-000000-80-0-0.jpg"
        }
}

/** Artist photos and album covers from Apple and Deezer. No key or account. Both only get the names. */
internal object OnlinePhotos {
    private const val SEPARATOR = " · "
    private const val MAX_BYTES = 30 * 1024 * 1024
    private const val AGENT = "Mozilla/5.0 (Linux; Android) SPICaMusic"

    suspend fun search(
        source: PhotoSource,
        target: ArtworkTarget,
        link: AppleAlbumLink? = null,
    ): List<OnlinePhoto> =
        withContext(Dispatchers.IO) {
            val query = URLEncoder.encode(target.query, "UTF-8")
            if (target.isAlbum) {
                val found = if (source == PhotoSource.Apple) appleAlbums(query, link) else deezerAlbums(query)
                // Exact titles first.
                found.sortedBy { !it.artist.substringBefore(SEPARATOR).equals(target.name, ignoreCase = true) }
            } else {
                val found = if (source == PhotoSource.Apple) apple(query) else deezer(query)
                // Exact name matches first.
                found.sortedBy { !it.artist.equals(target.name, ignoreCase = true) }
            }
        }

    private suspend fun appleAlbums(
        query: String,
        link: AppleAlbumLink?,
    ): List<OnlinePhoto> {
        val address =
            if (link != null) {
                "https://itunes.apple.com/lookup?id=${link.id}&country=${link.country}"
            } else {
                "https://itunes.apple.com/search?media=music&entity=album&limit=8&term=$query"
            }
        val results = JSONObject(text(address)).getJSONArray("results")
        return (0 until results.length()).mapNotNull { index ->
            val item = results.getJSONObject(index)
            val picture = item.optString("artworkUrl100")
            if (!picture.startsWith("https://")) {
                null
            } else {
                val label = item.optString("collectionName") + SEPARATOR + item.optString("artistName")
                OnlinePhoto(PhotoSource.Apple, label, picture.substringBeforeLast('/'))
            }
        }
    }

    private suspend fun deezerAlbums(query: String): List<OnlinePhoto> {
        val data =
            JSONObject(text("https://api.deezer.com/search/album?limit=8&q=$query")).optJSONArray("data")
                ?: throw IOException("Deezer did not answer")
        return (0 until data.length()).mapNotNull { index ->
            val item = data.getJSONObject(index)
            val picture = item.optString("cover_xl")
            if (!picture.startsWith("https://") || "/cover//" in picture) {
                null
            } else {
                val label = item.optString("title") + SEPARATOR + item.optJSONObject("artist")?.optString("name").orEmpty()
                OnlinePhoto(PhotoSource.Deezer, label, picture.substringBeforeLast('/'))
            }
        }
    }

    private suspend fun deezer(query: String): List<OnlinePhoto> {
        val data =
            JSONObject(text("https://api.deezer.com/search/artist?limit=6&q=$query")).optJSONArray("data")
                ?: throw IOException("Deezer did not answer")
        return (0 until data.length()).mapNotNull { index ->
            val item = data.getJSONObject(index)
            val picture = item.optString("picture_xl")
            // An empty id in the address is Deezer's "no photo" placeholder.
            if (!picture.startsWith("https://") || "/artist//" in picture) {
                null
            } else {
                OnlinePhoto(PhotoSource.Deezer, item.optString("name"), picture.substringBeforeLast('/'))
            }
        }
    }

    /** Apple's search has no artist photos, so they are read from each artist's web page. */
    private suspend fun apple(query: String): List<OnlinePhoto> {
        val results =
            JSONObject(text("https://itunes.apple.com/search?media=music&entity=musicArtist&limit=4&term=$query"))
                .getJSONArray("results")
        var failed = 0
        val photos =
            (0 until results.length()).mapNotNull { index ->
                val item = results.getJSONObject(index)
                val page = item.optString("artistLinkUrl").substringBefore('?')
                if (!page.startsWith("https://")) return@mapNotNull null
                val html =
                    try {
                        text(page)
                    } catch (e: IOException) {
                        failed++
                        return@mapNotNull null
                    }
                val tag = Regex("<meta[^>]*property=\"og:image\"[^>]*>").find(html)?.value ?: return@mapNotNull null
                val image = Regex("content=\"([^\"]+)\"").find(tag)?.groupValues?.get(1) ?: return@mapNotNull null
                if ("/image/thumb/" !in image) return@mapNotNull null
                OnlinePhoto(PhotoSource.Apple, item.optString("artistName"), image.substringBeforeLast('/'))
            }
        if (photos.isEmpty() && failed > 0) throw IOException("Apple pages did not open")
        return photos
    }

    /** TheAudioDB's logo of [name] as (artist, address), null = it has none. */
    suspend fun logo(name: String): Pair<String, String>? {
        // "123" is TheAudioDB's public free key.
        val query = URLEncoder.encode(name, "UTF-8")
        val artists =
            JSONObject(text("https://www.theaudiodb.com/api/v1/json/123/search.php?s=$query"))
                .optJSONArray("artists") ?: return null
        val item = artists.optJSONObject(0) ?: return null
        val logo = item.optString("strArtistLogo")
        return if (logo.startsWith("https://")) item.optString("strArtist") to logo else null
    }

    fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", AGENT)
        }

    private suspend fun text(url: String): String = String(download(url), Charsets.UTF_8)

    suspend fun download(
        url: String,
        onProgress: (Float?) -> Unit = {},
    ): ByteArray =
        withContext(Dispatchers.IO) {
            val connection = open(url)
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Server error ${connection.responseCode}")
                }
                val total = connection.contentLengthLong
                val out = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (out.size() + read > MAX_BYTES) throw IOException("File is too large")
                        out.write(buffer, 0, read)
                        onProgress(if (total > 0) (out.size().toFloat() / total).coerceAtMost(1f) else null)
                    }
                }
                out.toByteArray()
            } finally {
                connection.disconnect()
            }
        }

    /** File size in bytes without downloading, null = the server does not say. */
    suspend fun size(url: String): Long? =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = open(url)
                try {
                    connection.requestMethod = "HEAD"
                    connection.setRequestProperty("Accept-Encoding", "identity")
                    connection.contentLengthLong.takeIf { connection.responseCode == HttpURLConnection.HTTP_OK && it > 0 }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }

    suspend fun preview(url: String): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val bytes = download(url)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (e: IOException) {
                null
            }
        }
}
