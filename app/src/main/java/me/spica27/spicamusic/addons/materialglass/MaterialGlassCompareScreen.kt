package me.spica27.spicamusic.addons.materialglass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton

private val PillWidth = 220.dp
private val PillHeight = 64.dp
private val Margin = 48.dp

/** Real V2 next to the port, over the same vertical stripes. */
@Composable
fun MaterialGlassCompareScreen() {
    val backdrop = rememberLayerBackdrop()
    val shapes = with(LocalDensity.current) {
        val margin = Margin.toPx()
        val rect = Rect(margin, margin, margin + PillWidth.toPx(), margin + PillHeight.toPx())
        listOf(GlassShape(rect, PillHeight.toPx() / 2f))
    }

    DemoStage(backdrop) {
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
                Label(R.string.material_glass_port)
                Box(
                    Modifier
                        .size(PillWidth + Margin * 2, PillHeight + Margin * 2)
                        .mergedGlass(backdrop, { shapes }),
                )
                Label(R.string.material_glass_demo)
                MergeDemo(backdrop)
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
