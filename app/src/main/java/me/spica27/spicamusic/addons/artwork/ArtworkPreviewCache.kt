package me.spica27.spicamusic.addons.artwork

import android.content.Context
import java.io.File

/** Downloaded video previews are only needed while the Artwork panel shows them. */
internal fun deleteArtworkPreviews(context: Context) {
    context.cacheDir
        .listFiles()
        ?.filter { it.isFile && it.name.startsWith("artwork_preview_") }
        ?.forEach { it.delete() }
}
