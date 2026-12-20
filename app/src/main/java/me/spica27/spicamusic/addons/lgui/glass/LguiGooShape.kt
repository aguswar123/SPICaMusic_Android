package me.spica27.spicamusic.addons.lgui.glass

import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/*
 * Goo geometry for two pills that get close to each other. Pure shape math, no rendering.
 * The bridge between two circles is the classic metaball construction: two bezier curves that
 * leave the circles at a spread angle. The glass of the neck is drawn by the Liquid glass v2 backdrop.
 */

private fun vec(
    angle: Double,
    radius: Float,
): Offset = Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())

/**
 * The bridge between the circle ([c1], [r1]) and the circle ([c2], [r2]).
 * [spread] 0 = a hairline along the center line, 0.5 = the usual fat neck.
 * Null when the circles are too far apart or one swallows the other.
 */
internal fun metaballBridge(
    c1: Offset,
    r1: Float,
    c2: Offset,
    r2: Float,
    maxDistance: Float,
    spread: Float,
    handleRate: Float = 2.4f,
): Path? {
    val dx = c2.x - c1.x
    val dy = c2.y - c1.y
    val d = hypot(dx, dy)
    if (r1 <= 0f || r2 <= 0f || d <= 0.0001f) return null
    if (d > maxDistance || d <= abs(r1 - r2)) return null
    var u1 = 0.0
    var u2 = 0.0
    if (d < r1 + r2) {
        u1 = acos(((r1 * r1 + d * d - r2 * r2) / (2f * r1 * d)).coerceIn(-1f, 1f).toDouble())
        u2 = acos(((r2 * r2 + d * d - r1 * r1) / (2f * r2 * d)).coerceIn(-1f, 1f).toDouble())
    }
    val angle1 = atan2(dy.toDouble(), dx.toDouble())
    val angle2 = acos(((r1 - r2) / d).coerceIn(-1f, 1f).toDouble())
    val v = spread.toDouble()
    val angle1a = angle1 + u1 + (angle2 - u1) * v
    val angle1b = angle1 - u1 - (angle2 - u1) * v
    val angle2a = angle1 + PI - u2 - (PI - u2 - angle2) * v
    val angle2b = angle1 - PI + u2 + (PI - u2 - angle2) * v
    val p1a = c1 + vec(angle1a, r1)
    val p1b = c1 + vec(angle1b, r1)
    val p2a = c2 + vec(angle2a, r2)
    val p2b = c2 + vec(angle2b, r2)
    val total = r1 + r2
    val chord = hypot(p1a.x - p2a.x, p1a.y - p2a.y)
    var handle = min(spread * handleRate, chord / total)
    handle *= min(1f, d * 2f / total)
    val h1 = r1 * handle
    val h2 = r2 * handle
    val half = PI / 2.0
    return Path().apply {
        moveTo(p1a.x, p1a.y)
        val a1 = p1a + vec(angle1a - half, h1)
        val a2 = p2a + vec(angle2a + half, h2)
        cubicTo(a1.x, a1.y, a2.x, a2.y, p2a.x, p2a.y)
        lineTo(p2b.x, p2b.y)
        val b1 = p2b + vec(angle2b - half, h2)
        val b2 = p1b + vec(angle1b + half, h1)
        cubicTo(b1.x, b1.y, b2.x, b2.y, p1b.x, p1b.y)
        close()
    }
}

private fun pillBody(
    rect: Rect,
    shrink: Float,
): Path {
    val l = rect.left + shrink
    val t = rect.top + shrink
    val r = rect.right - shrink
    val b = rect.bottom - shrink
    val path = Path()
    if (r - l <= 0f || b - t <= 0f) return path
    val radius = (b - t) / 2f
    path.addRoundRect(RectF(l, t, r, b), radius, radius, Path.Direction.CW)
    return path
}

/**
 * The neck that joins pill [a] (left) and pill [b] (right), or null when they are not close
 * enough. Only the neck is returned: the two pill bodies are cut out (a little smaller, by
 * [overlap] px, so the neck tucks under the pill edges). [blend] is the join distance in px.
 */
internal fun gooNeckPath(
    a: Rect,
    b: Rect,
    blend: Float,
    overlap: Float,
): Path? {
    val rA = a.height / 2f
    val rB = b.height / 2f
    if (rA <= 0f || rB <= 0f || blend <= 0f) return null
    val gap = b.left - a.right
    if (gap >= blend) return null
    // Closer = fatter neck, eased. At the join distance the neck has no thickness.
    val t = (1f - gap / blend).coerceIn(0f, 1f)
    val eased = t * t * (3f - 2f * t)
    if (eased <= 0.001f) return null
    val c1 = Offset(a.right - rA, a.center.y)
    val c2 = Offset(b.left + rB, b.center.y)
    val bridge =
        metaballBridge(
            c1 = c1,
            r1 = rA,
            c2 = c2,
            r2 = rB,
            maxDistance = rA + rB + blend,
            spread = 0.5f * eased,
        ) ?: return null
    val bodies = Path()
    bodies.addPath(pillBody(a, overlap))
    bodies.addPath(pillBody(b, overlap))
    val neck = Path(bridge)
    if (!neck.op(bodies, Path.Op.DIFFERENCE)) return null
    return if (neck.isEmpty) null else neck
}

/** 0 at the join distance, 1 when the pills touch. */
internal fun gooJoinAmount(
    a: Rect,
    b: Rect,
    blend: Float,
): Float {
    if (blend <= 0f) return 0f
    val gap = b.left - a.right
    return (1f - gap / blend).coerceIn(0f, 1f)
}
