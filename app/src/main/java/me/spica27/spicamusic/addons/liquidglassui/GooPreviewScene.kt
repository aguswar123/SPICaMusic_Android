package me.spica27.spicamusic.addons.liquidglassui

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.liquidglass.GlassButton
import dev.liquidglass.GlassButtonGroup
import dev.liquidglass.GlassGlyphIcon
import dev.liquidglass.GlassGlyphs
import dev.liquidglass.GlassScene
import dev.liquidglass.GlassStandard
import dev.liquidglass.GlassTheme
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/*
 * Preview 1: the original goo button group (GlassButtonGroup). Three round glass buttons in one
 * group; the slider changes the gap, and when the buttons come close they melt together.
 * Uses the library's own GlassScene, so it runs beside Liquid glass v2 on this screen only.
 */

@Composable
fun LiquidGlassUiGooScreen() {
    val backStack = LocalBackStack.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GooPreviewScene(onBack = { backStack.removeLastOrNull() })
    } else {
        AboutScaffold(title = stringResource(R.string.lgu_goo_title)) {
            item(key = "too_old") {
                AboutSectionCard(title = stringResource(R.string.lgu_goo_title)) {
                    AboutRow(
                        title = stringResource(R.string.lgu_android_too_old),
                        icon = Icons.Default.Info,
                    )
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun GooPreviewScene(onBack: () -> Unit) {
    val dark = isSystemInDarkTheme()
    var ios27 by remember { mutableStateOf(false) }
    var gap by remember { mutableFloatStateOf(14f) }
    var taps by remember { mutableIntStateOf(0) }
    val iconColor = if (dark) Color.White else Color(0xFF1C1C1E)
    val standard = if (ios27) GlassStandard.Ios27 else GlassStandard.Ios26

    GlassTheme(darkTheme = dark, standard = standard) {
        GlassScene(
            modifier = Modifier.fillMaxSize(),
            background = { GooPreviewBackground() },
        ) {
            GlassButton(
                onClick = onBack,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .size(48.dp),
                height = 48.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                GlassGlyphIcon(GlassGlyphs.arrowBack, iconColor)
            }

            GlassButtonGroup(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(160.dp),
            ) {
                val step = (56f + gap).dp
                GlassButton(
                    onClick = { taps++ },
                    modifier = Modifier.align(Alignment.Center).offset(x = -step).size(56.dp),
                    height = 56.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    GlassGlyphIcon(GlassGlyphs.remove, iconColor)
                }
                GlassButton(
                    onClick = { taps++ },
                    modifier = Modifier.align(Alignment.Center).size(56.dp),
                    height = 56.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    GlassGlyphIcon(GlassGlyphs.add, iconColor)
                }
                GlassButton(
                    onClick = { taps++ },
                    modifier = Modifier.align(Alignment.Center).offset(x = step).size(56.dp),
                    height = 56.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    GlassGlyphIcon(GlassGlyphs.refresh, iconColor)
                }
            }

            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.lgu_goo_hint), color = Color.White)
                Text(stringResource(R.string.lgu_goo_gap, gap.toInt()), color = Color.White)
                Slider(value = gap, onValueChange = { gap = it }, valueRange = 0f..120f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.lgu_goo_ios27), color = Color.White)
                    Switch(checked = ios27, onCheckedChange = { ios27 = it })
                }
                Text(stringResource(R.string.lgu_goo_taps, taps), color = Color.White)
            }
        }
    }
}

/** Colorful shapes and stripes, so the glass has something to bend and blur. */
@Composable
private fun GooPreviewBackground() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1B2A6B), Color(0xFF8E3FC4), Color(0xFFFF7A59))))
        val w = size.width
        val h = size.height
        drawCircle(Color(0xFFFFD54F), radius = w * 0.22f, center = Offset(w * 0.2f, h * 0.3f))
        drawCircle(Color(0xFF26C6DA), radius = w * 0.28f, center = Offset(w * 0.85f, h * 0.45f))
        drawCircle(Color(0xFFEC407A), radius = w * 0.2f, center = Offset(w * 0.4f, h * 0.7f))
        val stripe = Color.White.copy(alpha = 0.35f)
        for (i in 0 until 12) {
            drawRect(
                color = stripe,
                topLeft = Offset(0f, h * 0.25f + i * h * 0.045f),
                size = Size(w, h * 0.012f),
            )
        }
    }
}
