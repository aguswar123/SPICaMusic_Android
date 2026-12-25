package me.spica27.spicamusic.addons.artwork

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/** Own artwork for artists. Off = every picture stays as before. */
object ArtworkAddon : Addon {
    override val id = "artwork"
    override val titleRes = R.string.artwork_title
    override val descriptionRes = R.string.artwork_desc
}
