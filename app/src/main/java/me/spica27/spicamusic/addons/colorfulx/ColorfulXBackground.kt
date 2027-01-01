package me.spica27.spicamusic.addons.colorfulx

import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import me.spica27.spicamusic.addons.colorfulx.engine.ColorfulXCpuRenderer
import me.spica27.spicamusic.addons.colorfulx.engine.ColorfulXEngine
import me.spica27.spicamusic.addons.colorfulx.engine.ColorfulXShaderRenderer

/**
 * The animated ColorfulX gradient. Put it behind your content.
 *
 * Options have the same names as the original library. [frameLimit] 0 = unlimited.
 * [renderScale] below 1 draws smaller and stretches (saves battery).
 * Android 13+ uses the GPU shader. Android 10-12 (or a shader that fails) uses a CPU
 * fallback with the same math at low resolution: no noise, [renderScale] ignored.
 */
@Composable
fun ColorfulXBackground(
    colors: List<ColorfulXColor>,
    modifier: Modifier = Modifier,
    speed: Float = 0.2f,
    bias: Float = 0.01f,
    noise: Float = 0f,
    power: Float = 4f,
    transitionSpeed: Float = 5f,
    frameLimit: Int = 0,
    renderScale: Float = 1f,
    repeats: Boolean = true,
    enabled: Boolean = true,
    engine: ColorfulXEngine = remember { ColorfulXEngine() },
    /** While not [enabled]: frames still run until a color change is done. */
    finishFade: Boolean = false,
) {
    val gpu =
        remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ColorfulXShaderRenderer() else null
        }
    val cpu = remember { ColorfulXCpuRenderer() }
    val layer = rememberGraphicsLayer().apply { compositingStrategy = CompositingStrategy.Offscreen }
    val applied = remember { AppliedColors() }
    var tick by remember { mutableIntStateOf(0) }

    // Stopped: one spot per different color, so a main color can't take most of the spots.
    val still = speed < ColorfulXEngine.STILL_SPEED
    val shown = if (still) colors.distinct() else colors
    val shownRepeats = repeats && !still

    // Before the first draw: hand the options and colors to the engine.
    SideEffect {
        engine.syncSettings(speed, bias, noise, power, transitionSpeed, frameLimit)
        if (applied.colors != shown || applied.repeats != shownRepeats) {
            // The very first colors appear at once, later changes fade.
            engine.setColors(shown, animated = applied.colors != null, repeats = shownRepeats)
            applied.colors = shown
            applied.repeats = shownRepeats
        }
    }

    // One tick per screen frame. Stops when the app is in the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(engine, enabled, finishFade, shown, lifecycle) {
        if (!enabled && !finishFade) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (enabled || !engine.isColorTransitionCompleted) {
                withFrameNanos {
                    if (engine.shouldRenderNextFrame()) {
                        engine.update()
                        engine.markRendered()
                        tick++
                    }
                }
            }
        }
    }

    Spacer(
        modifier.fillMaxSize().drawBehind {
            tick // reading it makes this block run again on every tick
            val frame = engine.buildFrame()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && gpu != null && gpu.isAvailable) {
                gpu.draw(this, layer, frame, renderScale)
            } else {
                cpu.draw(this, frame)
            }
        },
    )
}

private class AppliedColors {
    var colors: List<ColorfulXColor>? = null
    var repeats: Boolean = true
}

private fun ColorfulXEngine.syncSettings(
    speed: Float,
    bias: Float,
    noise: Float,
    power: Float,
    transitionSpeed: Float,
    frameLimit: Int,
) {
    if (this.speed != speed.toDouble()) this.speed = speed.toDouble()
    if (this.bias != bias.toDouble()) this.bias = bias.toDouble()
    if (this.noise != noise.toDouble()) this.noise = noise.toDouble()
    if (this.power != power.toDouble()) this.power = power.toDouble()
    if (this.transitionSpeed != transitionSpeed.toDouble()) this.transitionSpeed = transitionSpeed.toDouble()
    if (this.frameLimit != frameLimit) this.frameLimit = frameLimit
}
