package me.spica27.spicamusic.addons.morph.engine.content

import android.graphics.RectF
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

internal class GlassRow(val item: GlassMenuItemRecord, val index: Int) {
  val rect = RectF()
  var tileIndex = 0
  var tileCount = 0
  var hitLeft = 0f
  var hitRight = Float.MAX_VALUE
  val isTile get() = tileCount > 0
  var title: CharSequence = ""
  var subtitle: CharSequence? = null
  val isSeparator get() = item.separator
  val isHeading get() = item.heading
  val selectable get() = !item.separator && !item.heading && !item.disabled
}
