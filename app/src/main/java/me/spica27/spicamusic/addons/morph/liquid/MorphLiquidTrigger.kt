package me.spica27.spicamusic.addons.morph.liquid

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

/**
 * Stage 1 trigger of the Liquid glass v2 renderer: a plain round button that opens the menu in
 * [MorphLiquidHost]. The glass button and the morph come in later stages.
 */
@Composable
fun MorphLiquidTrigger(
    items: List<GlassMenuItemRecord>,
    tint: Int,
    label: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 48.dp,
    buttonWidth: Dp? = null,
    @DrawableRes iconRes: Int,
    iconPadding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
) {
    val morph = LocalMorphLiquid.current
    val select = rememberUpdatedState(onSelect)
    val click = rememberUpdatedState(onClick)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val owner = remember { Any() }
    val shape = RoundedCornerShape(buttonSize / 2)
    Box(
        modifier =
            modifier
                .size(buttonWidth ?: buttonSize, buttonSize)
                .graphicsLayer {
                    // The trigger fades while its menu is out (the menu grows from it).
                    val controller = morph?.controller
                    alpha = if (controller != null && controller.activeOwner === owner) controller.sourceOpacity else 1f
                }.onGloballyPositioned { bounds = it.boundsInWindow() }
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                }.clickable {
                    val action = click.value
                    if (action != null) {
                        action()
                    } else {
                        morph?.controller?.open(MorphLiquidRequest(bounds, items, tint, owner) { select.value(it) })
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color(tint)),
            modifier = Modifier.size(buttonSize).padding(iconPadding),
        )
    }
}
