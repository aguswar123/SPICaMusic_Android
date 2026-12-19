package me.spica27.spicamusic.addons.morph.liquid

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Capsule
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.addons.morph.rememberMorphSettings

/** Where the button is and where the finger went down last. Plain fields: no recomposition. */
private class MorphButtonRefs {
    var button: LayoutCoordinates? = null
    var icon: LayoutCoordinates? = null
    var pressX = 0f
    var pressY = 0f
    var pressTime = 0L
    var warmJob: Job? = null
}

private const val PressMemoryMillis = 1000L
private const val WarmMillis = 900L

private fun LayoutCoordinates?.rootRect(): Rect? =
    this?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }

/**
 * A Liquid button that opens a Morph menu. It looks like [LiquidButton] (same glass, same options)
 * and the menu grows out of it, the finger or the icon (Liquid glass v2 -> Liquid Morph).
 * [backdrop] is the glass backdrop under the button, like for [LiquidButton].
 *
 * Without a Morph host above (LocalLiquidMorph is null) it is only a normal glass button.
 */
@Composable
internal fun LiquidMorphButton(
    items: List<GlassMenuItemRecord>,
    onSelect: (GlassMenuItemRecord) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    shape: () -> Shape = { Capsule() },
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    alignment: String = "auto",
    menuWidth: Float? = null,
    content: @Composable () -> Unit,
) {
    val host = LocalLiquidMorph.current
    val settings = rememberMorphSettings()
    val owner = remember { Any() }
    val refs = remember { MorphButtonRefs() }
    val scope = rememberCoroutineScope()
    val latestItems by rememberUpdatedState(items)
    val latestSelect by rememberUpdatedState(onSelect)
    val latestSettings by rememberUpdatedState(settings)
    val latestContent by rememberUpdatedState(content)
    val latestShape by rememberUpdatedState(shape)

    LiquidButton(
        onClick = {
            if (host != null && refs.button?.isAttached == true) {
                host.open(
                    MorphRequest(
                        owner = owner,
                        items = latestItems,
                        settings = latestSettings,
                        alignment = alignment,
                        menuWidth = menuWidth,
                        shape = { latestShape() },
                        tint = tint,
                        surfaceColor = surfaceColor,
                        anchor = { refs.button.rootRect() },
                        icon = { refs.icon.rootRect() },
                        press = {
                            val button = refs.button
                            val age = System.currentTimeMillis() - refs.pressTime
                            if (button == null || !button.isAttached || age > PressMemoryMillis) {
                                null
                            } else {
                                button.positionInRoot() + Offset(refs.pressX, refs.pressY)
                            }
                        },
                        lobeContent = { latestContent() },
                        onSelect = { latestSelect(it) },
                    ),
                )
            }
        },
        backdrop = backdrop,
        modifier = modifier
            .onGloballyPositioned { refs.button = it }
            .graphicsLayer {
                // The open menu draws the same glass in its own layer, so this one steps aside.
                alpha = if (host != null && host.activeOwner === owner) 0f else 1f
            }
            .pointerInput(host) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    refs.pressX = down.position.x
                    refs.pressY = down.position.y
                    refs.pressTime = System.currentTimeMillis()
                    if (host != null) {
                        // Start recording the app now, so the glass of the menu has it on the first frame.
                        refs.warmJob?.cancel()
                        host.warm = true
                        refs.warmJob = scope.launch {
                            delay(WarmMillis)
                            if (host.session == null) host.warm = false
                        }
                    }
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                }
            },
        shape = shape,
        tint = tint,
        surfaceColor = surfaceColor,
    ) {
        Box(Modifier.onGloballyPositioned { refs.icon = it }) { content() }
    }
}
