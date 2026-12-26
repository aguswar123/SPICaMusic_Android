package me.spica27.spicamusic.addons.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.addons.artistpage.AudioTag
import me.spica27.spicamusic.addons.artistpage.audioTagOf
import me.spica27.spicamusic.addons.artwork.ArtworkFolder
import me.spica27.spicamusic.addons.artwork.ArtworkTarget
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import java.io.File

/** Songs and the videos of the SPICa Artwork folder. Reads only. Call off the main thread. */
internal suspend fun scanExternal(
    context: Context,
    songs: ISongRepository,
    albums: IAlbumRepository,
    artists: IArtistRepository,
): List<StorageGroup> {
    val byTag =
        songs.getAllSongs().groupBy(
            { audioTagOf(it) },
            {
                StorageFile(
                    path = "song_${it.mediaStoreId}",
                    name = it.displayName,
                    detail = "${it.artist} · ${it.codec.uppercase()}",
                    bytes = it.size,
                    modified = 0L,
                    unused = false,
                )
            },
        )

    fun songSub(
        tag: AudioTag?,
        title: String,
    ) = StorageSub(title, byTag[tag].orEmpty().sortedByDescending { it.bytes })

    // Folder name -> who it belongs to, with the same name cleaning as saving uses.
    val targets: List<ArtworkTarget> =
        artists.getAllArtistsFlow().first().map { it.artworkTarget() } +
            albums.getAllAlbumsFlow().first().map { it.artworkTarget() }
    val byFolder =
        targets.groupBy { it.isAlbum to ArtworkFolder.safeName(it.folder.last()).lowercase() }

    val found = runCatching { ArtworkFolder.videos(context) }.getOrNull()
    val videos =
        found.orEmpty().map { video ->
            val matches = byFolder[video.isAlbum to video.folder.lowercase()].orEmpty()
            val appCopies =
                matches
                    .map { File(File(context.filesDir, "artist_video"), sha1(it.identity)) }
                    .filter { it.exists() }
            val inApp = appCopies.any { it.length() == video.bytes }
            val used =
                matches.any {
                    val link = File(File(context.filesDir, "artist_video_link"), sha1(it.identity))
                    link.exists() &&
                        runCatching { DocumentsContract.getDocumentId(Uri.parse(link.readText())) }.getOrNull() == video.id
                }
            val status =
                when {
                    matches.isEmpty() -> "Not matched"
                    used -> "Playing from folder"
                    inApp -> "Also in app"
                    appCopies.isNotEmpty() -> "In app, size differs"
                    else -> "Folder only"
                }
            video.isAlbum to
                StorageFile(video.id, video.folder, status, video.bytes, video.modified, unused = false, inApp = inApp)
        }

    fun videoSub(
        album: Boolean,
        title: String,
    ) = StorageSub(title, videos.filter { it.first == album }.map { it.second }.sortedByDescending { it.bytes })

    return listOf(
        StorageGroup(
            "Songs",
            0L,
            listOf(
                songSub(AudioTag.Atmos, "Dolby Atmos"),
                songSub(AudioTag.HiRes, "Hi-Res"),
                songSub(AudioTag.Lossless, "Lossless"),
                songSub(null, "Other"),
            ),
        ),
        StorageGroup(
            if (found == null) "Videos (folder not set or not readable)" else "Videos",
            0L,
            listOf(videoSub(false, "Artist videos"), videoSub(true, "Album videos")),
        ),
    )
}
