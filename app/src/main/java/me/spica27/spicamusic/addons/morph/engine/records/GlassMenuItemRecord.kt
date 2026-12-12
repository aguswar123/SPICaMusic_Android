package me.spica27.spicamusic.addons.morph.engine.records

class GlassMenuItemRecord(
  val id: String = "",
  val title: String = "",
  val subtitle: String? = null,
  val icon: String? = null,
  val iconPath: String? = null,
  val iconSlot: Int? = null,
  val checked: Boolean? = null,
  val destructive: Boolean = false,
  val disabled: Boolean = false,
  val keepOpen: Boolean = false,
  val separator: Boolean = false,
  val heading: Boolean = false,
  /** Shows a ">" at the right side of the row. */
  val chevron: Boolean = false,
  /** A header row: these buttons (icon above label) are shown side by side. Other fields of this item are ignored. */
  val actions: List<GlassMenuItemRecord>? = null,
)
