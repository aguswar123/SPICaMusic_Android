package me.spica27.spicamusic.addons.liquidglassui

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.liquidglass.GlassButton
import dev.liquidglass.GlassGlyphIcon
import dev.liquidglass.GlassGlyphs
import dev.liquidglass.prewarmGlass

/* Parts shared by the Liquid glass UI preview screens. */

/**
 * Prepares the glass shaders in the background (the library's own sample does this at app start),
 * so the first morph does not stall while a shader is built. Safe to call on any Android version.
 */
@Composable
internal fun PrewarmGlassEffect() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { prewarmGlass(context) }
}

/** Colorful shapes and stripes, so the glass has something to bend and blur. */
@Composable
internal fun GlassPreviewBackground() {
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

/** Glass back button in the top left corner of a GlassScene. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun BoxScope.GlassPreviewBackButton(
    onBack: () -> Unit,
    iconColor: Color,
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
}
