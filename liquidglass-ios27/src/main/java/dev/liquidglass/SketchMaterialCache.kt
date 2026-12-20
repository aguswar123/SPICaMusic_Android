package dev.liquidglass

import android.graphics.RenderEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import com.zeaze.tianyinwallpaper.backdrop.BackdropEffectScope
import com.zeaze.tianyinwallpaper.backdrop.effects.blur
import com.zeaze.tianyinwallpaper.backdrop.effects.colorControls
import com.zeaze.tianyinwallpaper.backdrop.effects.lens
import com.zeaze.tianyinwallpaper.backdrop.effects.vibrancy

internal val LocalSketchMaterialCache = staticCompositionLocalOf<SketchMaterialCache?> { null }

/** Shared immutable filters; backdrop pixels still come from Sketch each draw. */
internal class SketchMaterialCache {
    private data class Key(val size: Size, val radius: Float, val density: Float,
        val fontScale: Float, val direction: LayoutDirection, val menu: Boolean)
    private data class Value(val effect: RenderEffect?, val padding: Float)
    private val filters = object : LinkedHashMap<Key, Value>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Value>?): Boolean = size > 32
    }

    fun apply(scope: BackdropEffectScope, menu: Boolean, radius: Float) = with(scope) {
        val key = Key(size, radius, density, fontScale, layoutDirection, menu)
        val cached = filters[key]
        if (cached != null) {
            renderEffect = cached.effect
            padding = cached.padding
        } else {
            // The same Sketch functions, ordering and parameters as each pane
            // previously used. No shared bitmap or preblur changes edge samples.
            blur((if (menu) 12f else 2f) * density)
            lens((if (menu) 24f else 12f) * density, (if (menu) 48f else 24f) * density)
            if (menu) colorControls(saturation = 1.15f) else vibrancy()
            filters[key] = Value(renderEffect, padding)
        }
    }

    /** Goo cannot use the whole paint rectangle's Lens distance field.
     *  Use the same single Sketch blur/color stages with a geometry-aware
     *  lens; otherwise fused buttons only refract at the group's outer edge.
     *  Unlike the ordinary pane, geometry changes on every drag frame, so
     *  this RenderEffect must not be cached under size alone. */
    fun applyGoo(scope: BackdropEffectScope, shaderText: String,
        pills: List<GlassPill>, blendsDp: List<Float>) = with(scope) {
        blur(2f * density)
        gooAwareSketchLens(
            shaderText, null, null, pills, blendsDp, density,
            cornerPower = 2f, radiusPx = 0f,
            refractionDp = 12f, bevelDp = 24f,
            dispersionDp = 0f, endShade = 0f,
        )
        vibrancy()
    }
}
