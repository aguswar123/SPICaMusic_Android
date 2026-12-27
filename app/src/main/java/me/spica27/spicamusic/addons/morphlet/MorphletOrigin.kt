/*
 * Kotlin port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import android.graphics.RectF
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp

/** The item a tray grows out of and folds back into. */
internal class MorphletOrigin(
    val layer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? = null
    var view: View? = null
    var color by mutableStateOf(Color.Transparent)
    var cornerRadius by mutableStateOf(Dp(0f))
    var released = false
    var hidden by mutableStateOf(false)
    var alpha by mutableFloatStateOf(1f)

    val argb: Int
        get() = color.toArgb()

    /** Where the item is on the screen now, or null if it is gone. */
    fun boundsOnScreen(): RectF? {
        val current = coordinates ?: return null
        val host = view ?: return null
        if (released || !current.isAttached || current.size.width <= 0 || current.size.height <= 0) return null
        val location = IntArray(2)
        host.getLocationOnScreen(location)
        val position = current.positionInRoot()
        val left = location[0] + position.x
        val top = location[1] + position.y
        return RectF(left, top, left + current.size.width, top + current.size.height)
    }

    fun show() {
        hidden = false
        alpha = 1f
    }
}

@Composable
internal fun rememberMorphletOrigin(
    color: Color,
    cornerRadius: Dp,
): MorphletOrigin {
    val layer = rememberGraphicsLayer()
    val view = LocalView.current
    val origin = remember(layer) { MorphletOrigin(layer) }
    SideEffect {
        origin.view = view
        origin.color = color
        origin.cornerRadius = cornerRadius
    }
    DisposableEffect(origin) {
        origin.released = false
        onDispose { origin.released = true }
    }
    return origin
}

/**
 * A tappable surface a tray can grow from. The box draws the background and [content] is copied
 * into the morphing card, so keep padding inside [content].
 */
@Composable
internal fun MorphletOriginBox(
    origin: MorphletOrigin,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // The same corner shape as the card, so the corners do not jump when they swap.
    val shape = MorphletSquircleShape(origin.cornerRadius, MorphletDefaults.CORNER_SMOOTHING)
    Box(
        modifier
            .onGloballyPositioned { origin.coordinates = it }
            .drawWithContent {
                if (origin.hidden) return@drawWithContent
                val alpha = origin.alpha.coerceIn(0f, 1f)
                if (alpha >= 1f) {
                    drawContent()
                } else {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { this.alpha = alpha })
                        drawContent()
                        canvas.restore()
                    }
                }
            }.background(origin.color, shape)
            .clip(shape)
            .clickable(onClick = onClick),
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier.drawWithContent {
                origin.layer.record { this@drawWithContent.drawContent() }
                drawLayer(origin.layer)
            },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
