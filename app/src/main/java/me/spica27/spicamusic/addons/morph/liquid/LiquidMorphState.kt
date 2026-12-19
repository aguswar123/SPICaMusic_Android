package me.spica27.spicamusic.addons.morph.liquid

import android.content.Context
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import me.spica27.spicamusic.addons.morph.MorphOriginIcon
import me.spica27.spicamusic.addons.morph.MorphOriginPress
import me.spica27.spicamusic.addons.morph.MorphSettings
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import kotlin.math.min

/** One menu a button wants to open. All rectangles are in root pixels. */
internal class MorphRequest(
    /** The button. It hides its resting glass while its menu is open. */
    val owner: Any,
    val items: List<GlassMenuItemRecord>,
    val settings: MorphSettings,
    /** "auto", "start", "end" or "center". */
    val alignment: String,
    /** Menu width in dp, null = fit the rows. */
    val menuWidth: Float?,
    val shape: () -> Shape,
    val tint: Color,
    val surfaceColor: Color,
    val anchor: () -> Rect?,
    val icon: () -> Rect?,
    /** Where the finger went down, in root pixels. Null when that was too long ago. */
    val press: () -> Offset?,
    /** The button content, drawn again inside the open menu layer, scaled with the button lobe. */
    val lobeContent: @Composable () -> Unit,
    val onSelect: (GlassMenuItemRecord) -> Unit,
)

internal val LocalLiquidMorph = staticCompositionLocalOf<LiquidMorphState?> { null }

/** Shared by the host layer (at the top of the app) and every Morph button. */
@Stable
internal class LiquidMorphState {
    var session by mutableStateOf<MorphSession?>(null)
        private set

    /** True a moment before a menu opens, so the app is already recorded when the glass needs it. */
    var warm by mutableStateOf(false)

    val activeOwner: Any? get() = session?.request?.owner

    var hostOrigin = Offset.Zero
    var hostWidth = 0
    var hostHeight = 0
    var insetTop = 0f
    var insetBottom = 0f
    var density = 1f
    var dark = true
    var context: Context? = null

    fun open(request: MorphRequest): Boolean {
        if (session != null) return false
        val ctx = context ?: return false
        if (hostWidth <= 0 || hostHeight <= 0 || request.items.isEmpty()) return false
        val anchor = localAnchor(request) ?: return false
        val through: RectF? =
            when (request.settings.origin) {
                MorphOriginPress -> pressRect(request, anchor)
                MorphOriginIcon -> request.icon()?.let { toLocal(it) }
                else -> null
            }
        session =
            MorphSession(
                request = request,
                context = ctx,
                density = density,
                windowWidth = hostWidth.toFloat(),
                windowHeight = hostHeight.toFloat(),
                insetTop = insetTop,
                insetBottom = insetBottom,
                anchor = anchor,
                through = through,
                dark = dark,
                anchorNow = { localAnchor(request) },
            )
        warm = false
        return true
    }

    fun finish(finished: MorphSession) {
        if (session === finished) session = null
    }

    private fun toLocal(rect: Rect) =
        RectF(rect.left - hostOrigin.x, rect.top - hostOrigin.y, rect.right - hostOrigin.x, rect.bottom - hostOrigin.y)

    private fun localAnchor(request: MorphRequest): RectF? = request.anchor()?.let { toLocal(it) }

    private fun pressRect(request: MorphRequest, anchor: RectF): RectF? {
        val press = request.press() ?: return null
        val half = min(anchor.height() / 2f, PressRadius * density)
        val centerX = clampCenter(press.x - hostOrigin.x, anchor.left + half, anchor.right - half)
        val centerY = clampCenter(press.y - hostOrigin.y, anchor.top + half, anchor.bottom - half)
        return RectF(centerX - half, centerY - half, centerX + half, centerY + half)
    }

    private fun clampCenter(value: Float, low: Float, high: Float): Float =
        if (low <= high) value.coerceIn(low, high) else (low + high) / 2f

    private companion object {
        const val PressRadius = 22f
    }
}
