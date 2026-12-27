package me.spica27.spicamusic.addons.materialglass.morph

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Path
import kotlin.math.max

/**
 * The menu's shape for one frame: the original's smoothed distance field, as a texture for the
 * shaders and as a traced outline for V2's clip and shadows.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class MorphSurface(minimumStep: Float) {
    private val field = GlassGaussianField(minimumStep)
    val texture = GlassFieldTexture()
    var path = Path()
        private set

    /** Read it while drawing to redraw when the shape changes. */
    var revision by mutableIntStateOf(0)
        private set
    private var count = 0

    fun update(frame: GlassMorphFrame, hasSource: Boolean) {
        val built = field.update(
            frame.bounds, frame.radiusX, frame.radiusY,
            if (hasSource) frame.sourceLobe else null, frame.sourceRadius, frame.smoothing,
        )
        if (!built) return
        texture.update(field)
        path = trace()
        revision = ++count
    }

    /** Marching squares over the field's distances, joined into closed loops. */
    private fun trace(): Path {
        val outline = Path()
        val columns = field.width
        val rows = field.height
        val step = field.step
        val values = FloatArray(columns * rows) {
            val border = it % columns == 0 || it % columns == columns - 1 || it < columns || it >= columns * (rows - 1)
            // The border is always outside, so every loop closes.
            if (border) max(field.rgba[it * 4], 0.5f) else field.rgba[it * 4]
        }
        val next = HashMap<Int, Int>()
        val px = HashMap<Int, Float>()
        val py = HashMap<Int, Float>()
        val cx = IntArray(4)
        val cy = IntArray(4)
        val keys = IntArray(4)
        val types = IntArray(4)
        for (j in 0 until rows - 1) {
            for (i in 0 until columns - 1) {
                cx[0] = i; cy[0] = j
                cx[1] = i + 1; cy[1] = j
                cx[2] = i + 1; cy[2] = j + 1
                cx[3] = i; cy[3] = j + 1
                for (e in 0 until 4) {
                    val n = (e + 1) % 4
                    val a = values[cy[e] * columns + cx[e]]
                    val b = values[cy[n] * columns + cx[n]]
                    types[e] = 0
                    if ((a < 0f) == (b < 0f)) continue
                    types[e] = if (b < 0f) 1 else 2
                    val key = (minOf(cy[e], cy[n]) * columns + minOf(cx[e], cx[n])) * 2 + if (cy[e] == cy[n]) 0 else 1
                    keys[e] = key
                    val t = a / (a - b)
                    px[key] = field.originX + (cx[e] + (cx[n] - cx[e]) * t) * step
                    py[key] = field.originY + (cy[e] + (cy[n] - cy[e]) * t) * step
                }
                for (e in 0 until 4) {
                    if (types[e] != 1) continue
                    var n = (e + 1) % 4
                    while (types[n] != 2) n = (n + 1) % 4
                    next[keys[e]] = keys[n]
                }
            }
        }
        while (next.isNotEmpty()) {
            val start = next.keys.first()
            outline.moveTo(px.getValue(start), py.getValue(start))
            var key = next.remove(start)
            while (key != null && key != start) {
                outline.lineTo(px.getValue(key), py.getValue(key))
                key = next.remove(key)
            }
            outline.close()
        }
        return outline
    }
}
