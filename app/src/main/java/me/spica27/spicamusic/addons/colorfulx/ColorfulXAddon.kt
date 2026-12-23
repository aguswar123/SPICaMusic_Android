package me.spica27.spicamusic.addons.colorfulx

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/**
 * ColorfulX: an animated multi-color gradient (port of the iOS ColorfulX engine).
 * Later it becomes a color style in Appearance and the background of the app.
 * Its switch is in Settings -> Add-ons.
 */
object ColorfulXAddon : Addon {
    override val id = "colorfulx"
    override val titleRes = R.string.colorfulx_title
    override val descriptionRes = R.string.colorfulx_desc
}
