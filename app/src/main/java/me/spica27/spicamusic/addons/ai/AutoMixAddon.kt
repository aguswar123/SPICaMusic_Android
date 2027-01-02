package me.spica27.spicamusic.addons.ai

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/**
 * AutoMix (port of Coda's). It has its own menu (Add-ons -> AI -> AutoMix), so it is not
 * listed in AddonRegistry.all.
 */
object AutoMixAddon : Addon {
    override val id = "automix"
    override val titleRes = R.string.automix_title
    override val descriptionRes = R.string.automix_desc
}
