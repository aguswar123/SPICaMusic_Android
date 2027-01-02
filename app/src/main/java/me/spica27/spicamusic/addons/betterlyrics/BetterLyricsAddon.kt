package me.spica27.spicamusic.addons.betterlyrics

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/** Online lyrics from betterlyrics.org. Off = lyrics are loaded exactly as before. */
object BetterLyricsAddon : Addon {
    override val id = "better_lyrics"
    override val titleRes = R.string.better_lyrics_title
    override val descriptionRes = R.string.better_lyrics_desc
}
