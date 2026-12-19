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
import androidx.core.graphics.PathParser
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private object Metrics {
  const val MinimumWidth = 250f
  const val ContentInsetY = 10f
  const val PlateInsetX = 8f
  const val RowHeight = 42f
  const val SubtitleExtra = 16f
  const val SeparatorBlock = 21f
  const val SeparatorInset = 24f
  const val HeadingHeight = 30f
  const val CheckCenter = 28f
  const val LeadingWithCheck = 44f
  const val IconCenterWithCheck = 55f
  const val TextAfterIconWithCheck = 80f
  const val LeadingPlain = 28f
  const val IconCenterPlain = 40f
  const val TextAfterIconPlain = 64f
  const val TrailingInset = 24f
  const val TitleSize = 17f
  const val SubtitleSize = 13f
  const val IconSize = 19.5f
  // Additions for the chevron and the action header (the original had neither).
  const val ChevronCenter = 24f
  const val ChevronReserve = 20f
  const val ActionsHeight = 72f
  const val ActionsInsetX = 4f
  const val ActionMinCell = 76f
  const val ActionIconSize = 22f
}
/**
 * Menu rows, drawn with plain Canvas calls like the original. Differences: the text uses the
 * app's default font, icons come only from [GlassMenuItemRecord.iconPath] (SVG path data, 24 grid),
 * and the check mark is built in. The chevron and the action header row are new.
 */
