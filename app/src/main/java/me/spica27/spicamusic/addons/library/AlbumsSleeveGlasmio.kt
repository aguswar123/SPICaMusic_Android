package me.spica27.spicamusic.addons.library

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RuntimeXfermode
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioClearMatrix
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioHighlightBlender
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioRegularMatrix
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioTypeAmbient
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioTypeClear
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioTypeClearOutline
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioTypePlain
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The Liquid Glass V2 Glasmio settings the Sleeve edge uses. */
@Immutable
internal data class SleeveGlasmio(
    val type: Int,
    val widthDp: Float,
    val opacity: Float,
    val angle: Float,
    val falloff: Float,
    /** Each edge takes its cover's color, instead of the color behind it. */
    val fromCover: Boolean,
)

@Composable
internal fun rememberSleeveGlasmio(fromCover: Boolean): SleeveGlasmio {
    val v =
        rememberGlassValues(
            listOf(
                GlassOpt.GlasmioType,
                GlassOpt.GlasmioWidth,
                GlassOpt.GlasmioOpacity,
                GlassOpt.GlasmioAngle,
                GlassOpt.GlasmioFalloff,
            ),
        )

    fun value(opt: GlassOpt) = v[opt] ?: opt.default
    return SleeveGlasmio(
        type = value(GlassOpt.GlasmioType).toInt(),
        widthDp = value(GlassOpt.GlasmioWidth),
        opacity = value(GlassOpt.GlasmioOpacity) / 100f,
        angle = value(GlassOpt.GlasmioAngle),
        falloff = value(GlassOpt.GlasmioFalloff) / 100f,
        fromCover = fromCover,
    )
}

/**
 * Glasmio's highlight with its shape made once per card size. Only the color is mixed while
 * drawing, and only in four thin strips along the edges. Android 16+.
 */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
internal object SleeveGlasmioEdge {
    private data class Key(val w: Int, val h: Int, val radius: Int, val height: Float, val look: SleeveGlasmio)

    private const val Kept = 12
    private val shapes =
        object : LinkedHashMap<Key, Bitmap>(Kept, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Bitmap>): Boolean = size > Kept
        }

    private val regular by lazy { blender(GlasmioRegularMatrix) }
    private val clear by lazy { blender(GlasmioClearMatrix) }

    private fun blender(matrix: FloatArray) =
        RuntimeXfermode(
            android.graphics.RuntimeShader(GlasmioHighlightBlender).apply {
                for (row in 0..3) setFloatUniform("nativeVibrantRow$row", matrix.copyOfRange(row * 5, row * 5 + 4))
                setFloatUniform("nativeVibrantBias", matrix[4], matrix[9], matrix[14], matrix[19])
                setFloatUniform("nativeVibrantClamp", 1.2f, 0f)
            },
        )

    private val paint = Paint()

    /** [cover] is used when the edge takes its cover's color. */
    fun draw(
        scope: DrawScope,
        radius: Float,
        look: SleeveGlasmio,
        cover: Color?,
    ) = with(scope) {
        val w = size.width.toInt()
        val h = size.height.toInt()
        val height = look.widthDp * density
        if (w <= 0 || h <= 0 || height <= 0f || look.opacity <= 0f) return@with
        val r = min(radius, min(w, h) / 2f)
        val key = Key(w, h, r.toInt(), height, look.copy(fromCover = false))
        val shape = shapes.getOrPut(key) { make(w, h, r, height, look) }

        paint.xfermode = null
        val tint = if (look.fromCover) cover else null
        if (tint != null) {
            paint.color = tint.toArgb()
        } else {
            paint.color = android.graphics.Color.WHITE
            paint.xfermode = if (look.type == GlasmioTypeClear || look.type == GlasmioTypeClearOutline) clear else regular
        }
        val strength = if (look.type == GlasmioTypeAmbient) 0.38f else 1f
        paint.alpha = (strength * look.opacity * 255f).toInt().coerceIn(0, 255)

        // The rest of the shape is empty, so only these strips are drawn.
        val band = min(max(height * 8f, r).toInt() + 1, min(w, h) / 2)
        val canvas = drawContext.canvas.nativeCanvas

        fun strip(
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
        ) {
            val place = android.graphics.Rect(left, top, right, bottom)
            canvas.drawBitmap(shape, place, place, paint)
        }
        strip(0, 0, w, band)
        strip(0, h - band, w, h)
        strip(0, band, band, h - band)
        strip(w - band, band, w, h - band)
    }

    /** The same math as Glasmio's mask shader, for one rounded rectangle. */
    private fun make(
        w: Int,
        h: Int,
        r: Float,
        height: Float,
        look: SleeveGlasmio,
    ): Bitmap {
        val ambient = look.type == GlasmioTypeAmbient
        val plain = look.type == GlasmioTypePlain
        val angle = if (ambient) 0f else look.angle * (PI / 180.0).toFloat()
        val curve = 0.75f * if (ambient) 1f else look.falloff.coerceAtLeast(0.01f)
        val lx = sin(angle)
        val ly = -cos(angle)
        val spread = cos(1.3962634f)
        val wide = cos(1.3962634f * 0.65f)
        val reach = height * 8f
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val line = bitmap.rowBytes
        val bytes = ByteArray(line * h)
        for (y in 0 until h) {
            val cy = y + 0.5f - h / 2f
            val qy = abs(cy) - (h / 2f - r)
            for (x in 0 until w) {
                val cx = x + 0.5f - w / 2f
                val qx = abs(cx) - (w / 2f - r)
                val ox = max(qx, 0f)
                val oy = max(qy, 0f)
                val out = sqrt(ox * ox + oy * oy)
                val depth = r - out - min(max(qx, qy), 0f)
                if (depth < -1f || depth > reach) continue
                var nx: Float
                var ny: Float
                if (out > 0f) {
                    nx = ox / out
                    ny = oy / out
                } else {
                    nx = if (qx > qy) 1f else 0f
                    ny = 1f - nx
                }
                if (cx < 0f) nx = -nx
                if (cy < 0f) ny = -ny
                val aa = max(abs(nx) + abs(ny), 0.0001f)
                val m =
                    if (plain) {
                        if (depth <= height) 0.38f else 0f
                    } else {
                        val facing = nx * lx + ny * ly
                        val direct = band(depth, height, curve, aa)
                        val soft = band(depth, reach, 1f, aa)
                        direct * (angular(facing, spread) + angular(-facing, spread)) +
                            bias(soft * angular(facing, wide)) + bias(soft * angular(-facing, wide))
                    }
                bytes[y * line + x] = (m.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
            }
        }
        bitmap.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(bytes))
        return bitmap
    }

    private fun band(
        depth: Float,
        height: Float,
        curve: Float,
        aa: Float,
    ): Float {
        val u = (depth / height).coerceIn(0f, 1f)
        val flat = if (u < 1f) 1f else 0f
        return (flat + (1f - u - flat) * curve) *
            (depth / aa + 0.5f).coerceIn(0f, 1f) * ((height - depth) / aa + 0.5f).coerceIn(0f, 1f)
    }

    private fun angular(
        facing: Float,
        from: Float,
    ) = ((facing - from) / (1f - from)).coerceIn(0f, 1f)

    private fun bias(c: Float) = c / max(1f + 11.333333f * (1f - c), 0.000001f)
}
