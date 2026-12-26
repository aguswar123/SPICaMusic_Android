package me.spica27.spicamusic.addons.materialglass

import androidx.compose.ui.graphics.Path
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private fun distance(x: Float, y: Float, shape: GlassShape): Float {
    val r = shape.rect
    val radius = minOf(shape.radius, r.width / 2f, r.height / 2f)
    val qx = abs(x - r.center.x) - (r.width / 2f - radius)
    val qy = abs(y - r.center.y) - (r.height / 2f - radius)
    return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - radius
}

/** The same smooth union the shaders use. Negative inside. */
private fun field(x: Float, y: Float, shapes: List<GlassShape>): Float {
    var d = 100000f
    var surfaceMerge = 0f
    for (shape in shapes) {
        val di = distance(x, y, shape)
        val k = max(shape.merge, surfaceMerge)
        val h = if (k <= 0f) {
            if (d < di) 1f else 0f
        } else {
            (0.5f + 0.5f * (di - d) / k).coerceIn(0f, 1f)
        }
        d = di + (d - di) * h - k * h * (1f - h)
        surfaceMerge = shape.merge + (surfaceMerge - shape.merge) * h
    }
    return d
}

/** Marching squares over the field, joined into closed loops. */
internal fun traceOutline(shapes: List<GlassShape>, step: Float): Path {
    val path = Path()
    if (shapes.isEmpty()) return path
    val pad = shapes.maxOf { it.merge } / 2f + step * 2f
    // Snapped to whole steps: a grid that moves with the shapes makes their edges shimmer.
    val left = floor((shapes.minOf { it.rect.left } - pad) / step) * step
    val top = floor((shapes.minOf { it.rect.top } - pad) / step) * step
    val nx = ceil((shapes.maxOf { it.rect.right } + pad - left) / step).toInt()
    val ny = ceil((shapes.maxOf { it.rect.bottom } + pad - top) / step).toInt()
    val row = nx + 1
    val values = FloatArray(row * (ny + 1)) { field(left + it % row * step, top + it / row * step, shapes) }

    val next = HashMap<Int, Int>()
    val px = HashMap<Int, Float>()
    val py = HashMap<Int, Float>()
    val cx = IntArray(4)
    val cy = IntArray(4)
    val keys = IntArray(4)
    val types = IntArray(4)
    for (j in 0 until ny) {
        for (i in 0 until nx) {
            // Corners clockwise from the top left.
            cx[0] = i; cy[0] = j
            cx[1] = i + 1; cy[1] = j
            cx[2] = i + 1; cy[2] = j + 1
            cx[3] = i; cy[3] = j + 1
            for (e in 0 until 4) {
                val n = (e + 1) % 4
                val a = values[cy[e] * row + cx[e]]
                val b = values[cy[n] * row + cx[n]]
                types[e] = 0
                if ((a < 0f) == (b < 0f)) continue
                // 1 = the walk enters the shape on this edge, 2 = it leaves.
                types[e] = if (b < 0f) 1 else 2
                val horizontal = cy[e] == cy[n]
                val key = (min(cy[e], cy[n]) * row + min(cx[e], cx[n])) * 2 + if (horizontal) 0 else 1
                keys[e] = key
                val t = a / (a - b)
                px[key] = left + (cx[e] + (cx[n] - cx[e]) * t) * step
                py[key] = top + (cy[e] + (cy[n] - cy[e]) * t) * step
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
        path.moveTo(px.getValue(start), py.getValue(start))
        var key = next.remove(start)
        while (key != null && key != start) {
            path.lineTo(px.getValue(key), py.getValue(key))
            key = next.remove(key)
        }
        path.close()
    }
    return path
}
