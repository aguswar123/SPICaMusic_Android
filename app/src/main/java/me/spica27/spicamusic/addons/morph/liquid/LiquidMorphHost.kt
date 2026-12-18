package me.spica27.spicamusic.addons.morph.liquid

import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.spica27.spicamusic.addons.morph.MorphGlassSurface
import me.spica27.spicamusic.addons.morph.engine.GlassMenuAndroidView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Liquid Morph: the open Morph menu as a normal Compose layer at the very top of the app, drawn
 * with the Liquid glass v2 library. No window overlay is used. The motion is the unchanged
 * engine (GlassMotion) and the rows are drawn by the unchanged GlassMenuContent.
 *
 * Differences to the old overlay: the glass is the library glass (no gooey neck between button and
 * menu), and the press highlight on a row is not drawn (yet).
 */
@Stable
internal class LiquidMorphHostState(
  /** The whole app, as glass backdrop for the open menu. */
  val backdrop: LayerBackdrop,
) {
  /** The open menu, or null. The app is recorded into [backdrop] only while this is set. */
  var request by mutableStateOf<LiquidMorphRequest?>(null)
    private set

  /** Position and size of the host in the window, in pixels. */
  var origin by mutableStateOf(Offset.Zero)
  var size by mutableStateOf(IntSize.Zero)

  val isExpanded get() = request?.closing == false

  fun open(anchor: GlassMenuAndroidView, through: RectF?) {
    val current = request
    if (current != null && current.anchor === anchor) {
      current.reopen()
      return
    }
    current?.anchor?.onSessionFinished()
    request = LiquidMorphRequest(anchor, through)
  }

  fun requestClose(anchor: GlassMenuAndroidView) {
    request?.takeIf { it.anchor === anchor }?.requestClose()
  }

  fun finish(req: LiquidMorphRequest) {
    if (request !== req) return
    request = null
    req.anchor.onSessionFinished()
  }
}

@Stable
internal class LiquidMorphRequest(
  val anchor: GlassMenuAndroidView,
  val through: RectF?,
) {
  var closing by mutableStateOf(false)
    private set

  fun requestClose() {
    if (closing) return
    closing = true
    anchor.notifyOpenChange(false)
  }

  fun reopen() {
    if (!closing) return
    closing = false
    anchor.notifyOpenChange(true)
  }
}

/** What the open menu needs to draw the button's glass like the resting Compose button does. */
internal class LiquidSkin(
  val backdrop: Backdrop,
  val shape: () -> Shape,
  val surfaceColor: Color,
)

/** The host of the current composition, or null outside [AddonLiquidMorphHost]. */
internal val LocalLiquidMorphHost = staticCompositionLocalOf<LiquidMorphHostState?> { null }

@Composable
fun AddonLiquidMorphHost(content: @Composable () -> Unit) {
  val backdrop = rememberLayerBackdrop()
  val state = remember(backdrop) { LiquidMorphHostState(backdrop) }
  CompositionLocalProvider(LocalLiquidMorphHost provides state) {
    Box(
      Modifier
        .fillMaxSize()
        .onGloballyPositioned {
          state.origin = it.positionInWindow()
          state.size = it.size
        },
    ) {
      Box(
        Modifier
          .fillMaxSize()
          .then(if (state.request != null) Modifier.layerBackdrop(backdrop) else Modifier),
      ) {
        content()
      }
      val req = state.request
      if (req != null) {
        key(req) { LiquidMorphMenuLayer(state, req) }
      }
    }
  }
}

