package dev.liquidglass

import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.zeaze.tianyinwallpaper.backdrop.backdrops.LayerBackdrop
import com.zeaze.tianyinwallpaper.backdrop.backdrops.layerBackdrop

/** Adapt authored modal geometry to the shared 27 pane, recording only its material for toolbar buttons. */
@RequiresApi(33)
@Composable
fun GlassModalSurface(
    shape: Shape,
    dark: Boolean,
    modifier: Modifier = Modifier,
    exportedBackdrop: LayerBackdrop? = null,
    solidColor: Color? = null,
    /** Export the final painted surface (including its rim), never the interactive content. */
    exportPaintedSurface: Boolean = false,
) {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val outline = remember(shape, size, density, direction) { shape.createOutline(size.toSize(), direction, density) }
    val path = remember(outline) {
        Path().apply {
            when (outline) {
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Generic -> addPath(outline.path)
            }
        }.asAndroidPath()
    }
    val radius = when (outline) {
        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
        is Outline.Rectangle -> 0f
        is Outline.Generic -> 34f * density.density
    }
    val roundRectRadii = remember(outline) {
        when (outline) {
            is Outline.Rounded -> outline.roundRect.let { rr ->
                GlassCornerRadii(
                    topLeft = rr.topLeftCornerRadius.x,
                    topRight = rr.topRightCornerRadius.x,
                    bottomRight = rr.bottomRightCornerRadius.x,
                    bottomLeft = rr.bottomLeftCornerRadius.x,
                )
            }
            is Outline.Rectangle -> GlassCornerRadii(0f, 0f, 0f, 0f)
            is Outline.Generic -> null
        }
    }
    val useSketch = LocalSketchGlassBackdrop.current != null
    var nativeRimFallback by remember(useSketch) { mutableStateOf(useSketch) }
    val ios26Highlight = LocalGlassMenuHighlight.current == GlassMenuHighlight.Ios26
    Box(modifier.onSizeChanged { size = it }) {
        if (size.width > 0 && size.height > 0) {
            MenuCardShadow(path, density.density, dark, 1f, Modifier.fillMaxSize())
            val materialModifier = Modifier.fillMaxSize().then(
                if (exportedBackdrop != null) Modifier.layerBackdrop(exportedBackdrop) else Modifier)
            if (solidColor != null) {
                // Opaque sheets export their fill only, without blur, refraction or a glass rim.
                Box(materialModifier.background(solidColor.copy(alpha = 1f), shape))
            } else {
                val alertStyle = GlassStyle.alert(dark)
                val bounds = Rect(Offset.Zero, size.toSize())
                Box(if (exportPaintedSurface) materialModifier else Modifier.fillMaxSize()) {
                    GlassPane(Modifier.fillMaxSize(), style = alertStyle,
                        exportedBackdrop = if (exportPaintedSurface) null else exportedBackdrop,
                        outline = GlassOutlineRect(bounds, radius, path),
                        onFallbackChanged = { nativeRimFallback = it })
                    if (!ios26Highlight && (useSketch || nativeRimFallback)) {
                        GlassMenuRim(
                            modifier = Modifier.fillMaxSize(),
                            platter = bounds,
                            radius = radius,
                            style = alertStyle,
                            settled = 1f,
                            outlinePath = path,
                            roundRectRadii = roundRectRadii,
                        )
                    }
                }
            }
        }
    }
}
