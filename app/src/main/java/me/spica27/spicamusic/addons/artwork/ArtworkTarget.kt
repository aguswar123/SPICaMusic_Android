package me.spica27.spicamusic.addons.artwork

import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist

/** What the artwork belongs to: an artist, or one album. */
internal data class ArtworkTarget(
    val isAlbum: Boolean,
    /** Artist name, or album title. */
    val name: String,
    /** The album's artist. Empty for artists and when unknown. */
    val artist: String = "",
) {
    /** What saved artwork is found by. Artists keep the name alone, as saved before albums existed. */
    val identity: String get() = if (isAlbum) "album\u0000$name\u0000$artist" else name

    /** Folders below "SPICa Artwork". */
    val folder: List<String>
        get() = if (isAlbum) listOf("Albums", "${artist.ifBlank { "Unknown artist" }} - $name") else listOf(name)

    val query: String get() = if (isAlbum) "$artist $name".trim() else name
}

internal fun Artist.artworkTarget() = ArtworkTarget(isAlbum = false, name = name)

internal fun Album.artworkTarget() = ArtworkTarget(isAlbum = true, name = title, artist = artist)

/** An Apple Music album link: its country and album number. */
internal data class AppleAlbumLink(
    val country: String,
    val id: Long,
) {
    companion object {
        private val PATTERN = Regex("music\\.apple\\.com/([a-z]{2})/album/(?:[^/?]+/)?(\\d+)")

        fun parse(text: String): AppleAlbumLink? {
            val match = PATTERN.find(text) ?: return null
            val id = match.groupValues[2].toLongOrNull() ?: return null
            return AppleAlbumLink(match.groupValues[1], id)
        }
    }
}
