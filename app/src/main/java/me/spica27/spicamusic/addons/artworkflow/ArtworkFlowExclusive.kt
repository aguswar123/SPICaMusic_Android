// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import android.content.Context
import android.widget.Toast
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.ColorfulXStore
import me.spica27.spicamusic.core.preferences.PreferencesManager

// Only one add-on background can be on the player. Each side calls these when it is switched on.

/** Artwork flow takes the player: switches ColorfulX's "Apply to: Player" off and says so. */
internal suspend fun takePlayerFromColorfulX(
    context: Context,
    prefs: PreferencesManager,
) {
    val store = ColorfulXStore(prefs)
    val now = store.flow.first()
    if (!now.applyPlayer) return
    store.save(now, now.copy(applyPlayer = false))
    Toast.makeText(context, R.string.artworkflow_colorfulx_off, Toast.LENGTH_LONG).show()
}

/** ColorfulX takes the player: switches Artwork flow's "Apply to: Player" off and says so. */
internal suspend fun takePlayerFromArtworkFlow(
    context: Context,
    prefs: PreferencesManager,
) {
    val store = ArtworkFlowStore(prefs)
    val now = store.flow.first()
    if (!now.applyPlayer) return
    store.save(now.copy(applyPlayer = false))
    Toast.makeText(context, R.string.artworkflow_flow_off, Toast.LENGTH_LONG).show()
}
