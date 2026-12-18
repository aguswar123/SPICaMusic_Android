package me.spica27.spicamusic.addons.morph.engine

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.RenderNode
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import me.spica27.spicamusic.addons.morph.engine.motion.GlassJelly
import me.spica27.spicamusic.addons.morph.liquid.LiquidMorphHostState
import me.spica27.spicamusic.addons.morph.liquid.LiquidSkin
import me.spica27.spicamusic.addons.morph.engine.overlay.GlassMenuOverlay
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuConfigRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuStyleRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassTriggerConfigRecord
import me.spica27.spicamusic.addons.morph.engine.render.GlassRenderer
import me.spica27.spicamusic.addons.morph.engine.render.GlassSurfaceState
import kotlin.math.min

/** The original glass menu trigger view. Expo events became plain callbacks. */
class GlassMenuAndroidView(context: Context) : FrameLayout(context) {
  var onItemSelect: ((id: String, index: Int, title: String) -> Unit)? = null
  var onMenuOpenChange: ((open: Boolean) -> Unit)? = null

  /** Called every frame while the closing menu is back at the button, just before the session ends. */
  internal var onNearlyClosed: (() -> Unit)? = null

  /** Called when the menu session is over and the overlay no longer draws this button. */
  internal var onSessionEnd: (() -> Unit)? = null

  private var overlay: GlassMenuOverlay? = null
  private var glassRenderer: Any? = null
  private var contentNode: Any? = null
  private var menuActive = false
  private val density = resources.displayMetrics.density
  internal val jelly = GlassJelly()
  private var pressX = 0f
  private var pressY = 0f
  private var pressTime = 0L
  internal val placement = RectF()
  internal var placementAlpha = -1f
  internal var triggerConfig = GlassTriggerConfigRecord()
    set(value) {
      field = value
      overlay?.invalidate()
    }
  internal var config = GlassMenuConfigRecord()
    set(value) {
      field = value
      overlay?.invalidate()
    }

  internal val surfaceState = GlassSurfaceState()
  internal var items: List<GlassMenuItemRecord> = emptyList()
    set(value) {
      field = value
      overlay?.menuSession?.takeIf { it.anchor === this }?.refreshItems()
    }
  internal var menuStyle = GlassMenuStyleRecord()
    set(value) {
      field = value
      overlay?.menuSession?.takeIf { it.anchor === this }?.refreshItems()
    }
  internal var glass = true
    set(value) {
      field = value
      refreshDrawing()
    }
  internal var cornerRadius: Float? = null
    set(value) {
      field = value
      overlay?.invalidate()
    }
  internal var colorScheme = "auto"
    set(value) {
      field = value
      overlay?.invalidate()
    }
  internal var menuWidth: Float? = null
  internal var pauseWhileAnimating = false
  internal var alignment = "auto"

  private val supportsGlass get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  internal val drawsGlass get() = glass && supportsGlass

  /**
   * True when a Compose layer draws the resting button. This view then draws nothing while the
   * menu is closed and the overlay only works while the menu is open. Default false: the overlay
   * draws the resting glass as before.
   */
  /** Set when the Compose button opens its menu in the Liquid Morph host layer instead of the window overlay. */
  internal var liquidHost: LiquidMorphHostState? = null
  internal var liquidSkin: LiquidSkin? = null

  internal var restingInCompose = false
    set(value) {
      if (field == value) return
      field = value
      refreshDrawing()
    }

  /** The overlay draws this anchor's resting glass (above all of Compose). */
  internal val restsInOverlay get() = drawsGlass && !restingInCompose

  private val overlayDrawsChildren get() = supportsGlass && overlay != null && (glass || menuActive)

  init {
    setWillNotDraw(false)
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    val root = rootView as? ViewGroup ?: return
    overlay = GlassMenuOverlay.obtain(root).also { it.register(this) }
    refreshDrawing()
  }

