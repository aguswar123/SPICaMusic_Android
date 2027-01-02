package me.spica27.spicamusic.addons.lyricsplus

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/** Online lyrics from a public LyricsPlus server. Off = lyrics are loaded exactly as before. */
object LyricsPlusAddon : Addon {
    override val id = "lyrics_plus"
    override val titleRes = R.string.lyrics_plus_title
    override val descriptionRes = R.string.lyrics_plus_desc
}
