package me.spica27.spicamusic.addons.storage

import android.content.Context
import me.spica27.spicamusic.addons.artwork.ArtworkTarget
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import kotlinx.coroutines.flow.first
import java.io.File
import java.security.MessageDigest

internal data class StorageFile(
    val path: String,
    val name: String,
    val detail: String,
    val bytes: Long,
    val modified: Long,
    val unused: Boolean,
    /** External videos: the same file is also stored inside the app. */
    val inApp: Boolean = false,
)

internal class StorageSub(
    val title: String,
    val files: List<StorageFile>,
) {
    val bytes = files.sumOf { it.bytes }
}

internal class StorageGroup(
    val title: String,
    val color: Long,
    val subs: List<StorageSub>,
) {
    val bytes = subs.sumOf { it.bytes }
}

// Same rules as ArtistArtworkStore: file name = SHA-1 of the identity, custom id comes from it.
internal fun sha1(text: String) =
    MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

private fun customId(key: String) = (1L shl 52) + key.take(10).toLong(16)

/** Reads every file of the app once and puts it in exactly one sub group. Call off the main thread. */
internal suspend fun scanStorage(
    context: Context,
    songs: ISongRepository,
    albums: IAlbumRepository,
    artists: IArtistRepository,
): List<StorageGroup> {
    val byKey = HashMap<String, ArtworkTarget>()
    val songNames = HashMap<Long, String>()
    val albumNames = HashMap<Long, String>()
    val artistNames = HashMap<Long, String>()

    songs.getAllSongs().forEach { songNames[it.mediaStoreId] = it.displayName }
    albums.getAllAlbumsFlow().first().forEach { album ->
        val target = album.artworkTarget()
        val key = sha1(target.identity)
        byKey[key] = target
        albumNames[album.coverMediaStoreId] = album.title
        albumNames[customId(key)] = album.title
    }
    artists.getAllArtistsFlow().first().forEach { artist ->
        val target = artist.artworkTarget()
        val key = sha1(target.identity)
        val name = artist.name.ifBlank { "Unknown artist" }
        byKey[key] = target
        artistNames[artist.coverMediaStoreId] = name
        artistNames[customId(key)] = name
    }

    val found = HashMap<String, MutableList<StorageFile>>()

    fun add(
        sub: String,
        file: File,
        name: String = file.name,
        detail: String = "",
        unused: Boolean = false,
    ) {
        found.getOrPut(sub) { mutableListOf() } +=
            StorageFile(file.path, name, detail, file.length(), file.lastModified(), unused)
    }

    fun addOwned(
        file: File,
        artistSub: String,
        albumSub: String,
        type: String,
    ) {
        val target = byKey[file.name]
        // A file that matches nothing is listed with the artists.
        val sub = if (target?.isAlbum == true) albumSub else artistSub
        add(sub, file, target?.name?.ifBlank { "Unknown" } ?: file.name, type, target == null)
    }

    val data = context.dataDir
    data.walkTopDown().filter { it.isFile }.forEach { file ->
        val parts = file.relativeTo(data).invariantSeparatorsPath.split('/')
        val top = parts.getOrNull(0)
        val second = parts.getOrNull(1).orEmpty()
        when {
            // add-on hook: saved AutoMix analysis, one file per song named "<mediaStoreId>_...".
            top == "files" && second == "automix_analysis" -> {
                val song = songNames[file.name.substringBefore('_').toLongOrNull() ?: 0L]
                add("a_analysis", file, song ?: file.name, unused = song == null)
            }
            // add-on hook: the downloaded AutoMix beat model.
            top == "files" && second == "automix_models" -> add("a_model", file, file.name)
            top == "files" && second == "artist_video" -> addOwned(file, "v_artist", "v_album", "Video")
            top == "files" && second == "artist_art" -> addOwned(file, "p_artist", "p_album", "Photo")
            top == "files" && second == "artist_logo" -> addOwned(file, "p_artist", "p_album", "Logo")
            top == "files" && second == "thumbs" && parts.size > 3 -> {
                val folder = parts[2]
                val (sub, names) =
                    when {
                        folder.startsWith("song_") -> "t_song" to songNames
                        folder.startsWith("album2_") -> "t_album" to albumNames
                        folder.startsWith("artist_") -> "t_artist" to artistNames
                        folder.startsWith("cover_") -> "c_album" to albumNames
                        folder.startsWith("artistcover_") -> "c_artist" to artistNames
                        else -> "o_data" to null
                    }
                val name = names?.get(file.name.substringBefore('_').toLongOrNull() ?: 0L)
                val kind = if (parts.size > 4 && parts[3].startsWith("blur_")) "Blurred card" else "Picture"
                add(sub, file, name ?: file.name, "$kind · ${folder.substringAfterLast('_')} px", names != null && name == null)
            }
            top == "cache" && second.startsWith("artwork_preview_") -> add("o_preview", file)
            top == "cache" && second == "landscapist_cache" -> add("o_image", file)
            else -> add("o_data", file, parts.joinToString("/"))
        }
    }
    context.getExternalFilesDir(null)?.parentFile?.walkTopDown()?.filter { it.isFile }?.forEach { add("o_data", it) }
    val info = context.applicationInfo
    (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).forEach { add("o_app", File(it)) }

    fun sub(
        id: String,
        title: String,
    ) = StorageSub(title, found[id].orEmpty().sortedByDescending { it.bytes })

    return listOf(
        StorageGroup("Videos", 0xFF3B82E0, listOf(sub("v_artist", "Artist videos"), sub("v_album", "Album videos"))),
        StorageGroup(
            "Thumbnails",
            0xFF9D75E3,
            listOf(sub("t_song", "Song thumbnails"), sub("t_album", "Album thumbnails"), sub("t_artist", "Artist thumbnails")),
        ),
        StorageGroup("Covers", 0xFF3ECFC6, listOf(sub("c_album", "Album covers"), sub("c_artist", "Artist covers"))),
        StorageGroup(
            "Custom photos and logos",
            0xFF61C452,
            listOf(sub("p_artist", "Artist photos and logos"), sub("p_album", "Album photos and logos")),
        ),
        StorageGroup(
            "Other",
            0xFFE9A32F,
            listOf(sub("o_preview", "Video previews"), sub("o_image", "Image cache"), sub("o_data", "Other data"), sub("o_app", "The app itself")),
        ),
        // Last, so the other groups keep their colors.
        StorageGroup("AutoMix", 0xFFE0567A, listOf(sub("a_analysis", "Song analysis"), sub("a_model", "Beat model"))),
    )
}
