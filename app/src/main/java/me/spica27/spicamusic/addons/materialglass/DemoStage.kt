package me.spica27.spicamusic.addons.materialglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.Capsule
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/** Striped background recorded into [backdrop], a back button, and [content] on top. */
@Composable
internal fun DemoStage(backdrop: LayerBackdrop, content: @Composable BoxScope.() -> Unit) {
    val backStack = LocalBackStack.current
    val surface = MaterialTheme.colorScheme.surface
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
                )
                .drawBehind {
                    // Thin horizontal lines make the bending visible on every edge.
                    var y = 0f
                    while (y < size.height) {
                        drawRect(Color.Black, Offset(0f, y), Size(size.width, 2.dp.toPx()))
                        y += 14.dp.toPx()
                    }
                },
        )
        IconButton(
            onClick = { backStack.removeLastOrNull() },
            modifier = Modifier.statusBarsPadding().padding(8.dp).background(surface, Capsule()),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        }
        content()
    }
}
