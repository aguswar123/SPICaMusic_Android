// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the background is showing right now. */
internal sealed interface ArtworkFlowStatus {
    data object NoImage : ArtworkFlowStatus

    data object OldAndroid : ArtworkFlowStatus

    data object Preparing : ArtworkFlowStatus

    data object Showing : ArtworkFlowStatus

    data class Failed(
        val message: String,
    ) : ArtworkFlowStatus
}

/** The frame shown until movement is added. A later time than 0 spreads the layers apart. */
private const val STILL_TIME = 12f

/**
 * The artwork flow background. Draws the two-color gradient when there is no cover,
 * on Android 12 and older, or if the effect cannot be created.
 */
@Composable
internal fun ArtworkFlowBackground(
    cover: Bitmap?,
    colors: ArtworkFlowColors,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onStatus: (ArtworkFlowStatus) -> Unit = {},
) {
    if (cover != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ShaderBackground(cover, colors, dark, modifier, onStatus)
    } else {
        val status = if (cover == null) ArtworkFlowStatus.NoImage else ArtworkFlowStatus.OldAndroid
        LaunchedEffect(status) { onStatus(status) }
        GradientBackground(colors, dark, modifier)
    }
}

@Composable
private fun GradientBackground(
    colors: ArtworkFlowColors,
    dark: Boolean,
    modifier: Modifier,
) {
    Box(
        modifier
            .background(Color.Black)
            .background(
                Brush.linearGradient(listOf(Color(colors.primary), Color(colors.secondary))),
                alpha = if (dark) 0.73f else 0.98f,
            ),
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun ShaderBackground(
    cover: Bitmap,
    colors: ArtworkFlowColors,
    dark: Boolean,
    modifier: Modifier,
    onStatus: (ArtworkFlowStatus) -> Unit,
) {
    val prepared by produceState<Result<RuntimeShader>?>(initialValue = null, cover) {
        value = null
        value = withContext(Dispatchers.Default) { runCatching { createShader(cover) } }
    }
    val shader = prepared?.getOrNull()
    val error = prepared?.exceptionOrNull()
    val status =
        when {
            shader != null -> ArtworkFlowStatus.Showing
            error != null -> ArtworkFlowStatus.Failed(error.message ?: error.javaClass.simpleName)
            else -> ArtworkFlowStatus.Preparing
        }
    LaunchedEffect(status) { onStatus(status) }

    if (shader == null) {
        GradientBackground(colors, dark, modifier)
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    Box(
        modifier.drawBehind {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("darkness", if (dark) 1f else 0f)
            drawRect(brush)
        },
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createShader(cover: Bitmap): RuntimeShader {
    val soft = softenCover(cover)
    val input = BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    input.filterMode = BitmapShader.FILTER_MODE_LINEAR
    return RuntimeShader(ARTWORK_FLOW_SHADER).apply {
        setInputShader("cover", input)
        setFloatUniform("coverSize", soft.width.toFloat(), soft.height.toFloat())
        setFloatUniform("time", STILL_TIME)
        // No music yet (patch 3) and contrast follows the phone from patch 1C.
        setFloatUniform("contrast", 0f)
        setFloatUniform("energy", 0f)
        setFloatUniform("pulse", 0f)
        setFloatUniform("melodyPulse", 0f)
        setFloatUniform("melody", 0f)
        setFloatUniform("detail", 0f)
        setFloatUniform("band", FloatArray(6))
    }
}
