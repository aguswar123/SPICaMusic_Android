package me.spica27.spicamusic.addons.colorfulx

import androidx.datastore.preferences.core.stringPreferencesKey

/** One artist's "Edit view" settings. null = automatic colors, or the general ColorfulX value. */
internal data class ArtistView(
    val first: Int? = null,
    val second: Int? = null,
    val background: Int? = null,
    val speed: Float? = null,
    val brightness: Float? = null,
    val third: Int? = null,
    val featured: Float? = null,
    val tintLogo: Boolean = true,
) {
    /** The general settings with this artist's choices on top. */
    fun applyTo(general: ColorfulXSettings) =
        general.copy(
            artTitle = first,
            artBody = second,
            artBackground = background,
            speed = speed ?: general.speed,
            brightnessLimit = brightness ?: general.brightnessLimit,
            artThird = third,
            featuredAlpha = featured ?: general.featuredAlpha,
            tintLogo = tintLogo,
        )

    /** "first;second;background;speed;brightness;third;featured;logo", empty parts mean the default. */
    fun encode() =
        listOf(
            ColorfulXStore.encodeColor(first),
            ColorfulXStore.encodeColor(second),
            ColorfulXStore.encodeColor(background),
            speed?.toString().orEmpty(),
            brightness?.toString().orEmpty(),
            ColorfulXStore.encodeColor(third),
            featured?.toString().orEmpty(),
            if (tintLogo) "" else "0",
        ).joinToString(";")

    companion object {
        /** By name, so the settings stay after a rescan of the library. */
        fun key(artistName: String) = stringPreferencesKey("colorfulx_artist_view_$artistName")

        fun albumKey(
            title: String,
            artist: String,
        ) = stringPreferencesKey("colorfulx_album_view_${artist}_$title")

        fun decode(text: String): ArtistView {
            val parts = text.split(";")
            // Settings saved before the third color have 5 parts.
            if (parts.size < 5) return ArtistView()
            return ArtistView(
                first = ColorfulXStore.decodeColor(parts[0]),
                second = ColorfulXStore.decodeColor(parts[1]),
                background = ColorfulXStore.decodeColor(parts[2]),
                speed = parts[3].toFloatOrNull()?.coerceIn(ColorfulXLimits.speed),
                brightness = parts[4].toFloatOrNull()?.coerceIn(ColorfulXLimits.brightnessLimit),
                third = parts.getOrNull(5)?.let { ColorfulXStore.decodeColor(it) },
                featured = parts.getOrNull(6)?.toFloatOrNull()?.coerceIn(ColorfulXLimits.featuredAlpha),
                tintLogo = parts.getOrNull(7) != "0",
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
            third = edited.artThird,
            featured = edited.featuredAlpha.takeIf { it != general.featuredAlpha },
            tintLogo = edited.tintLogo,
        )
    }
}
