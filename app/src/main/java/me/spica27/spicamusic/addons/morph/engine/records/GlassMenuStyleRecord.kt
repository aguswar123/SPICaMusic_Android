package me.spica27.spicamusic.addons.morph.engine.records

/**
 * Layout of the menu (Morph layout settings). All sizes are in dp. Defaults are the original look.
 * [iconX] is the icon centre measured from the left edge of the menu.
 */
class GlassMenuStyleRecord(
  val headerTextSize: Float = 13f,
  val textSize: Float = 17f,
  val subtitleSize: Float = 13f,
  val iconSize: Float = 19.5f,
  val iconX: Float = 40f,
  val textGap: Float = 14.25f,
  val rowHeight: Float = 42f,
  val dividerSpacing: Float = 10f,
  val dividerHeight: Float = 1f,
  val dividerOpacity: Float? = null,
  val dividerInset: Float = 24f,
  val cornerRadius: Float = 34f,
  val checkOnRight: Boolean = false,
)
