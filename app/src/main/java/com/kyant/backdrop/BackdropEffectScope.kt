package com.kyant.backdrop

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

sealed interface BackdropEffectScope : Density, RuntimeShaderCache {

    val size: Size

    val layoutDirection: LayoutDirection

    val shape: Shape

    var padding: Float

    var renderEffect: RenderEffect?

    /**
     * Render resolution of the backdrop, 0.25..1. Set it first inside the effects block. While it is
     * below 1, [density] and [size] report the reduced values so blur radius, lens and corner
     * radii are computed in the smaller pixel space. The result is drawn back up to full size.
     */
    var renderScale: Float

    /**
     * Only matters while [renderScale] is below 0.5. Shrinks the backdrop in two steps (first to
     * half size, then to the final size) so no source pixel is skipped while scrolling.
     */
    var smoothDownscale: Boolean
}

internal abstract class BackdropEffectScopeImpl : BackdropEffectScope, RuntimeShaderCache {

    override var density: Float = 1f
    override var fontScale: Float = 1f
    override var size: Size = Size.Unspecified
    override var smoothDownscale: Boolean = false
    override var renderScale: Float = 1f
        set(value) {
            field = value.coerceIn(0.25f, 1f)
            applyScale()
        }

    private var baseDensity: Float = 1f
    private var baseSize: Size = Size.Unspecified

    /** The real (unscaled) density, for drawing in full resolution space. */
    val realDensity: Density get() = Density(baseDensity, fontScale)

    private fun applyScale() {
        val scale = renderScale
        density = baseDensity * scale
        size = if (baseSize.isSpecified) baseSize * scale else baseSize
    }
    override var layoutDirection: LayoutDirection = LayoutDirection.Ltr
    override var padding: Float = 0f
    override var renderEffect: RenderEffect? = null

    private val runtimeShaderCache = RuntimeShaderCacheImpl()

    override fun obtainRuntimeShader(key: String, string: String): RuntimeShader {
        return runtimeShaderCache.obtainRuntimeShader(key, string)
    }

    fun update(scope: DrawScope): Boolean {
        val newDensity = scope.density
        val newFontScale = scope.fontScale
        val newSize = scope.size
        val newLayoutDirection = scope.layoutDirection

        val changed = newDensity != baseDensity ||
                newFontScale != fontScale ||
                newSize != baseSize ||
                newLayoutDirection != layoutDirection

        if (changed) {
            baseDensity = newDensity
            fontScale = newFontScale
            baseSize = newSize
            layoutDirection = newLayoutDirection
            applyScale()
        }

        return changed
    }

    fun apply(effects: BackdropEffectScope.() -> Unit) {
        padding = 0f
        renderEffect = null
        renderScale = 1f
        smoothDownscale = false
        effects()
    }

    fun reset() {
        baseDensity = 1f
        baseSize = Size.Unspecified
        renderScale = 1f
        smoothDownscale = false
        density = 1f
        fontScale = 1f
        size = Size.Unspecified
        layoutDirection = LayoutDirection.Ltr
        padding = 0f
        renderEffect = null
        runtimeShaderCache.clear()
    }
}
