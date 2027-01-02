// SPDX-License-Identifier: AGPL-3.0-or-later
// Frame timing and cover fading ported from Coda's FluidBackgroundNativeView, modified in 2026.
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the background is showing right now. */
internal sealed interface ArtworkFlowStatus {
    data object NoImage : ArtworkFlowStatus

    data object OldAndroid : ArtworkFlowStatus

    data object Preparing : ArtworkFlowStatus

    data object Moving : ArtworkFlowStatus

    data object Still : ArtworkFlowStatus

    data class Failed(
        val message: String,
    ) : ArtworkFlowStatus
}

private const val MAX_SIDE_SAVING = 640
private const val FRAME_SLACK_NANOS = 2_000_000L
private const val FADE_FRAME_NANOS = 1_000_000_000L / 60
private const val CODA_MAX_SIDE = 960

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
    settings: ArtworkFlowSettings = ArtworkFlowSettings(),
    playing: Boolean = true,
    visible: Boolean = true,
    lyrics: ArtworkFlowLyricsFeed? = null,
    onStatus: (ArtworkFlowStatus) -> Unit = {},
) {
    if (cover != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val surface = if (settings.frost) modifier.artworkFlowFrost(settings.frostTexture, settings.frostSize) else modifier
        ShaderBackground(cover, colors, dark, surface, settings, playing, visible, lyrics, onStatus)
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

/** A softened cover, ready for the shader. */
private class SoftCover(
    val input: BitmapShader,
    val width: Float,
    val height: Float,
)

/** Everything that lives from one frame to the next. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FlowScene(
    var darkness: Float,
) {
    var shader: RuntimeShader? = null
    var current: SoftCover? = null
    var previous: SoftCover? = null
    var fadeStart = 0L
    val motion = ArtworkFlowMotion()
    val heardLevels = DoubleArray(6)
    val bands = FloatArray(6)

    fun show(
        next: SoftCover,
        fade: Boolean,
    ) {
        val target = shader ?: return
        previous = if (fade) current else null
        current = next
        fadeStart = System.nanoTime()
        val old = previous ?: next
        target.setInputShader("cover", next.input)
        target.setFloatUniform("coverSize", next.width, next.height)
        target.setInputShader("prevCover", old.input)
        target.setFloatUniform("prevSize", old.width, old.height)
    }

    fun blend(fadeSeconds: Float): Float {
        if (previous == null) return 1f
        val fadeNanos = fadeSeconds * 1_000_000_000f
        val t = if (fadeNanos <= 0f) 1f else ((System.nanoTime() - fadeStart) / fadeNanos).coerceIn(0f, 1f)
        if (t >= 1f) previous = null
        return t * t * (3 - 2 * t)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun ShaderBackground(
    cover: Bitmap,
    colors: ArtworkFlowColors,
    dark: Boolean,
    modifier: Modifier,
    settings: ArtworkFlowSettings,
    playing: Boolean,
    visible: Boolean,
    lyrics: ArtworkFlowLyricsFeed?,
    onStatus: (ArtworkFlowStatus) -> Unit,
) {
    val animationsOff = rememberAnimationsOff()
    val reduceMotion = animationsOff && settings.followReducedMotion
    val latestSpeed by rememberUpdatedState(settings.speed)
    val latestPlaying by rememberUpdatedState(playing)
    val latestSettings by rememberUpdatedState(settings)
    val latestLyrics by rememberUpdatedState(lyrics)
    val powerSave = rememberPowerSave()
    val highContrast = rememberHighContrast()
    val latestDark by rememberUpdatedState(dark)
    val latestReduceMotion by rememberUpdatedState(reduceMotion)

    val scene = remember { FlowScene(if (dark) 1f else 0f) }
    var ready by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var frame by remember { mutableIntStateOf(0) }

    LaunchedEffect(cover) {
        val result =
            withContext(Dispatchers.Default) {
                runCatching { (scene.shader ?: RuntimeShader(ARTWORK_FLOW_SHADER)) to softCover(cover) }
            }
        result
            .onSuccess { (shader, soft) ->
                scene.shader = shader
                scene.show(soft, fade = !latestReduceMotion)
                failure = null
                ready = true
                frame++
            }.onFailure {
                failure = it.message ?: it.javaClass.simpleName
                ready = false
            }
    }

    LaunchedEffect(reduceMotion, dark) {
        if (reduceMotion) {
            scene.motion.silence()
            scene.previous = null
            scene.darkness = if (dark) 1f else 0f
            frame++
        }
    }

    // About 30 frames a second, only while the screen is visible.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, reduceMotion, ready, settings.frameRate, settings.music, settings.reactTo, visible) {
        if (reduceMotion || !ready || !visible) return@LaunchedEffect
        // Frames are scheduled by due time, so rates like 25 or 45 average out on any screen.
        val interval = 1_000_000_000L / settings.frameRate
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Listens to the music only while this screen is drawing.
            val useAudio = settings.music && settings.reactTo != ArtworkFlowSettings.REACT_LYRICS
            (if (useAudio) ArtworkFlowSpectrum.open() else null).use { spectrum ->
                var last = 0L
                var due = 0L
                while (true) {
                    withFrameNanos { now ->
                        val target = if (latestDark) 1f else 0f
                        // Cover fades and light/dark changes run at 60 fps, then the chosen rate returns.
                        val changing = scene.previous != null || abs(target - scene.darkness) > 0.01f
                        val step = if (changing) min(interval, FADE_FRAME_NANOS) else interval
                        // A change must not wait for a slow frame that is already scheduled.
                        val next = if (changing) min(due, last + step) else due
                        if (last == 0L) {
                            last = now
                            due = now + interval
                        } else if (now >= next - FRAME_SLACK_NANOS) {
                            due = max(next + step, now)
                            val delta = min((now - last) / 1_000_000_000.0, 0.1)
                            last = now
                            scene.darkness += (target - scene.darkness) * (1 - exp(-delta / 0.25)).toFloat()
                            // Paused: the flow holds its place, and nothing is redrawn once fades are done.
                            val idle =
                                !latestPlaying && scene.previous == null && abs(target - scene.darkness) < 0.001f &&
                                    scene.motion.isAtRest
                            // While paused the music is ignored, so the spots settle instead of snapping off.
                            spectrum?.update()
                            val options = latestSettings
                            val feed = latestLyrics
                            feed?.update()
                            // Null when that reaction is off; paused songs are ignored too.
                            val heard = if (latestPlaying) spectrum else null
                            val sung = if (latestPlaying) feed else null
                            for (i in scene.heardLevels.indices) {
                                val level = max(heard?.levels?.get(i) ?: 0.0, sung?.levels?.get(i) ?: 0.0)
                                scene.heardLevels[i] = level * options.musicStrength
                            }
                            val bass = max(heard?.bass ?: 0.0, sung?.bass ?: 0.0)
                            val melody = max(heard?.melody ?: 0.0, sung?.melody ?: 0.0)
                            scene.motion.advance(
                                delta,
                                scene.heardLevels,
                                bassOnset = bass * options.musicStrength * options.kickStrength,
                                melodyOnset = melody * options.musicStrength * options.melodyStrength,
                                flowing = latestPlaying,
                                speed = latestSpeed.toDouble(),
                            )
                            if (!idle) frame++
                        }
                    }
                }
            }
        }
    }

    val status =
        when {
            failure != null -> ArtworkFlowStatus.Failed(failure.orEmpty())
            !ready -> ArtworkFlowStatus.Preparing
            reduceMotion -> ArtworkFlowStatus.Still
            else -> ArtworkFlowStatus.Moving
        }
    LaunchedEffect(status) { onStatus(status) }

    val shader = scene.shader
    if (!ready || shader == null) {
        GradientBackground(colors, dark, modifier)
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    val saving = powerSave && settings.batterySaver
    val limit = if (saving) min(settings.maxSide, MAX_SIDE_SAVING) else settings.maxSide
    Box(
        modifier
            // Like Coda (Normal): at most one pixel per dp, capped on the long side, then stretched.
            .layout { measurable, constraints ->
                val fullWidth = constraints.maxWidth
                val fullHeight = constraints.maxHeight
                // Up to 960 (Coda): at most one pixel per dp. Above that, move smoothly towards real pixels.
                val longPx = max(fullWidth, fullHeight).toFloat()
                val longDp = longPx / density
                var longSide = min(limit.toFloat(), longDp)
                if (limit > CODA_MAX_SIDE) {
                    val extra = (limit - CODA_MAX_SIDE).toFloat() / (ArtworkFlowSettings.MaxSideRange.last - CODA_MAX_SIDE)
                    val top = min(ArtworkFlowSettings.MaxSideRange.last.toFloat(), longPx)
                    longSide += (top - longSide).coerceAtLeast(0f) * extra
                }
                val fit = longSide / longPx
                val width = max(1, (fullWidth * fit).roundToInt())
                val height = max(1, (fullHeight * fit).roundToInt())
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(fullWidth, fullHeight) {
                    placeable.placeWithLayer(0, 0) {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = fullWidth.toFloat() / width
                        scaleY = fullHeight.toFloat() / height
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                }
            }.drawBehind {
                // Reading the frame number redraws this layer on every step.
                if (frame < 0) return@drawBehind
                val motion = scene.motion
                for (i in scene.bands.indices) scene.bands[i] = motion.bands[i].toFloat()
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("time", motion.time.toFloat())
                shader.setFloatUniform("darkness", scene.darkness)
                shader.setFloatUniform("blend", scene.blend(settings.fadeSeconds))
                val contrastOn =
                    when (settings.contrast) {
                        ArtworkFlowSettings.ON -> true
                        ArtworkFlowSettings.OFF -> false
                        else -> highContrast
                    }
                shader.setFloatUniform("contrast", if (contrastOn) 1f else 0f)
                shader.setFloatUniform("warp", settings.warp)
                shader.setFloatUniform("saturation", settings.saturation)
                shader.setFloatUniform("brightness", settings.brightness)
                shader.setFloatUniform("floatingCover", settings.floatingCover)
                shader.setFloatUniform("energy", motion.energy.toFloat())
                shader.setFloatUniform("pulse", motion.pulse.toFloat())
                shader.setFloatUniform("melodyPulse", motion.melodyPulse.toFloat())
                shader.setFloatUniform("melody", motion.melody.toFloat())
                shader.setFloatUniform("detail", motion.detail.toFloat())
                shader.setFloatUniform("band", scene.bands)
                drawRect(brush)
            },
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun softCover(cover: Bitmap): SoftCover {
    val soft = softenCover(cover)
    val input = BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    input.filterMode = BitmapShader.FILTER_MODE_LINEAR
    return SoftCover(input, soft.width.toFloat(), soft.height.toFloat())
}
