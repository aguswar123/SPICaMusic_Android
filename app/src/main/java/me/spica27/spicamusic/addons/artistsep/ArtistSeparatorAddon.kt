package me.spica27.spicamusic.addons.artistsep

import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.storage.api.ArtistSeparatorPreferences

/**
 * Splits combined artist names ("A, B") with separators the user picks, and lets the user keep
 * single names whole. Not in AddonRegistry.all because it has its own screen. With the add-on
 * off, artists are built exactly as before.
 */
object ArtistSeparatorAddon : Addon {
    override val id = ArtistSeparatorPreferences.ADDON_ID
    override val titleRes = R.string.artsep_title
    override val descriptionRes = R.string.artsep_desc
}

/** Names that really are one artist although they contain a comma, "&" or "/". Used for the warning only. */
internal object ArtistNameHints {
    private val ONE_NAME =
        setOf(
            "tyler, the creator",
            "earth, wind & fire",
            "earth, wind and fire",
            "crosby, stills, nash & young",
            "crosby, stills & nash",
            "emerson, lake & palmer",
            "peter, paul and mary",
            "peter, paul & mary",
            "simon & garfunkel",
            "hall & oates",
            "brooks & dunn",
            "kool & the gang",
            "sly & the family stone",
            "mumford & sons",
            "ac/dc",
            "ac / dc",
            "k/da",
            "v/a",
        )

    fun looksLikeOneName(name: String): Boolean = name.trim().lowercase() in ONE_NAME
}
