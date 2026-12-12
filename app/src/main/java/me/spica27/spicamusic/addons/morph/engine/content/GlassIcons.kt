package me.spica27.spicamusic.addons.morph.engine.content

import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser

internal object GlassIcons {
  private val cache = HashMap<String, Path>()

  fun path(name: String): Path? = cache[name] ?: build(name)?.also { cache[name] = it }

  private fun build(name: String): Path? = when (name) {
    "check" -> Path().apply { moveTo(4.5f, 12.8f); lineTo(9.8f, 18.5f); lineTo(19.5f, 5.5f) }
    "grid" -> Path().apply {
      for (x in listOf(3.5f, 13.5f)) for (y in listOf(3.5f, 13.5f)) {
        addRoundRect(RectF(x, y, x + 7f, y + 7f), 1.8f, 1.8f, Path.Direction.CW)
      }
    }
    "list" -> Path().apply {
      for (y in listOf(6f, 12f, 18f)) {
        moveTo(8.5f, y); lineTo(21f, y)
        addCircle(3.9f, y, .35f, Path.Direction.CW)
      }
    }
    "plus" -> Path().apply { moveTo(12f, 4f); lineTo(12f, 20f); moveTo(4f, 12f); lineTo(20f, 12f) }
    "filter" -> Path().apply {
      moveTo(3.5f, 7f); lineTo(20.5f, 7f); moveTo(6.5f, 12f); lineTo(17.5f, 12f); moveTo(9.5f, 17f); lineTo(14.5f, 17f)
    }
    "ellipsis" -> Path().apply { for (x in listOf(5f, 12f, 19f)) addCircle(x, 12f, .9f, Path.Direction.CW) }
    "trash" -> Path().apply {
      moveTo(4f, 6.5f); lineTo(20f, 6.5f)
      moveTo(9f, 6.5f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 6.5f)
      moveTo(6f, 6.5f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 6.5f)
      moveTo(10f, 10f); lineTo(10.3f, 16.5f); moveTo(14f, 10f); lineTo(13.7f, 16.5f)
    }
    "share" -> Path().apply {
      moveTo(12f, 15f); lineTo(12f, 3.5f); moveTo(8f, 7f); lineTo(12f, 3.5f); lineTo(16f, 7f)
      moveTo(8f, 10.5f); lineTo(5.5f, 10.5f); lineTo(5.5f, 20.5f); lineTo(18.5f, 20.5f); lineTo(18.5f, 10.5f); lineTo(16f, 10.5f)
    }
    "pencil" -> Path().apply {
      moveTo(4f, 20f); lineTo(5f, 15.5f); lineTo(16f, 4.5f); lineTo(19.5f, 8f); lineTo(8.5f, 19f); close()
      moveTo(14f, 6.5f); lineTo(17.5f, 10f)
    }
    "copy" -> Path().apply {
      addRoundRect(RectF(8.5f, 8.5f, 20f, 20f), 2.5f, 2.5f, Path.Direction.CW)
      moveTo(15.5f, 5.5f); lineTo(15.5f, 5f); quadTo(15.5f, 4f, 13.5f, 4f); lineTo(6f, 4f)
      quadTo(4f, 4f, 4f, 6f); lineTo(4f, 13.5f); quadTo(4f, 15.5f, 5.5f, 15.5f)
    }
    "heart" -> Path().apply {
      moveTo(12f, 20f)
      cubicTo(5f, 15f, 3f, 11.5f, 3f, 8.6f); cubicTo(3f, 6f, 5f, 4.2f, 7.4f, 4.2f); cubicTo(9.3f, 4.2f, 11f, 5.3f, 12f, 7f)
      cubicTo(13f, 5.3f, 14.7f, 4.2f, 16.6f, 4.2f); cubicTo(19f, 4.2f, 21f, 6f, 21f, 8.6f); cubicTo(21f, 11.5f, 19f, 15f, 12f, 20f); close()
    }
    "folder" -> Path().apply {
      moveTo(3.5f, 18f); lineTo(3.5f, 6.5f); quadTo(3.5f, 5f, 5f, 5f); lineTo(9.5f, 5f); lineTo(11.5f, 7.5f); lineTo(19f, 7.5f)
      quadTo(20.5f, 7.5f, 20.5f, 9f); lineTo(20.5f, 18f); quadTo(20.5f, 19.5f, 19f, 19.5f); lineTo(5f, 19.5f); quadTo(3.5f, 19.5f, 3.5f, 18f); close()
    }
    "sort" -> Path().apply {
      moveTo(8f, 19.5f); lineTo(8f, 4.5f); moveTo(4f, 8.5f); lineTo(8f, 4.5f); lineTo(12f, 8.5f)
      moveTo(16f, 4.5f); lineTo(16f, 19.5f); moveTo(12f, 15.5f); lineTo(16f, 19.5f); lineTo(20f, 15.5f)
    }
    "clock" -> Path().apply {
      addCircle(12f, 12f, 8.5f, Path.Direction.CW)
      moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
    }
    "star" -> data("M12 3.5 l2.6 5.4 5.9 0.8 -4.3 4.1 1 5.9 L12 17 l-5.2 2.7 1 -5.9 -4.3 -4.1 5.9 -0.8 z")
    "download" -> data("M3 12 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 M12 7 v9 M8 12.5 l4 4 4 -4")
    "play" -> data("M7 4.5 l12 7.5 -12 7.5 z")
    "shuffle" -> data("M3 7 h3.5 c5 0 5 10 10 10 H21 M3 17 h3.5 c1.6 0 2.7 -0.8 3.6 -2 M13.5 9 c0.8 -1.2 1.9 -2 3 -2 H21 M18.5 4.5 L21 7 l-2.5 2.5 M18.5 14.5 L21 17 l-2.5 2.5")
    "pin" -> data("M9 4 h6 M10 4 v6 l-3 4 h10 l-3 -4 V4 M12 14 v6")
    "playlist" -> data("M4 7 h4 M6 5 v4 M11 7 h9 M4 13 h16 M4 18 h16")
    "next" -> data("M5 5 l9 7 -9 7 z M18 5 v14")
    "mic" -> data("M14 4 l6 6 -5 5 -6 -6 z M10 13 l-6 7 M8 17 l-2 -2")
    "radio" -> data("M2.5 12 a2.5 2.5 0 1 0 5 0 a2.5 2.5 0 1 0 -5 0 M11 8.5 a5 5 0 0 1 0 7 M15 6 a9 9 0 0 1 0 12")
    "chevron" -> data("M9 5 l7 7 -7 7")
    "album" -> Path().apply {
      addRoundRect(RectF(4f, 4f, 20f, 20f), 3.5f, 3.5f, Path.Direction.CW)
      addCircle(12f, 12f, 3f, Path.Direction.CW)
    }
    else -> null
  }

  private fun data(pathData: String): Path? = runCatching { PathParser.createPathFromPathData(pathData) }.getOrNull()
}
