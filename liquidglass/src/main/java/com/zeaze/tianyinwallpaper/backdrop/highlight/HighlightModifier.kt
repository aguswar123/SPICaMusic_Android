package com.zeaze.tianyinwallpaper.backdrop.highlight

import android.graphics.BlurMaskFilter
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceAtMost
import com.zeaze.tianyinwallpaper.backdrop.RuntimeShaderCacheImpl
import com.zeaze.tianyinwallpaper.backdrop.ShapeProvider
import com.zeaze.tianyinwallpaper.backdrop.clipOutline
import com.kyant.backdrop.asComposeShader
import dev.liquidglass.rendering.GyroscopeHighlight
import dev.liquidglass.rendering.GyroscopeHighlightShader
import kotlin.math.ceil

internal class HighlightElement(
    val shapeProvider: ShapeProvider,
    val highlight: () -> Highlight?
) : ModifierNodeElement<HighlightNode>() {

    override fun create(): HighlightNode {
        return HighlightNode(shapeProvider, highlight)
    }

    override fun update(node: HighlightNode) {
        node.shapeProvider = shapeProvider
        node.highlight = highlight
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "highlight"
        properties["shapeProvider"] = shapeProvider
        properties["highlight"] = highlight
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HighlightElement) return false

        if (shapeProvider != other.shapeProvider) return false
        if (highlight != other.highlight) return false

        return true
    }

    override fun hashCode(): Int {
        var result = shapeProvider.hashCode()
        result = 31 * result + highlight.hashCode()
        return result
    }
}

internal class HighlightNode(
    var shapeProvider: ShapeProvider,
    var highlight: () -> Highlight?
) : DrawModifierNode, Modifier.Node() {

    override val shouldAutoInvalidate: Boolean = false

    private var highlightLayer: GraphicsLayer? = null

    private val paint =
        Paint().apply {
            style = PaintingStyle.Stroke
        }
    private var clipPath: Path? = null

    private val runtimeShaderCache = RuntimeShaderCacheImpl()

    private var sensorView: View? = null
    private var sensorRegistered = false
    private val onTiltChanged: () -> Unit = { if (isAttached) invalidateDraw() }
    private val visibilityListener = ViewTreeObserver.OnWindowVisibilityChangeListener {
        updateSensor(highlight())
        if (isAttached) invalidateDraw()
    }

    private fun updateSensor(value: Highlight?) {
        val view = sensorView
        val style = value?.style as? HighlightStyle.Default
        val enabled = view != null &&
            view.isAttachedToWindow && view.windowVisibility == View.VISIBLE &&
            style?.followDeviceTilt == true && value.width.value > 0f && value.alpha > 0f
        if (enabled == sensorRegistered) return
        sensorRegistered = enabled
        if (enabled) GyroscopeHighlight.register(view!!.context, onTiltChanged)
        else GyroscopeHighlight.unregister(onTiltChanged)
    }

    override fun ContentDrawScope.draw() {
        val highlight = highlight()
        updateSensor(highlight)
        if (highlight == null || highlight.width.value <= 0f) {
            return drawContent()
        }

        drawContent()

        val highlightLayer = highlightLayer
        if (highlightLayer != null) {
            val size = size
            val density: Density = this
            val layoutDirection = layoutDirection

            val safeSize =
                IntSize(
                    ceil(size.width).toInt() + 2,
                    ceil(size.height).toInt() + 2
                )

            val outline = shapeProvider.shape.createOutline(size, layoutDirection, density)
            val clipPath =
                if (outline is Outline.Rounded) {
                    clipPath ?: Path().also { clipPath = it }
                } else {
                    null
                }

            configurePaint(highlight)

            highlightLayer.alpha = highlight.alpha
            highlightLayer.blendMode = highlight.style.blendMode
            highlightLayer.record(safeSize) {
                translate(1f, 1f) {
                    val canvas = drawContext.canvas
                    canvas.save()
                    canvas.clipOutline(outline, clipPath)
                    canvas.drawOutline(outline, paint)
                    canvas.restore()
                }
            }

            translate(-1f, -1f) {
                drawLayer(highlightLayer)
            }
        }
    }

    override fun onAttach() {
        sensorView = requireView().also {
            it.viewTreeObserver.addOnWindowVisibilityChangeListener(visibilityListener)
        }
        updateSensor(highlight())
        val graphicsContext = requireGraphicsContext()
        highlightLayer = graphicsContext.createGraphicsLayer()
    }

    override fun onDetach() {
        GyroscopeHighlight.unregister(onTiltChanged)
        sensorRegistered = false
        sensorView?.viewTreeObserver?.takeIf { it.isAlive }
            ?.removeOnWindowVisibilityChangeListener(visibilityListener)
        sensorView = null
        val graphicsContext = requireGraphicsContext()
        highlightLayer?.let { layer ->
            graphicsContext.releaseGraphicsLayer(layer)
            highlightLayer = null
        }
        clipPath = null
        runtimeShaderCache.clear()
    }

    private fun DrawScope.configurePaint(highlight: Highlight) {
        paint.color = highlight.style.color
        paint.strokeWidth =
            ceil(highlight.width.toPx().fastCoerceAtMost(size.minDimension / 2f)) * 2f
        val blurRadius = highlight.blurRadius.toPx()
        paint.asFrameworkPaint().maskFilter =
            if (blurRadius > 0f) {
                BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
            } else {
                null
            }
        val style = highlight.style
        paint.shader = if (style is HighlightStyle.Default && style.followDeviceTilt) {
            runCatching {
                runtimeShaderCache.obtainRuntimeShader("GyroscopeBloom", GyroscopeHighlightShader).apply {
                    GyroscopeHighlight.configure(this, size.width, size.height,
                        sensorView?.display?.rotation ?: 0, style.sensorRotation, style.color,
                        useCapsuleNormal = style.useCapsuleNormal,
                        includeFixedLighting = style.includeFixedLighting)
                }.asComposeShader()
            }.getOrElse {
                with(style) { createShader(shapeProvider.innerShape, runtimeShaderCache) }
            }
        } else with(style) {
            createShader(shapeProvider.innerShape, runtimeShaderCache)
        }
    }
}
