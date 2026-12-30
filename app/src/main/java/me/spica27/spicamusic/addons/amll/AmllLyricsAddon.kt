package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager

/** Apple Music-like lyrics. Switch is in Settings -> Add-ons. */
object AmllLyricsAddon : Addon {
    override val id = "amll_lyrics"
    override val titleRes = R.string.amll_title
    override val descriptionRes = R.string.amll_desc
}

@Composable
internal fun rememberAmllActive(): Boolean {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(AmllLyricsAddon) }
    val active by flow.collectWarm("amll_lyrics_active", false)
    return active
}
