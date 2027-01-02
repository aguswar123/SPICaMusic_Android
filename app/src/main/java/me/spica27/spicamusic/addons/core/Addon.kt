package me.spica27.spicamusic.addons.core

import androidx.annotation.StringRes
import me.spica27.spicamusic.addons.amlldb.AmllDbAddon
import me.spica27.spicamusic.addons.artwork.ArtworkAddon
import me.spica27.spicamusic.addons.betterlyrics.BetterLyricsAddon
import me.spica27.spicamusic.addons.library.NormalCornersAddon
import me.spica27.spicamusic.addons.lyricsplus.LyricsPlusAddon
import me.spica27.spicamusic.addons.navbar.HideNavBarAddon

/** One optional feature that can be switched on or off by the user. */
interface Addon {
    /** Stable id, used for the stored switch key (`addon_<id>`). Never change it. */
    val id: String

    @get:StringRes
    val titleRes: Int

    @get:StringRes
    val descriptionRes: Int

    val defaultEnabled: Boolean
        get() = false
}

/** Every simple (switch only) add-on is registered here. Add new ones to [all]. */
object AddonRegistry {
    val all: List<Addon> = listOf(HideNavBarAddon, ArtworkAddon, NormalCornersAddon, AmllDbAddon, BetterLyricsAddon, LyricsPlusAddon)
}
