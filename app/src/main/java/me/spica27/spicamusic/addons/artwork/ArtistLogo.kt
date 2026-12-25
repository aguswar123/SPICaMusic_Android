package me.spica27.spicamusic.addons.artwork

import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File

private const val LOGO_MAX_SIDE = 1200

/** A name logo ready to draw. A plain white or black logo may be recoloured to stay readable. */
@Immutable
internal class ArtistLogo(
    val image: ImageBitmap,
    private val white: Boolean,
    private val black: Boolean,
) {
    val ratio: Float get() = image.width.toFloat() / image.height

    fun tint(
        darkTheme: Boolean,
    ): ColorFilter? =
        when {
            white && !darkTheme -> ColorFilter.tint(Color.Black)
            black && darkTheme -> ColorFilter.tint(Color.White)
            else -> null
        }
}

private fun decodeLogo(file: File): ArtistLogo? =
    runCatching {
        val bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val side = maxOf(info.size.width, info.size.height)
                if (side > LOGO_MAX_SIDE) {
                    decoder.setTargetSize(
                        maxOf(1, info.size.width * LOGO_MAX_SIDE / side),
                        maxOf(1, info.size.height * LOGO_MAX_SIDE / side),
                    )
                }
            }
        // A small copy tells whether every visible pixel is white, or every one black.
        val small = Bitmap.createScaledBitmap(bitmap, 64, 32, true)
        var white = true
        var black = true
        for (x in 0 until small.width) {
            for (y in 0 until small.height) {
                val pixel = small.getPixel(x, y)
                if (android.graphics.Color.alpha(pixel) < 128) continue
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                if (minOf(r, g, b) < 215) white = false
                if (maxOf(r, g, b) > 40) black = false
            }
        }
        ArtistLogo(bitmap.asImageBitmap(), white, black)
    }.getOrNull()

/** The logo to show in place of the artist's name, null = show the text. */
@Composable
internal fun rememberArtistLogo(target: ArtworkTarget): ArtistLogo? {
    val stamp = ArtistArtworkStore.logoStamp(target)
    return remember(target, stamp) { stamp?.let { decodeLogo(ArtistArtworkStore.logoFile(target)) } }
}

/** The logo at [height], shrunk to fit when it is wider than the space. */
@Composable
internal fun ArtistLogoImage(
    logo: ArtistLogo,
    name: String,
    height: Float,
    modifier: Modifier = Modifier,
    /** Keeps the logo light, as for a dark theme. */
    lightens: Boolean = false,
) {
    Image(
        bitmap = logo.image,
        contentDescription = name,
        modifier = modifier.height(height.dp).aspectRatio(logo.ratio, matchHeightConstraintsFirst = true),
        contentScale = ContentScale.Fit,
        // ColorfulX: the whole logo takes the third color, as tinted custom icons do.
        colorFilter =
            LocalPageTextPalette.current?.logo?.let { ColorFilter.tint(it) }
                ?: logo.tint(lightens || MaterialTheme.colorScheme.background.luminance() < 0.5f),
    )
}
