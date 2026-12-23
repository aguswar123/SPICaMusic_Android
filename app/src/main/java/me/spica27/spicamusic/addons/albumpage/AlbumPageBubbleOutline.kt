package me.spica27.spicamusic.addons.albumpage

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min

// A thin dark line just outside the bubble. It is darkest where the edge faces the dark angle
// (and the opposite side) and fades as the edge turns away. Falloff 0 = a full ring.
private const val OutlineShader = """
uniform float2 size;
uniform float radius;
uniform float width;
uniform float strength;
uniform float angle;
uniform float falloff;

float sdRR(float2 p, float2 hs, float r) {
    float2 q = abs(p) - (hs - float2(r));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 cc = coord - hs;
    float d = sdRR(cc, hs, radius);
    if (d < -0.5 || d > width + 0.5) return half4(0.0);
    float2 g = float2(
        sdRR(cc + float2(0.5, 0.0), hs, radius) - sdRR(cc - float2(0.5, 0.0), hs, radius),
        sdRR(cc + float2(0.0, 0.5), hs, radius) - sdRR(cc - float2(0.0, 0.5), hs, radius)
    );
    float2 n = g / max(length(g), 0.0001);
    float facing = max(abs(dot(n, float2(sin(angle), -cos(angle)))), 0.001);
    float cover = clamp(width - d + 0.5, 0.0, 1.0) * clamp(d + 0.5, 0.0, 1.0);
    return half4(0.0, 0.0, 0.0, strength * pow(facing, falloff) * cover);
}
"""

/** The dark outline of one glass bubble. Below Android 13 it is a plain full ring. */
internal fun Modifier.albumBubbleOutline(values: Map<AlbumPageOpt, Float>): Modifier {
    fun v(opt: AlbumPageOpt) = values.getValue(opt)

    val widthDp = v(AlbumPageOpt.BubbleOutlineWidth)
    val strength = v(AlbumPageOpt.BubbleOutline) / 100f
    if (widthDp <= 0f || strength <= 0f) return this

    return drawWithCache {
        val width = widthDp.dp.toPx()
        val radius = min(v(AlbumPageOpt.BubbleCorner).dp.toPx(), size.minDimension / 2f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val brush =
                ShaderBrush(
                    outlineShader(
                        size = size,
                        radius = radius,
                        width = width,
                        strength = strength,
                        angle = v(AlbumPageOpt.BubbleDarkAngle) * (PI / 180f).toFloat(),
                        falloff = v(AlbumPageOpt.BubbleDarkFalloff) / 50f,
                    ),
                )
            val pad = width + 1f
            onDrawBehind {
                drawRect(brush, Offset(-pad, -pad), Size(size.width + 2f * pad, size.height + 2f * pad))
            }
        } else {
            onDrawBehind {
                drawRoundRect(
                    color = Color.Black.copy(alpha = strength),
                    topLeft = Offset(-width / 2f, -width / 2f),
                    size = Size(size.width + width, size.height + width),
                    cornerRadius = CornerRadius(radius + width / 2f),
                    style = Stroke(width),
                )
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun outlineShader(
    size: Size,
    radius: Float,
    width: Float,
    strength: Float,
    angle: Float,
    falloff: Float,
): RuntimeShader =
    RuntimeShader(OutlineShader).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("radius", radius)
        setFloatUniform("width", width)
        setFloatUniform("strength", strength)
        setFloatUniform("angle", angle)
        setFloatUniform("falloff", falloff)
    }
