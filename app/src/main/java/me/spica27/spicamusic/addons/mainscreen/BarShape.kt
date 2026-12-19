package me.spica27.spicamusic.addons.mainscreen

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle

/** The one corner style of the mini player, bottom bar, top bar and player: Continuous (smooth, G2 curve). */
internal fun continuousShape(radius: Dp): Shape = RoundedRectangle(radius, RoundedCornerStyle.Continuous)
