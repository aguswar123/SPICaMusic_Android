package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager

/** Plain rounded corners in the song, album and artist lists. Android cuts them much faster. */
object NormalCornersAddon : Addon {
    override val id = "normal_corners"
    override val titleRes = R.string.normal_corners_title
    override val descriptionRes = R.string.normal_corners_description
    override val defaultEnabled = true
}

private var normalCorners by mutableStateOf(true)

/** Follows the add-on switch. Call it once, near the root of the app. */
@Composable
internal fun NormalCornersSync() {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(NormalCornersAddon) }
    val on by flow.collectAsStateWithLifecycle(initialValue = true)
    SideEffect { normalCorners = on }
}

/** The corner shape of list covers and cards: plain, or the smooth continuous one. */
internal fun listCornerShape(corner: Dp): Shape =
    if (normalCorners) {
        RoundedCornerShape(corner)
    } else {
        RoundedRectangle(corner, RoundedCornerStyle.Continuous)
    }
