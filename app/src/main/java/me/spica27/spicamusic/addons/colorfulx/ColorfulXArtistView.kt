package me.spica27.spicamusic.addons.colorfulx

import androidx.datastore.preferences.core.stringPreferencesKey

/** One artist's "Edit view" settings. null = automatic colors, or the general ColorfulX value. */
internal data class ArtistView(
    val first: Int? = null,
    val second: Int? = null,
    val background: Int? = null,
    val speed: Float? = null,
    val brightness: Float? = null,
) {
    /** The general settings with this artist's choices on top. */
    fun applyTo(general: ColorfulXSettings) =
        general.copy(
            artTitle = first,
            artBody = second,
            artBackground = background,
            speed = speed ?: general.speed,
            brightnessLimit = brightness ?: general.brightnessLimit,
        )

    /** "first;second;background;speed;brightness", empty parts mean null. */
    fun encode() =
        listOf(
            ColorfulXStore.encodeColor(first),
            ColorfulXStore.encodeColor(second),
            ColorfulXStore.encodeColor(background),
            speed?.toString().orEmpty(),
            brightness?.toString().orEmpty(),
        ).joinToString(";")

    companion object {
        /** By name, so the settings stay after a rescan of the library. */
        fun key(artistName: String) = stringPreferencesKey("colorfulx_artist_view_$artistName")

        fun decode(text: String): ArtistView {
            val parts = text.split(";")
            if (parts.size != 5) return ArtistView()
            return ArtistView(
                first = ColorfulXStore.decodeColor(parts[0]),
                second = ColorfulXStore.decodeColor(parts[1]),
                background = ColorfulXStore.decodeColor(parts[2]),
                speed = parts[3].toFloatOrNull()?.coerceIn(ColorfulXLimits.speed),
                brightness = parts[4].toFloatOrNull()?.coerceIn(ColorfulXLimits.brightnessLimit),
            )
        }

        /** What to keep from the editor: only speed and brightness that differ from the general ones. */
        fun of(
            edited: ColorfulXSettings,
            general: ColorfulXSettings,
        ) = ArtistView(
            first = edited.artTitle,
            second = edited.artBody,
            background = edited.artBackground,
            speed = edited.speed.takeIf { it != general.speed },
            brightness = edited.brightnessLimit.takeIf { it != general.brightnessLimit },
        )
    }
}
