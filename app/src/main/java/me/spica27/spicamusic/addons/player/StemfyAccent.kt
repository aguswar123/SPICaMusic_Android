package me.spica27.spicamusic.addons.player

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.common.entity.LyricItem

/** The cover's liveliest color, made light enough to read on the player. White while unknown or for a gray cover. */
@Composable
internal fun rememberStemfyAccent(cover: ImageBitmap?): Color {
    val accent by produceState(Color.White, cover) {
        value = withContext(Dispatchers.Default) { cover?.let { accentOf(it) } ?: Color.White }
    }
    return accent
}

private fun accentOf(image: ImageBitmap): Color? =
    runCatching {
        val source = image.asAndroidBitmap()
        val readable =
            if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
        val small = Bitmap.createScaledBitmap(readable, 24, 24, true)
        val hsv = FloatArray(3)
        var best: FloatArray? = null
        var score = 0.15f
        for (x in 0 until small.width) {
            for (y in 0 until small.height) {
                android.graphics.Color.colorToHSV(small.getPixel(x, y), hsv)
                if (hsv[1] * hsv[2] > score) {
                    score = hsv[1] * hsv[2]
                    best = hsv.clone()
                }
            }
        }
        best?.let { Color(android.graphics.Color.HSVToColor(floatArrayOf(it[0], it[1].coerceAtMost(0.55f), 1f))) }
    }.getOrNull()

/** Where the lines marked as chorus run, as parts of the song. */
internal fun chorusRanges(
    lines: List<LyricItem>,
    offsetMs: Long,
    durationMs: Long,
): List<ClosedFloatingPointRange<Float>> {
    if (durationMs <= 0L) return emptyList()

    fun part(timeMs: Long) = ((timeMs - offsetMs).toFloat() / durationMs).coerceIn(0f, 1f)
    val ranges = mutableListOf<ClosedFloatingPointRange<Float>>()
    var start: Long? = null
    lines.forEach { line ->
        val songPart =
            when (line) {
                is LyricItem.NormalLyric -> line.songPart
                is LyricItem.WordsLyric -> line.songPart
            }
        val chorus = songPart?.contains("chorus", ignoreCase = true) == true
        val from = start
        if (chorus && from == null) {
            start = line.time
        } else if (!chorus && from != null) {
            ranges += part(from)..part(line.time)
            start = null
        }
    }
    start?.let { ranges += part(it)..1f }
    return ranges
}
