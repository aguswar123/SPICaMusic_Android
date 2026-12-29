package me.spica27.spicamusic.addons.player

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.colorfulx.ColorfulXArtworkPalette

/** The two ends of the player's background gradient. */
private data class CoverColors(
    val top: Color,
    val bottom: Color,
)

private val Plain = CoverColors(Color(0xFF2C2C2E), Color(0xFF1C1C1E))

// The last result, so that opening the player again starts in the right colors.
private var lastBitmap: ImageBitmap? = null
private var lastColors = Plain

/** A still, soft gradient made from the cover's colors. */
@Composable
internal fun PlayerCoverGradient(
    art: StemfyArt,
    modifier: Modifier = Modifier,
) {
    val target by produceState(lastColors, art.bitmap, art.loading) {
        val bitmap = art.bitmap
        if (bitmap == null) {
            // While the first picture loads, keep what is there.
            if (!art.loading) value = Plain
        } else if (bitmap === lastBitmap) {
            value = lastColors
        } else {
            val found = withContext(Dispatchers.Default) { coverColors(bitmap) }
            lastBitmap = bitmap
            lastColors = found
            value = found
        }
    }
    val top by animateColorAsState(target.top, tween(400), label = "coverTop")
    val bottom by animateColorAsState(target.bottom, tween(400), label = "coverBottom")
    Box(modifier.background(Brush.verticalGradient(listOf(top, bottom))))
}

private fun coverColors(image: ImageBitmap): CoverColors =
    runCatching {
        val source = image.asAndroidBitmap()
        // The pixels of a hardware bitmap can't be read, so read a copy.
        val bitmap =
            if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
        val colors =
            ColorfulXArtworkPalette
                .lookFromBitmap(bitmap, 3, 0.2f, 0.55f, false)
                .colors
                .map { Color(it.r, it.g, it.b) }
        // Darkened a little, so the white text stays readable.
        CoverColors(
            top = lerp(colors.first(), Color.Black, 0.1f),
            bottom = lerp(colors.getOrElse(1) { colors.first() }, Color.Black, 0.35f),
        )
    }.getOrDefault(Plain)
