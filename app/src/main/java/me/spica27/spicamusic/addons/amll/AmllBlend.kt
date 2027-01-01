package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/** The choices on the settings screen, in order. The first one is off. AMLL uses the second. */
internal val AmllBlendModes =
    listOf(
        BlendMode.SrcOver,
        BlendMode.Plus,
        BlendMode.Screen,
        BlendMode.Overlay,
        BlendMode.Softlight,
        BlendMode.ColorDodge,
    )

/** True where a host already blends the lyrics from outside its own layer. */
internal val LocalAmllBlendedOutside = staticCompositionLocalOf { false }

/**
 * For the Coda player. Its lyrics are drawn in a separate transparent layer (for the bottom fade),
 * so the blend has to wrap that layer. Off while the app's own lyrics are shown.
 */
@Composable
internal fun rememberCodaAmllBlend(): Int = if (rememberAmllActive()) rememberAmllSettings().blend.toInt() else 0

/**
 * Mixes the whole lyric area with what is behind it, so dim words take on the background's colour.
 * It must stay outside any layer of the lyrics' own, or there would be nothing to mix with.
 */
internal fun Modifier.amllBlend(choice: Int): Modifier {
    val mode = AmllBlendModes.getOrNull(choice)
    if (mode == null || mode == BlendMode.SrcOver) return this
    return drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(size.toRect(), Paint().apply { blendMode = mode })
            drawContent()
            canvas.restore()
        }
    }
}
