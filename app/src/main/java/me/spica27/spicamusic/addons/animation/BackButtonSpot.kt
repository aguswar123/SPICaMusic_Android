package me.spica27.spicamusic.addons.animation

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/** Where the bottom bar's Back button is on screen, for closing a page without a real touch. */
internal object BackButtonSpot {
    var center = Offset.Unspecified
}

/** Put it on the box that starts with the Back button. The button is as wide as the box is high. */
internal fun Modifier.reportBackButton(): Modifier =
    onGloballyPositioned {
        val half = it.size.height / 2f
        BackButtonSpot.center = it.positionInRoot() + Offset(half, half)
    }
