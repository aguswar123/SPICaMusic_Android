package me.spica27.spicamusic.addons.morph.engine.content

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.core.graphics.PathParser
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuStyleRecord
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private object Metrics {
  const val MinimumWidth = 250f
  const val ContentInsetY = 10f
  const val PlateInsetX = 8f
  const val SubtitleExtra = 16f
  const val HeadingHeight = 30f
  const val CheckCenter = 28f
  const val CheckShiftIcon = 15f
  const val CheckShiftText = 16f
  const val LeadingFromIcon = 12f
  const val TrailingInset = 24f
  const val TrailingReserve = 44f
  const val TrailingCenter = 24f
  const val HeaderExtra = 36f
  const val HeaderGap = 6f
  const val HeaderIconBonus = 4f
  const val ChevronSize = 16f
  const val RightCheckSize = 18f
}
internal class GlassMenuContent(
  private val context: Context,
  private val density: Float,
  private val iconView: (Int) -> View?,
) {
  private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val iconMatrix = Matrix()
  private val iconPath = Path()
  private var reservesCheck = false

  var rows: List<GlassRow> = emptyList()
    private set
  var width = 0f
    private set
  var height = 0f
    private set
  var dark = true
  var style = GlassMenuStyleRecord()

  fun setItems(items: List<GlassMenuItemRecord>, requestedWidth: Float?, maximumWidth: Float) {
    // Same font as the rest of the app (the system default).
    val typeface = Typeface.DEFAULT
    val fontScale = min(context.resources.configuration.fontScale, 1.35f)
    titlePaint.typeface = typeface
    subtitlePaint.typeface = typeface
    headerPaint.typeface = typeface
    titlePaint.textSize = style.textSize * density * fontScale * FontFit
    subtitlePaint.textSize = style.subtitleSize * density * fontScale * FontFit
    headerPaint.textSize = style.headerTextSize * density * fontScale * FontFit
    titlePaint.letterSpacing = TitleTracking
    subtitlePaint.letterSpacing = 0f
    headerPaint.letterSpacing = 0f
    reservesCheck = !style.checkOnRight && items.any { it.checked != null }
    val built = ArrayList<GlassRow>()
    for (item in items) {
      val actions = item.actions
      if (actions.isNullOrEmpty()) {
        built.add(GlassRow(item, built.size))
      } else {
        actions.forEachIndexed { k, action ->
          built.add(GlassRow(action, built.size).also { it.tileIndex = k; it.tileCount = actions.size })
        }
      }
    }

    var widest = Metrics.MinimumWidth * density
    for (row in built) {
      if (row.isSeparator || row.isTile) continue
      val text = titlePaint.measureText(row.item.title)
      val needed = leading(row.item) * density + text + trailing(row.item) * density
      widest = max(widest, needed)
    }
    width = min(requestedWidth?.times(density) ?: ceil(widest), maximumWidth)

    var y = Metrics.ContentInsetY * density
    val rowScale = max(fontScale, 1f)
    val inset = Metrics.PlateInsetX * density
    var i = 0
    while (i < built.size) {
      val row = built[i]
      if (row.isTile) {
        val count = row.tileCount
        val tileHeight = (style.rowHeight + Metrics.HeaderExtra) * rowScale * density
        val tileWidth = (width - inset * 2f) / count
        for (k in 0 until count) {
          val tile = built[i + k]
          tile.rect.set(inset + tileWidth * k, y, inset + tileWidth * (k + 1), y + tileHeight)
          tile.hitLeft = if (k == 0) 0f else tile.rect.left
          tile.hitRight = if (k == count - 1) width else tile.rect.right
          tile.title = TextUtils.ellipsize(tile.item.title, headerPaint, tileWidth - 8f * density, TextUtils.TruncateAt.END)
        }
        y += tileHeight
        i += count
        continue
      }
      val rowHeight = when {
        row.isSeparator -> style.dividerSpacing * 2f + style.dividerHeight
        row.isHeading -> Metrics.HeadingHeight * rowScale
        row.item.subtitle != null -> (style.rowHeight + Metrics.SubtitleExtra) * rowScale
        else -> style.rowHeight * rowScale
      } * density
      row.hitLeft = 0f
      row.hitRight = width
      row.rect.set(inset, y, width - inset, y + rowHeight)
      y += rowHeight
      if (!row.isSeparator) {
        val available = width - leading(row.item) * density - trailing(row.item) * density
        row.title = TextUtils.ellipsize(row.item.title, titlePaint, available, TextUtils.TruncateAt.END)
        row.subtitle = row.item.subtitle?.let { TextUtils.ellipsize(it, subtitlePaint, available, TextUtils.TruncateAt.END) }
      }
      i++
    }
    height = y + Metrics.ContentInsetY * density
    rows = built
  }

  /** Where the text starts (dp from the left edge). */
  private fun leading(item: GlassMenuItemRecord): Float {
    val plain = style.iconX - Metrics.LeadingFromIcon
    return when {
      item.heading || !hasIcon(item) -> plain + if (reservesCheck) Metrics.CheckShiftText else 0f
      reservesCheck -> style.iconX + Metrics.CheckShiftIcon + style.iconSize / 2f + style.textGap + 1f
      else -> style.iconX + style.iconSize / 2f + style.textGap
    }
  }

  /** Space kept free at the right edge (dp), bigger when the row shows a ">" or a check there. */
  private fun trailing(item: GlassMenuItemRecord): Float =
    if (item.chevron || (style.checkOnRight && item.checked != null)) Metrics.TrailingReserve else Metrics.TrailingInset

  private fun hasIcon(item: GlassMenuItemRecord) = item.icon != null || item.iconPath != null || item.iconSlot != null

  fun rowAt(x: Float, y: Float): GlassRow? =
    rows.firstOrNull { it.selectable && y >= it.rect.top && y < it.rect.bottom && x >= it.hitLeft && x <= it.hitRight }

  fun nearestRow(x: Float, y: Float, slack: Float): GlassRow? {
    if (x < -slack || x > width + slack || y < -slack || y > height + slack) return null
    var best: GlassRow? = null
    var distance = Float.MAX_VALUE
    var sideways = Float.MAX_VALUE
    for (row in rows) {
      if (!row.selectable) continue
      val gap = when {
        y < row.rect.top -> row.rect.top - y
        y > row.rect.bottom -> y - row.rect.bottom
        else -> 0f
      }
      val side = when {
        !row.isTile -> 0f
        x < row.hitLeft -> row.hitLeft - x
        x > row.hitRight -> x - row.hitRight
        else -> 0f
      }
      if (gap < distance || (gap == distance && side < sideways)) {
        distance = gap
        sideways = side
        best = row
      }
    }
    return best
  }

  fun drawPlate(canvas: Canvas, plate: RectF, alpha: Float, lightX: Float, strength: Float, shine: Float) {
    if (alpha <= .001f) return
    val base = if (dark) PlateDark else PlateLight
    val edge = (base * alpha * strength).coerceIn(0f, 1f)
    val center = ((base + (if (dark) PlateShine else 0f) * shine) * alpha * strength).coerceIn(0f, 1f)
    val tone = if (dark) 235 else 60
    fun shade(opacity: Float) = Color.argb((opacity * 255f).toInt(), tone, tone, if (dark) 245 else 67)
    val radius = min(plate.width(), plate.height()) / 2f
    fillPaint.color = Color.BLACK
    fillPaint.shader = RadialGradient(
      lightX.coerceIn(plate.left, plate.right), plate.centerY(), plate.width() * .62f,
      shade(center), shade(edge), Shader.TileMode.CLAMP,
    )
    canvas.drawRoundRect(plate, radius, radius, fillPaint)
    fillPaint.shader = null
  }

  fun draw(canvas: Canvas, scroll: Float) {
    val foreground = if (dark) Color.argb(245, 255, 255, 255) else Color.argb(235, 0, 0, 0)
    val muted = if (dark) Color.argb(153, 235, 235, 245) else Color.argb(153, 60, 60, 67)
    val destructive = if (dark) Color.rgb(255, 82, 84) else Color.rgb(220, 30, 48)
    val dividerAlpha = style.dividerOpacity?.let { (it.coerceIn(0f, 1f) * 255f).toInt() } ?: if (dark) 17 else 26
    canvas.save()
    canvas.translate(0f, -scroll)
    for (row in rows) {
      if (row.isSeparator) {
        fillPaint.color = if (dark) Color.argb(dividerAlpha, 255, 255, 255) else Color.argb(dividerAlpha, 0, 0, 0)
        val y = row.rect.centerY()
        val half = style.dividerHeight * density / 2f
        canvas.drawRect(style.dividerInset * density, y - half, width - style.dividerInset * density, y + half, fillPaint)
        continue
      }
      val alpha = if (row.item.disabled) .38f else 1f
      val base = if (row.item.destructive) destructive else foreground
      val color = withAlpha(base, alpha)
      val left = leading(row.item) * density
      if (row.isTile) {
        drawTile(canvas, row, color)
        continue
      }
      if (row.isHeading) {
        subtitlePaint.color = muted
        val baseline = row.rect.bottom - 8f * density
        canvas.drawText(row.title, 0, row.title.length, left, baseline, subtitlePaint)
        continue
      }
      val centerY = row.rect.centerY()
      if (row.item.checked == true && !style.checkOnRight) {
        drawIcon(canvas, "check", null, Metrics.CheckCenter * density, centerY, 13.5f, color, 1.9f)
      }
      if (hasIcon(row.item)) {
        val center = (style.iconX + if (reservesCheck) Metrics.CheckShiftIcon else 0f) * density
        val slot = row.item.iconSlot
        if (slot != null) {
          drawIconView(canvas, slot, center, centerY, alpha)
        } else {
          drawIcon(canvas, row.item.icon, row.item.iconPath, center, centerY, style.iconSize, color, 1.45f)
        }
      }
      val trailingX = width - Metrics.TrailingCenter * density
      if (row.item.chevron) {
        drawIcon(canvas, "chevron", null, trailingX, centerY, Metrics.ChevronSize, color, 1.7f)
      } else if (style.checkOnRight && row.item.checked == true) {
        drawIcon(canvas, "check", null, trailingX, centerY, Metrics.RightCheckSize, color, 1.9f)
      }
      titlePaint.color = color
      val metrics = titlePaint.fontMetrics
      val subtitle = row.subtitle
      if (subtitle == null) {
        val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(row.title, 0, row.title.length, left, baseline, titlePaint)
      } else {
        canvas.drawText(row.title, 0, row.title.length, left, centerY - 2f * density, titlePaint)
        subtitlePaint.color = withAlpha(muted, alpha)
        canvas.drawText(subtitle, 0, subtitle.length, left, centerY + 16f * density, subtitlePaint)
      }
    }
    canvas.restore()
  }

  /** One button of a header row: icon above its label, centred in the tile. */
  private fun drawTile(canvas: Canvas, row: GlassRow, color: Int) {
    val iconSize = style.iconSize + Metrics.HeaderIconBonus
    val iconPixels = iconSize * density
    val gap = Metrics.HeaderGap * density
    val metrics = headerPaint.fontMetrics
    val block = iconPixels + gap + (metrics.descent - metrics.ascent)
    val top = row.rect.centerY() - block / 2f
    val centerX = row.rect.centerX()
    if (hasIcon(row.item)) {
      drawIcon(canvas, row.item.icon, row.item.iconPath, centerX, top + iconPixels / 2f, iconSize, color, 1.45f)
    }
    headerPaint.color = color
    val label = row.title
    val baseline = top + iconPixels + gap - metrics.ascent
    canvas.drawText(label, 0, label.length, centerX - headerPaint.measureText(label, 0, label.length) / 2f, baseline, headerPaint)
  }

  private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb((Color.alpha(color) * alpha).toInt(), Color.red(color), Color.green(color), Color.blue(color))

  private fun drawIconView(canvas: Canvas, slot: Int, centerX: Float, centerY: Float, alpha: Float) {
    val view = iconView(slot) ?: return
    if (view.width == 0 || view.height == 0) return
    val save = if (alpha < 1f) {
      canvas.saveLayerAlpha(
        centerX - view.width / 2f, centerY - view.height / 2f,
        centerX + view.width / 2f, centerY + view.height / 2f, (alpha * 255f).toInt(),
      )
    } else canvas.save()
    canvas.translate(centerX - view.width / 2f, centerY - view.height / 2f)
    view.draw(canvas)
    canvas.restoreToCount(save)
  }

  private fun drawIcon(
    canvas: Canvas, name: String?, customPath: String?, centerX: Float, centerY: Float,
    size: Float, color: Int, weight: Float,
  ) {
    val pixels = size * density
    val scale = pixels / 24f
    iconMatrix.setScale(scale, scale)
    iconMatrix.postTranslate(centerX - pixels / 2f, centerY - pixels / 2f)
    iconPath.reset()
    if (customPath != null) {
      val parsed = runCatching { PathParser.createPathFromPathData(customPath) }.getOrNull() ?: return
      parsed.transform(iconMatrix, iconPath)
      fillPaint.color = color
      canvas.drawPath(iconPath, fillPaint)
      return
    }
    val shape = GlassIcons.path(name ?: return) ?: return
    shape.transform(iconMatrix, iconPath)
    strokePaint.color = color
    strokePaint.strokeWidth = weight * density
    canvas.drawPath(iconPath, strokePaint)
  }

  private companion object {
    const val FontFit = .978f
    const val TitleTracking = -.012f
    const val PlateDark = .155f
    const val PlateShine = .03f
    const val PlateLight = .09f
  }
}
