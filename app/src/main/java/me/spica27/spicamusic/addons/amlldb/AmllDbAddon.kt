package me.spica27.spicamusic.addons.amlldb

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/** Online lyrics from amll-ttml-db. Off = lyrics are loaded exactly as before. */
object AmllDbAddon : Addon {
    override val id = "amll_ttml_db"
    override val titleRes = R.string.amll_db_title
    override val descriptionRes = R.string.amll_db_desc
}
