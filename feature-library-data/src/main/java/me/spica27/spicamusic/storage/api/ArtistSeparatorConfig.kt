package me.spica27.spicamusic.storage.api

import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager

/**
 * Settings of the "Artist Separator" add-on. [active] is true only when the add-on system and the
 * add-on are both switched on. When active, these rules replace the built-in artist splitting.
 */
data class ArtistSeparatorConfig(
    val active: Boolean = false,
    /** Ids from [Ids]. */
    val separators: Set<String> = Ids.DEFAULT,
    /** Raw tag strings that must stay whole, normalized with [normalize]. */
    val keepWhole: Set<String> = emptySet(),
) {
    /** Part of the index fingerprint: any change here rebuilds artists without rescanning files. */
    val fingerprint: String
        get() = "ast=${separators.sorted().joinToString(",")};keep=${keepWhole.sorted().joinToString("\n").hashCode()}"

    fun isKept(name: String): Boolean = normalize(name) in keepWhole

    object Ids {
        const val COMMA = "comma"
        const val SLASH = "slash"
        const val SEMICOLON = "semicolon"
        const val AMPERSAND = "amp"
        const val X = "x"
        const val FEAT = "feat"

        val ALL: List<String> = listOf(COMMA, SLASH, SEMICOLON, AMPERSAND, X, FEAT)
        val DEFAULT: Set<String> = setOf(COMMA, SLASH, SEMICOLON, FEAT)
    }

    companion object {
        val OFF = ArtistSeparatorConfig(active = false)

        fun normalize(name: String): String = name.trim().lowercase()
    }
}

/** Reads and writes the Artist Separator settings. Uses the existing add-on switches. */
class ArtistSeparatorPreferences(
    private val prefs: PreferencesManager,
) {
    private val addonPrefs = AddonPreferences(prefs)

    val config: Flow<ArtistSeparatorConfig> =
        combine(
            addonPrefs.masterEnabled,
            addonPrefs.isAddonEnabled(ADDON_ID, false),
            prefs.getString(SEPARATORS_KEY),
            prefs.getString(KEEP_KEY),
        ) { master, own, separators, keep ->
            ArtistSeparatorConfig(
                active = master && own,
                separators = parseSeparators(separators),
                keepWhole = parseKeep(keep),
            )
        }.distinctUntilChanged()

    suspend fun current(): ArtistSeparatorConfig = config.first()

    suspend fun setSeparators(ids: Set<String>) {
        val valid = ids.filter { it in ArtistSeparatorConfig.Ids.ALL }.sorted()
        // "_" marks "none selected", an empty value means "never changed" (use the defaults).
        prefs.setString(SEPARATORS_KEY, if (valid.isEmpty()) "_" else valid.joinToString(","))
    }

    suspend fun setKeepWhole(names: Set<String>) {
        val clean = names.map(ArtistSeparatorConfig::normalize).filter(String::isNotEmpty).toSortedSet()
        prefs.setString(KEEP_KEY, clean.joinToString("\n"))
    }

    private fun parseSeparators(raw: String): Set<String> =
        when {
            raw.isBlank() -> ArtistSeparatorConfig.Ids.DEFAULT
            raw == "_" -> emptySet()
            else -> raw.split(",").filter { it in ArtistSeparatorConfig.Ids.ALL }.toSet()
        }

    private fun parseKeep(raw: String): Set<String> = raw.split("\n").filter(String::isNotEmpty).toSet()

    companion object {
        /** Must match the id of the add-on object in the app module. */
        const val ADDON_ID = "artist_separator"
        private val SEPARATORS_KEY = stringPreferencesKey("artist_separator_separators")
        private val KEEP_KEY = stringPreferencesKey("artist_separator_keep_whole")
    }
}
