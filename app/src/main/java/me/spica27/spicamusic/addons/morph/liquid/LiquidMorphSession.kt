package me.spica27.spicamusic.addons.morph.liquid

import android.content.Context
import android.graphics.RectF
import android.graphics.RenderNode
import me.spica27.spicamusic.addons.morph.engine.GlassMenuAndroidView
import me.spica27.spicamusic.addons.morph.engine.content.GlassMenuContent
import me.spica27.spicamusic.addons.morph.engine.content.GlassRow
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMorphTuning
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMotion
import kotlin.math.max
import kotlin.math.min

/**
 * Liquid Morph, step 2: one open menu. The motion is the unchanged engine ([GlassMotion]) and the
 * rows are drawn by the unchanged [GlassMenuContent]. The layout is the same as GlassMenuSession's.
 * All rects are in pixels, in the coordinates of the host layer.
 */
internal class LiquidMorphSession(
  context: Context,
  val density: Float,
  val anchor: GlassMenuAndroidView,
  sourceRect: RectF,
  through: RectF?,
  windowWidth: Int,
  windowHeight: Int,
  topInset: Float,
  bottomInset: Float,
) {
  val motion = GlassMotion()
  val content = GlassMenuContent(context, density) { slot -> anchor.iconView(slot) }
  val target = RectF()
  private val source = RectF(sourceRect)
  private val throughRect = RectF()
  private val shown = RectF()
  private val rowsNode = RenderNode("LiquidMorph.rows")
  private var rowsDirty = true
  private var animating = true

  var scroll = 0f
    private set
  var maximumScroll = 0f
    private set
  var expanded = true
    private set

  init {
    val margin = 16f * density
    val availableWidth = windowWidth - margin * 2f
    content.dark = anchor.isDark()
    content.style = anchor.menuStyle
    content.setItems(anchor.items, anchor.menuWidth, availableWidth)
    throughRect.set(through ?: source)

    val top = topInset
    val bottom = windowHeight - bottomInset
    val maximumHeight = bottom - top - margin
    val height = min(content.height, maximumHeight)
    maximumScroll = max(content.height - height, 0f)
    val width = content.width
    val alignment = anchor.alignment
    val opensFromRight = alignment == "end" || alignment == "auto" && throughRect.centerX() > windowWidth / 2f
    val left = when {
      alignment == "center" -> throughRect.centerX() - width / 2f
      opensFromRight -> source.right - width
      else -> source.left
    }.coerceIn(margin, max(windowWidth - width - margin, margin))
    val roomBelow = bottom - source.top
    val roomAbove = source.bottom - top
    val opensAbove = roomBelow < height && roomAbove > roomBelow
    val menuTop = (if (opensAbove) source.bottom - height else source.top)
      .coerceIn(top, max(bottom - height, top))
    target.set(left, menuTop, left + width, menuTop + height)

    motion.initialize(
      source, target, anchor.menuStyle.cornerRadius * density, density, throughRect, anchor.followsPress,
      GlassMorphTuning(anchor.triggerConfig.shrink, anchor.triggerConfig.absorb),
    )
    motion.retarget(true)
  }

  /** Advances the motion. True when the menu has closed and settled: the session is over. */
  fun tick(seconds: Float): Boolean {
    val settled = if (animating) motion.advanceBy(seconds) else true
    if (settled) animating = false
    return settled && !expanded
  }

  fun close(newSource: RectF) {
    expanded = false
    animating = true
    source.set(newSource)
    motion.updateSource(source, if (throughRect.isEmpty) source else throughRect)
    motion.retarget(false)
  }

  fun reopen() {
    expanded = true
    animating = true
    motion.retarget(true)
  }

  /** The bounds of the menu shell at this moment. */
  fun bounds(): RectF {
    shown.set(motion.frame.bounds)
    return shown
  }

  fun scrollBy(delta: Float) {
    val next = (scroll + delta).coerceIn(0f, maximumScroll)
    if (next == scroll) return
    scroll = next
    rowsDirty = true
  }

  fun rowAt(x: Float, y: Float): GlassRow? = content.rowAt(x - target.left, y - target.top + scroll)

  fun recordRows(): RenderNode {
    val width = target.width().toInt()
    val height = target.height().toInt()
    if (rowsDirty) {
      rowsDirty = false
      rowsNode.setPosition(0, 0, width, height)
      content.draw(rowsNode.beginRecording(width, height), scroll)
      rowsNode.endRecording()
    }
    return rowsNode
  }

  companion object {
    const val MinimumRowsScale = .25f
  }
}
