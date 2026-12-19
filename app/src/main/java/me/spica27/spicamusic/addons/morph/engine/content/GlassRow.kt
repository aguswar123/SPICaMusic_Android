package me.spica27.spicamusic.addons.morph.engine.content

import android.graphics.RectF
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

internal class GlassRow(val item: GlassMenuItemRecord, val index: Int) {
  val rect = RectF()
  var title: CharSequence = ""
  var subtitle: CharSequence? = null
  /** Cells of an action header row, filled by the layout. Empty for other rows. */
  val actionRects = ArrayList<RectF>()
  val isSeparator get() = item.separator
  val isHeading get() = item.heading
  val isActions get() = item.actions != null
  val selectable get() = !item.separator && !item.heading && !item.disabled && item.actions == null
}