internal class GlassMenuContent(
  private val context: Context,
  private val density: Float,
) {
  private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val iconMatrix = Matrix()
  private val iconPath = Path()
  private val checkPath = Path().apply { moveTo(4.5f, 12.8f); lineTo(9.8f, 18.5f); lineTo(19.5f, 5.5f) }
  private val chevronPath = Path().apply { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) }
  private var reservesCheck = false

  var rows: List<GlassRow> = emptyList()
    private set
  var width = 0f
    private set
  var height = 0f
    private set
  var dark = true

  fun setItems(items: List<GlassMenuItemRecord>, requestedWidth: Float?, maximumWidth: Float) {
    val typeface = Typeface.DEFAULT
    val fontScale = min(context.resources.configuration.fontScale, 1.35f)
    titlePaint.typeface = typeface
    subtitlePaint.typeface = typeface
    titlePaint.textSize = Metrics.TitleSize * density * fontScale * FontFit
    subtitlePaint.textSize = Metrics.SubtitleSize * density * fontScale * FontFit
    titlePaint.letterSpacing = TitleTracking
    subtitlePaint.letterSpacing = 0f
    reservesCheck = items.any { it.checked != null }
    val built = items.mapIndexed { index, item -> GlassRow(item, index) }

    var widest = Metrics.MinimumWidth * density
    for (row in built) {
      if (row.isSeparator) continue
      if (row.isActions) {
        widest = max(widest, (row.item.actions?.size ?: 1) * Metrics.ActionMinCell * density + 2f * Metrics.PlateInsetX * density)
        continue
      }
      val paint = titlePaint
      val text = paint.measureText(row.item.title)
      val needed = leading(row.item) * density + text + trailing(row.item) * density
      widest = max(widest, needed)
    }
    width = min(requestedWidth?.times(density) ?: ceil(widest), maximumWidth)

    var y = Metrics.ContentInsetY * density
    val rowScale = max(fontScale, 1f)
    for (row in built) {
      val rowHeight = when {
        row.isSeparator -> Metrics.SeparatorBlock
        row.isActions -> Metrics.ActionsHeight * rowScale
        row.isHeading -> Metrics.HeadingHeight * rowScale
        row.item.subtitle != null -> (Metrics.RowHeight + Metrics.SubtitleExtra) * rowScale
        else -> Metrics.RowHeight * rowScale
      } * density
      row.rect.set(Metrics.PlateInsetX * density, y, width - Metrics.PlateInsetX * density, y + rowHeight)
      y += rowHeight
      if (row.isActions) {
        layoutActions(row)
      } else if (!row.isSeparator) {
        val available = width - leading(row.item) * density - trailing(row.item) * density
        row.title = TextUtils.ellipsize(row.item.title, titlePaint, available, TextUtils.TruncateAt.END)
        row.subtitle = row.item.subtitle?.let { TextUtils.ellipsize(it, subtitlePaint, available, TextUtils.TruncateAt.END) }
      }
    }
    height = y + Metrics.ContentInsetY * density
    rows = built
  }

  private fun leading(item: GlassMenuItemRecord): Float = when {
    item.heading -> if (reservesCheck) Metrics.LeadingWithCheck else Metrics.LeadingPlain
    reservesCheck -> if (hasIcon(item)) Metrics.TextAfterIconWithCheck else Metrics.LeadingWithCheck
    else -> if (hasIcon(item)) Metrics.TextAfterIconPlain else Metrics.LeadingPlain
  }

  private fun trailing(item: GlassMenuItemRecord): Float =
    Metrics.TrailingInset + if (item.chevron) Metrics.ChevronReserve else 0f

  private fun hasIcon(item: GlassMenuItemRecord) = item.iconPath != null

  /** Splits the header row into equal cells, one per action. */
  private fun layoutActions(row: GlassRow) {
    row.actionRects.clear()
    val actions = row.item.actions ?: return
    if (actions.isEmpty()) return
    val inset = Metrics.ActionsInsetX * density
    val cell = (row.rect.width() - 2f * inset) / actions.size
    for (i in actions.indices) {
      val left = row.rect.left + inset + cell * i
      row.actionRects.add(RectF(left, row.rect.top, left + cell, row.rect.bottom))
    }
  }

  /** The action under a point in menu coordinates (scroll already added), or null. */
  fun actionAt(x: Float, y: Float): GlassMenuItemRecord? {
    for (row in rows) {
      if (!row.isActions) continue
      val actions = row.item.actions ?: continue
      for (i in row.actionRects.indices) {
        val action = actions[i]
        if (!action.disabled && row.actionRects[i].contains(x, y)) return action
      }
    }
    return null
  }

  fun rowAt(x: Float, y: Float): GlassRow? =
    rows.firstOrNull { it.selectable && y >= it.rect.top && y < it.rect.bottom && x >= 0f && x <= width }

  fun nearestRow(x: Float, y: Float, slack: Float): GlassRow? {
    if (x < -slack || x > width + slack || y < -slack || y > height + slack) return null
    var best: GlassRow? = null
    var distance = Float.MAX_VALUE
    for (row in rows) {
      if (!row.selectable) continue
      val gap = when {
        y < row.rect.top -> row.rect.top - y
        y > row.rect.bottom -> y - row.rect.bottom
        else -> 0f
      }
      if (gap < distance) {
        distance = gap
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
    val radius = plate.height() / 2f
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
    canvas.save()
    canvas.translate(0f, -scroll)
    for (row in rows) {
      if (row.isSeparator) {
        fillPaint.color = if (dark) Color.argb(17, 255, 255, 255) else Color.argb(26, 0, 0, 0)
        val y = row.rect.centerY()
        val half = density / 2f
        canvas.drawRect(Metrics.SeparatorInset * density, y - half, width - Metrics.SeparatorInset * density, y + half, fillPaint)
        continue
      }
      if (row.isActions) {
        drawActions(canvas, row, foreground, destructive)
        continue
      }
      val alpha = if (row.item.disabled) .38f else 1f
      val base = if (row.item.destructive) destructive else foreground
      val color = withAlpha(base, alpha)
      val left = leading(row.item) * density
      if (row.isHeading) {
        subtitlePaint.color = muted
        val baseline = row.rect.bottom - 8f * density
        canvas.drawText(row.title, 0, row.title.length, left, baseline, subtitlePaint)
        continue
      }
      val centerY = row.rect.centerY()
      if (row.item.checked == true) {
        drawIcon(canvas, checkPath, null, Metrics.CheckCenter * density, centerY, 13.5f, color, 1.9f)
      }
      if (hasIcon(row.item)) {
        val center = (if (reservesCheck) Metrics.IconCenterWithCheck else Metrics.IconCenterPlain) * density
        drawIcon(canvas, null, row.item.iconPath, center, centerY, Metrics.IconSize, color, 1.45f)
      }
      if (row.item.chevron) {
        drawIcon(canvas, chevronPath, null, width - Metrics.ChevronCenter * density, centerY, 11f, withAlpha(muted, alpha), 1.9f)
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

  private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb((Color.alpha(color) * alpha).toInt(), Color.red(color), Color.green(color), Color.blue(color))

  private fun drawActions(canvas: Canvas, row: GlassRow, foreground: Int, destructive: Int) {
    val actions = row.item.actions ?: return
    for (i in actions.indices) {
      val action = actions[i]
      val cell = row.actionRects.getOrNull(i) ?: continue
      val alpha = if (action.disabled) .38f else 1f
      val color = withAlpha(if (action.destructive) destructive else foreground, alpha)
      val label = TextUtils.ellipsize(action.title, subtitlePaint, cell.width() - 8f * density, TextUtils.TruncateAt.END)
      subtitlePaint.color = color
      val labelWidth = subtitlePaint.measureText(label, 0, label.length)
      val metrics = subtitlePaint.fontMetrics
      if (hasIcon(action)) {
        drawIcon(canvas, null, action.iconPath, cell.centerX(), cell.centerY() - 10f * density, Metrics.ActionIconSize, color, 1.45f)
        canvas.drawText(label, 0, label.length, cell.centerX() - labelWidth / 2f, cell.centerY() + 22f * density, subtitlePaint)
      } else {
        val baseline = cell.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(label, 0, label.length, cell.centerX() - labelWidth / 2f, baseline, subtitlePaint)
      }
    }
  }

  /** Draws [stroke] as a line icon, or [customPath] (SVG path data) filled. Both use a 24 unit grid. */
  private fun drawIcon(
    canvas: Canvas, stroke: Path?, customPath: String?, centerX: Float, centerY: Float,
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
    val shape = stroke ?: return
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
