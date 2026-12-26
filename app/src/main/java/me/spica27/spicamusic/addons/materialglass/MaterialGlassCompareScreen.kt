package me.spica27.spicamusic.addons.materialglass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.Capsule
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton
import me.spica27.spicamusic.addons.liquidglass.utils.GlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.ui.navigation.LocalBackStack

private val PillWidth = 220.dp
private val PillHeight = 64.dp
private val Margin = 48.dp

/** Real V2 next to the port, over the same vertical stripes. */
@Composable
fun MaterialGlassCompareScreen() {
    val backStack = LocalBackStack.current
    val backdrop = rememberLayerBackdrop()
    val surface = MaterialTheme.colorScheme.surface
    val values = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    // The same saved settings, with the lens off until it is ported.
    val look = GlassLook(values + (GlassOpt.RefractionHeight to 0f), rememberGlassHighlightStyle())
    val tint = surface.copy(alpha = surface.alpha * look.surfaceAlpha)

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(
                    Brush.linearGradient(
                        0f to Color(0xFFE91E63),
                        0.25f to Color(0xFFFFEB3B),
                        0.5f to Color(0xFF00BCD4),
                        0.75f to Color(0xFF3F1D63),
                        1f to Color(0xFFFFFFFF),
                        start = Offset.Zero,
                        end = Offset(220f, 0f),
                        tileMode = TileMode.Mirror,
                    ),
                ),
        )
        IconButton(
            onClick = { backStack.removeLastOrNull() },
            modifier = Modifier.statusBarsPadding().padding(8.dp).background(surface, Capsule()),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Label(R.string.material_glass_needs_13)
            } else {
                Label(R.string.material_glass_full_v2)
                LiquidButton(
                    onClick = {},
                    backdrop = backdrop,
                    modifier = Modifier.width(PillWidth).height(PillHeight),
                ) {}
                Label(R.string.material_glass_plain_v2)
                Box(
                    Modifier
                        .size(PillWidth, PillHeight)
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { Capsule() },
                            effects = { look.applyEffects(this) },
                            highlight = null,
                            shadow = null,
                            onDrawSurface = { drawRect(tint) },
                        ),
                )
                Label(R.string.material_glass_port)
                Box(
                    Modifier
                        .size(PillWidth + Margin * 2, PillHeight + Margin * 2)
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { RectangleShape },
                            effects = {
                                look.applyEffects(this)
                                // toPx() here already includes the render quality scale.
                                val margin = Margin.toPx()
                                val rect = Rect(
                                    margin,
                                    margin,
                                    margin + PillWidth.toPx(),
                                    margin + PillHeight.toPx(),
                                )
                                mergedMask(listOf(GlassShape(rect, PillHeight.toPx() / 2f)), tint)
                            },
                            highlight = null,
                            shadow = null,
                        ),
                )
            }
        }
    }
}

@Composable
private fun Label(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface, Capsule())
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}
