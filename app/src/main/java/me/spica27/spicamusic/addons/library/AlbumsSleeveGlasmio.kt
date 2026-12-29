package me.spica27.spicamusic.addons.library

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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

/** The options of one edge: the card's outer edge or the cover's. */
internal class SleeveEdgeOpts(
    val on: AlbumOpt,
    val light: AlbumOpt,
    val custom: AlbumOpt,
    val type: AlbumOpt,
    val width: AlbumOpt,
    val opacity: AlbumOpt,
    val angle: AlbumOpt,
    val falloff: AlbumOpt,
    val edges: AlbumOpt,
    val outline: AlbumOpt,
) {
    val all get() = listOf(on, light, custom, type, width, opacity, angle, falloff, edges, outline)
}

internal val OuterEdgeOpts =
    SleeveEdgeOpts(
        AlbumOpt.SleeveGlass, AlbumOpt.SleeveLight, AlbumOpt.SleeveCustom, AlbumOpt.SleeveType, AlbumOpt.SleeveWidth,
        AlbumOpt.SleeveOpacity, AlbumOpt.SleeveAngle, AlbumOpt.SleeveFalloff, AlbumOpt.SleeveEdges, AlbumOpt.SleeveOutline,
    )
internal val InnerEdgeOpts =
    SleeveEdgeOpts(
        AlbumOpt.InnerOn, AlbumOpt.InnerLight, AlbumOpt.InnerCustom, AlbumOpt.InnerType, AlbumOpt.InnerWidth,
        AlbumOpt.InnerOpacity, AlbumOpt.InnerAngle, AlbumOpt.InnerFalloff, AlbumOpt.InnerEdges, AlbumOpt.InnerOutline,
    )

internal const val SleeveLightCover = 1
internal const val SleeveLightAlbum = 2

/** A song row's dark outline: thickness, and 0 to 1 how much the top and bottom fade. */
internal data class RowOutline(
    val widthDp: Float,
    val falloff: Float,
)

@Immutable
internal data class SleeveGlasmio(
    val type: Int,
    val widthDp: Float,
    val opacity: Float,
    val angle: Float,
    val falloff: Float,
    /** Glasmio's dark outline and soft shade, and the outline's strength. */
    val edges: Boolean,
    val outline: Float,
    /** 0 natural, [SleeveLightCover] or [SleeveLightAlbum]. */
    val light: Int,
)

/** Null while the edge is off. Unless "Custom", it follows Liquid Glass V2. */
@Composable
internal fun rememberSleeveEdge(
    v: Map<AlbumOpt, Float>,
    o: SleeveEdgeOpts,
): SleeveGlasmio? {
    if (v.getValue(o.on) < 0.5f) return null
    val glass =
        rememberGlassValues(
            listOf(
                GlassOpt.GlasmioType,
                GlassOpt.GlasmioWidth,
                GlassOpt.GlasmioOpacity,
                GlassOpt.GlasmioAngle,
                GlassOpt.GlasmioFalloff,
                GlassOpt.GlasmioEdges,
                GlassOpt.GlasmioOutline,
            ),
        )
    val custom = v.getValue(o.custom) >= 0.5f

    fun value(
        own: AlbumOpt,
        shared: GlassOpt,
    ) = if (custom) v.getValue(own) else glass[shared] ?: shared.default
    return SleeveGlasmio(
        type = value(o.type, GlassOpt.GlasmioType).toInt(),
        widthDp = value(o.width, GlassOpt.GlasmioWidth),
        opacity = value(o.opacity, GlassOpt.GlasmioOpacity) / 100f,
        angle = value(o.angle, GlassOpt.GlasmioAngle),
        falloff = value(o.falloff, GlassOpt.GlasmioFalloff) / 100f,
        edges = value(o.edges, GlassOpt.GlasmioEdges) >= 0.5f,
        outline = value(o.outline, GlassOpt.GlasmioOutline) / 100f,
        light = v.getValue(o.light).toInt(),
    )
}