@Composable
private fun LiquidMorphMenuLayer(host: LiquidMorphHostState, req: LiquidMorphRequest) {
  val anchor = req.anchor
  val skin = anchor.liquidSkin
  if (skin == null) {
    // The button lost its Compose glass while opening: nothing to draw.
    LaunchedEffect(req) { host.finish(req) }
    return
  }
  val context = LocalContext.current
  val view = LocalView.current
  val density = LocalDensity.current
  val insets = WindowInsets.systemBars
  val session =
    remember(req) {
      val source = windowRect(anchor, host)
      val through = req.through?.let { RectF(it).apply { offset(-host.origin.x, -host.origin.y) } }
      LiquidMorphSession(
        context, density.density, anchor, source, through, host.size.width, host.size.height,
        insets.getTop(density).toFloat(), insets.getBottom(density).toFloat(),
      )
    }
  var version by remember(req) { mutableIntStateOf(0) }

  LaunchedEffect(req) {
    var last = 0L
    while (true) {
      val finished =
        withFrameNanos { now ->
          val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
          last = now
          session.tick(dt)
        }
      version++
      if (finished) break
    }
    host.finish(req)
  }
  LaunchedEffect(req.closing) {
    if (req.closing && session.expanded) {
      session.close(windowRect(anchor, host))
    } else if (!req.closing && !session.expanded) {
      session.reopen()
    }
  }
  BackHandler(enabled = !req.closing) { req.requestClose() }

  // `version` is only read in layout and draw lambdas below, so a frame never recomposes anything.
  val frame = session.motion.frame

  Box(
    Modifier
      .fillMaxSize()
      .pointerInput(session) {
        awaitEachGesture {
          val down = awaitFirstDown()
          val inside = session.bounds().contains(down.position.x, down.position.y)
          var scrolled = false
          var previousY = down.position.y
          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: break
            if (change.changedToUp()) {
              if (!scrolled && !req.closing) {
                if (!inside) {
                  req.requestClose()
                } else {
                  val row = session.rowAt(down.position.x, down.position.y)
                  if (row != null) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    anchor.notifySelect(row.item, row.index)
                    if (!row.item.keepOpen) req.requestClose()
                  }
                }
              }
              change.consume()
              break
            }
            if (!change.pressed) break
            if (abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) scrolled = true
            if (scrolled && inside) session.scrollBy(previousY - change.position.y)
            previousY = change.position.y
            change.consume()
          }
        }
      },
  ) {
    // The button's own glass, shrinking back into place at the end: the same glass as the resting button.
    LiquidGlassRect(
      rect = { version; frame.sourceLobe },
      backdrop = skin.backdrop,
      shape = skin.shape,
      surfaceColor = skin.surfaceColor,
      alpha = { version; frame.sourceOpacity },
    )
    // The menu shell: it starts as a small drop on the button (or under the finger) and grows into
    // the menu, as the engine moves it. It is fully visible from the first frame; it only fades out
    // at the very end of a close, when it has melted back into the button.
    LiquidGlassRect(
      rect = { version; session.bounds() },
      backdrop = host.backdrop,
      shape = { version; RoundedCornerShape(CornerSize(min(frame.radiusX, frame.radiusY))) },
      surfaceColor = skin.surfaceColor,
      alpha = {
        version
        if (session.expanded) 1f else (frame.contentProgress / ShellFadeOut).coerceIn(0f, 1f)
      },
    )
    Spacer(
      Modifier.fillMaxSize().drawBehind {
        version // redraw every frame
        val shown = session.bounds()
        val morphBlur = anchor.config.morphBlur
        // Rows, clipped to the shell.
        if (frame.rowsOpacity > .001f) {
          val radius = min(frame.radiusX, frame.radiusY)
          val clip =
            Path().apply {
              addRoundRect(RoundRect(shown.left, shown.top, shown.right, shown.bottom, CornerRadius(radius)))
            }
          clipPath(clip) {
            drawIntoCanvas { canvas ->
              val rows = session.recordRows()
              val zoom = frame.contentZoom
              rows.setPivotX(0f)
              rows.setPivotY(0f)
              rows.setScaleX(shown.width() / session.target.width() * zoom)
              rows.setScaleY(shown.height() / session.target.height() * zoom)
              rows.setTranslationX(shown.left + shown.width() * .5f * (1f - zoom))
              rows.setTranslationY(shown.top + shown.height() * .5f * (1f - zoom))
              rows.setAlpha(frame.rowsOpacity)
              rows.setRenderEffect(
                blur(
                  frame.contentBlur * morphBlur /
                    max(min(rows.scaleX, rows.scaleY), LiquidMorphSession.MinimumRowsScale),
                ),
              )
              canvas.nativeCanvas.drawRenderNode(rows)
            }
          }
        }
        // The button's icon, on top of its glass.
        if (frame.sourceOpacity > .001f) {
          drawIntoCanvas { canvas ->
            val lobe = frame.sourceLobe
            val trigger = anchor.recordContent()
            val triggerWidth = max(anchor.width, 1)
            val triggerHeight = max(anchor.height, 1)
            trigger.setPivotX(triggerWidth / 2f)
            trigger.setPivotY(triggerHeight / 2f)
            trigger.setScaleX(lobe.width() / triggerWidth * frame.sourceZoom)
            trigger.setScaleY(lobe.height() / triggerHeight * frame.sourceZoom)
            trigger.setTranslationX(lobe.centerX() - triggerWidth / 2f)
            trigger.setTranslationY(lobe.centerY() - triggerHeight / 2f)
            trigger.setAlpha(frame.sourceOpacity)
            trigger.setRenderEffect(blur(frame.sourceBlur))
            canvas.nativeCanvas.drawRenderNode(trigger)
          }
        }
      },
    )
  }
}

/** The shell is fully faded out when the content of a closing menu is below this progress. */
private const val ShellFadeOut = .12f

/**
 * One piece of library glass. [rect] (pixels, host coordinates) and [alpha] are read in the layout
 * and draw phases, so animating them does not recompose.
 */
@Composable
private fun LiquidGlassRect(
  rect: () -> RectF,
  backdrop: Backdrop,
  shape: () -> Shape,
  surfaceColor: Color,
  alpha: () -> Float,
) {
  MorphGlassSurface(
    backdrop = backdrop,
    shape = shape,
    surfaceColor = surfaceColor,
    pressEffect = false,
    modifier =
      Modifier
        .offset {
          val r = rect()
          IntOffset(r.left.roundToInt(), r.top.roundToInt())
        }.layout { measurable, _ ->
          val r = rect()
          val w = r.width().roundToInt().coerceAtLeast(1)
          val h = r.height().roundToInt().coerceAtLeast(1)
          val placeable = measurable.measure(Constraints.fixed(w, h))
          layout(w, h) { placeable.place(0, 0) }
        }.graphicsLayer { this.alpha = alpha() },
  ) {}
}

private fun windowRect(anchor: GlassMenuAndroidView, host: LiquidMorphHostState): RectF {
  val location = IntArray(2)
  anchor.getLocationInWindow(location)
  val left = location[0] - host.origin.x
  val top = location[1] - host.origin.y
  return RectF(left, top, left + anchor.width, top + anchor.height)
}

private fun blur(radius: Float): RenderEffect? =
  if (radius > .01f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL) else null
