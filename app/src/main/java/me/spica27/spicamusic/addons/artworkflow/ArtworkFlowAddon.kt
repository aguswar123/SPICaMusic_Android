// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon

/**
 * Artwork flow: a moving background made from the album cover (port of Coda's
 * NowPlayingFluidBackground). Its switch is in Settings -> Add-ons.
 */
object ArtworkFlowAddon : Addon {
    override val id = "artworkflow"
    override val titleRes = R.string.artworkflow_title
    override val descriptionRes = R.string.artworkflow_desc
}