  override fun onDetachedFromWindow() {
    overlay?.unregister(this)
    overlay = null
    menuActive = false
    if (supportsGlass) releaseGraphics()
    super.onDetachedFromWindow()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun releaseGraphics() {
    (glassRenderer as? GlassRenderer)?.release()
    glassRenderer = null
    (contentNode as? RenderNode)?.discardDisplayList()
    contentNode = null
  }

  private fun refreshDrawing() {
    invalidate()
    overlay?.invalidate()
  }

  override fun dispatchTouchEvent(event: MotionEvent): Boolean {
    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
      pressX = event.x
      pressY = event.y
      pressTime = SystemClock.uptimeMillis()
    }
    if (drawsGlass) {
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          jelly.down(event.x, event.y)
          overlay?.requestFrame()
        }
        MotionEvent.ACTION_MOVE -> {
          jelly.move(event.x, event.y)
          overlay?.requestFrame()
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          jelly.release()
          overlay?.requestFrame()
        }
      }
    }
    return super.dispatchTouchEvent(event)
  }

  internal fun applyLight(state: GlassSurfaceState, origin: RectF, opacity: Float) {
    val glow = jelly.glowValue * opacity * triggerConfig.shine
    state.pressX = origin.left + jelly.lightPositionX
    state.pressY = origin.top + jelly.lightPositionY
    state.pressRadius = LightRadius * density
    state.poolGain = LightPool * glow
    state.pressLift = LightLift * glow
    state.rimLift = LightRimLift * glow
  }

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
  }

  override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) = Unit

  /** Custom React icon views are not supported here; icons use the built-in names. */
  internal fun iconView(slot: Int): View? = null

  override fun dispatchDraw(canvas: Canvas) {
    if (restingInCompose || overlayDrawsChildren) return
    super.dispatchDraw(canvas)
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  internal fun recordContent(): RenderNode {
    val node = contentNode as? RenderNode ?: RenderNode("GlassMenu.trigger").also { contentNode = it }
    node.setPosition(0, 0, width, height)
    node.setPivotX(0f)
    node.setPivotY(0f)
    node.setScaleX(1f)
    node.setScaleY(1f)
    node.setTranslationX(0f)
    node.setTranslationY(0f)
    node.setRenderEffect(null)
    val recording = node.beginRecording(width, height)
    super.dispatchDraw(recording)
    node.endRecording()
    return node
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  internal fun renderer(pixelDensity: Float): GlassRenderer =
    glassRenderer as? GlassRenderer ?: GlassRenderer(pixelDensity, pixelDensity * FieldStep).also { glassRenderer = it }

  internal fun isDark(): Boolean = when (colorScheme) {
    "dark" -> true
    "light" -> false
    else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
  }

  internal fun cornerRadiusPx(bounds: RectF): Float {
    val capsule = min(bounds.width(), bounds.height()) / 2f
    return min(cornerRadius?.times(density) ?: capsule, capsule)
  }

  internal fun effectiveAlpha(): Float {
    var result = 1f
    var current: View? = this
    while (current != null) {
      result *= current.alpha
      current = current.parent as? View
    }
    return result
  }

  fun open(x: Double?, y: Double?, width: Double?, height: Double?) {
    val target = overlay ?: return
    if (items.isEmpty() || this.width == 0 || this.height == 0) return
    val inHost = liquidHost?.takeIf { liquidSkin != null }
    if (menuActive && (inHost?.isExpanded ?: (target.menuSession?.expanded == true))) return
    val pressed = if (followsPress) pressedRect(target) else null
    val through = pressed ?: if (x != null && y != null && width != null && height != null) {
      RectF(
        (x * density).toFloat(), (y * density).toFloat(),
        ((x + width) * density).toFloat(), ((y + height) * density).toFloat(),
      )
    } else null
    menuActive = true
    val host = liquidHost
    if (host != null && liquidSkin != null) {
      host.open(this, through)
      notifyOpenChange(true)
      invalidate()
      return
    }
    target.open(this, through)
    invalidate()
  }

  internal val followsPress get() = triggerConfig.morphOrigin == MorphFromPress

  private fun pressedRect(target: GlassMenuOverlay): RectF? {
    if (SystemClock.uptimeMillis() - pressTime > PressMemory) return null
    val bounds = RectF()
    target.anchorRect(this, bounds)
    val half = min(bounds.height() / 2f, PressRadius * density)
    val centerX = (bounds.left + pressX).coerceIn(bounds.left + half, bounds.right - half)
    val centerY = (bounds.top + pressY).coerceIn(bounds.top + half, bounds.bottom - half)
    return RectF(centerX - half, centerY - half, centerX + half, centerY + half)
  }

  fun close() {
    liquidHost?.requestClose(this)
    overlay?.takeIf { it.menuSession?.anchor === this }?.requestClose()
  }

  internal fun notifySelect(item: GlassMenuItemRecord, index: Int) {
    onItemSelect?.invoke(item.id, index, item.title)
  }

  internal fun notifyOpenChange(open: Boolean) {
    onMenuOpenChange?.invoke(open)
  }

  internal fun onSessionFinished() {
    menuActive = false
    invalidate()
    onSessionEnd?.invoke()
  }

  /** True from open() until the session has ended. */
  internal val isMenuActive get() = menuActive

  /** Captures the screen once more for the open menu (the resting button was hidden after the first capture). */
  internal fun refreshBackdrop() {
    overlay?.recaptureBackdrop()
  }

  private companion object {
    const val FieldStep = 4f
    const val PressMemory = 1000L
    const val MorphFromPress = "press"
    const val PressRadius = 22f
    const val LightRadius = 38f
    const val LightLift = .055f
    const val LightPool = .07f
    const val LightRimLift = .3f
  }
}