/**
 * Glasmio's highlight with its shape made once per card size. Only the color is mixed while
 * drawing, and only in four thin strips along the edges.
 */
internal object SleeveGlasmioEdge {
    private data class Key(val w: Int, val h: Int, val radius: Int, val height: Float, val look: SleeveGlasmio)

    private const val Kept = 12
    private val shapes =
        object : LinkedHashMap<Key, Bitmap>(Kept, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Bitmap>): Boolean = size > Kept
        }

    // No shaders: plain paints that work on every Android version. "Natural" adds Glasmio's lift
    // (light) after a little more contrast, so the color behind still shows through.
    private val liftPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val richPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY) }
    private val tintPaint = Paint()

    /** The highlight, filling the scope. A null [tint] takes the color behind it. */
    fun draw(
        scope: DrawScope,
        radius: Float,
        look: SleeveGlasmio,
        tint: Color?,
    ) = with(scope) {
        val w = size.width.toInt()
        val h = size.height.toInt()
        val height = look.widthDp * density
        if (w <= 0 || h <= 0 || height <= 0f || look.opacity <= 0f) return@with
        val r = min(radius, min(w, h) / 2f)
        val key = Key(w, h, r.toInt(), height, look.copy(light = 0, edges = false, outline = 0f))
        val shape = shapes.getOrPut(key) { make(w, h, r, height, look) }

        val plain = look.type == GlasmioTypePlain
        val clear = look.type == GlasmioTypeClear || look.type == GlasmioTypeClearOutline
        val strength =
            look.opacity * if (look.type == GlasmioTypeAmbient || plain) 0.38f else 1f

        fun Paint.set(
            color: Color,
            amount: Float,
        ) = apply {
            this.color = color.toArgb()
            alpha = (amount * strength * 255f).toInt().coerceIn(0, 255)
        }
        val paints =
            when {
                plain -> listOf(liftPaint.set(tint ?: Color.White, 1f))
                tint != null -> listOf(tintPaint.set(tint, 1f))
                // The amounts follow Glasmio's color matrices.
                else ->
                    listOf(
                        richPaint.set(Color.White, if (clear) 0.3f else 0.12f),
                        liftPaint.set(Color.White, if (clear) 0.2f else 0.147f),
                    )
            }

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
            paints.forEach { canvas.drawBitmap(shape, place, place, it) }
        }
        strip(0, 0, w, band)
        strip(0, h - band, w, h)
        strip(0, band, band, h - band)
        strip(w - band, band, w, h - band)
    }

    private data class EdgeKey(val w: Int, val h: Int, val radius: Int, val strength: Float, val clear: Boolean, val density: Float, val row: RowOutline?)

    private val outlines =
        object : LinkedHashMap<EdgeKey, Bitmap>(Kept, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<EdgeKey, Bitmap>): Boolean = size > Kept
        }

    // Black, as dark as the mask says.
    private val outlinePaint = Paint().apply { color = android.graphics.Color.BLACK }

    /** Glasmio's dark outline just outside the shape and its soft shade inside. Must not be clipped. */
    fun outline(
        scope: DrawScope,
        radius: Float,
        look: SleeveGlasmio,
        /** Set for song rows, which choose their own thickness and top and bottom strength. */
        row: RowOutline? = null,
    ) = with(scope) {
        val w = size.width.toInt()
        val h = size.height.toInt()
        if (!look.edges || w <= 0 || h <= 0) return@with
        val r = min(radius, min(w, h) / 2f)
        val clear = look.type == GlasmioTypeClear || look.type == GlasmioTypeClearOutline
        val pad = (max(2f, (row?.widthDp ?: 0f) + 1f) * density).toInt() + 1
        val key = EdgeKey(w, h, r.toInt(), look.outline, clear, density, row)
        val map = outlines.getOrPut(key) { makeOutline(w, h, r, pad, look.outline, clear, density, row) }
        val band = min(max(24f * density, r).toInt() + pad, min(w, h) / 2 + pad)
        val canvas = drawContext.canvas.nativeCanvas

        fun strip(
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
        ) {
            val from = android.graphics.Rect(left, top, right, bottom)
            val to = android.graphics.Rect(left - pad, top - pad, right - pad, bottom - pad)
            canvas.drawBitmap(map, from, to, outlinePaint)
        }
        val mw = map.width
        val mh = map.height
        strip(0, 0, mw, band)
        strip(0, mh - band, mw, mh)
        strip(0, band, band, mh - band)
        strip(mw - band, band, mw, mh - band)
    }

    /** How dark each pixel gets: Glasmio's outline outside the shape, its soft shade inside. */
    private fun makeOutline(
        w: Int,
        h: Int,
        r: Float,
        pad: Int,
        strength: Float,
        clear: Boolean,
        density: Float,
        row: RowOutline?,
    ): Bitmap {
        val mw = w + pad * 2
        val mh = h + pad * 2
        val px = ByteArray(mw * mh)
        val threshold = cos(1.3089969f)
        val thin = (row?.widthDp ?: 0.5333333f) * density

        fun distance(
            cx: Float,
            cy: Float,
        ): Float {
            val qx = abs(cx) - (w / 2f - r)
            val qy = abs(cy) - (h / 2f - r)
            val ox = max(qx, 0f)
            val oy = max(qy, 0f)
            return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
        }
        for (y in 0 until mh) {
            val cy = y + 0.5f - pad - h / 2f
            for (x in 0 until mw) {
                val cx = x + 0.5f - pad - w / 2f
                val d = distance(cx, cy)
                if (d < -24f * density) continue
                // The normal, from the slope of the distance.
                val gx = distance(cx + 0.5f, cy) - distance(cx - 0.5f, cy)
                val gy = distance(cx, cy + 0.5f) - distance(cx, cy - 0.5f)
                val length = max(sqrt(gx * gx + gy * gy), 0.000001f)
                val nx = gx / length
                val aa = max(abs(nx) + abs(gy / length), 0.0001f)
                val coverage = (0.5f - d / aa).coerceIn(0f, 1f)
                var line = 0f
                if (coverage < 1f) {
                    val band = (1f - coverage) * ((thin - d) / aa + 0.5f).coerceIn(0f, 1f)
                    // A row fades from the full strength all round (falloff 0) to the cards' sides only (1).
                    val facing = if (row == null) nx else abs(nx)
                    val fade = row?.falloff ?: 1f
                    val key = band * (1f - fade * (1f - angular(facing, threshold)))
                    val fill = if (row == null) band * angular(-nx, threshold) else 0f
                    line = (key / (1f + 0.5f * (1f - key)) + fill / (1f + 0.5f * (1f - fill))) * strength
                }
                var shade = 0f
                if (!clear && coverage > 0f) {
                    val shifted = distance(cx, cy - 8f * density)
                    val a = shifted / (5f * density) * 0.70710677f
                    val b = (shifted + 4f * density) / (5f * density) * 0.70710677f
                    shade = (tail(a) - tail(b)).coerceIn(0f, 1f) * 0.06f * coverage
                }
                // Glasmio's blend darkens by about 0.72 of the outline's amount.
                val dark = max(shade, line.coerceIn(0f, 1f) * 0.72f)
                px[y * mw + x] = (dark * 255f + 0.5f).toInt().toByte()
            }
        }
        val bitmap = Bitmap.createBitmap(mw, mh, Bitmap.Config.ALPHA_8)
        // Rows of an ALPHA_8 bitmap may be padded.
        val stride = bitmap.rowBytes
        val bytes = ByteArray(stride * mh)
        for (y in 0 until mh) px.copyInto(bytes, y * stride, y * mw, (y + 1) * mw)
        bitmap.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(bytes))
        return bitmap
    }

    private fun tail(value: Float): Float {
        val x = value.coerceIn(-2f, 2f)
        val q = x * x
        return (((0.00295448f * q - 0.0344543f) * q + 0.168213f) * q - 0.560546f) * x + 0.5f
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
                        if (depth <= height) 1f else 0f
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
