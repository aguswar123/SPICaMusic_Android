package me.spica27.spicamusic.addons.materialglass

import android.graphics.RectF
import android.os.Build
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.materialglass.morph.GlassMorphTuning
import me.spica27.spicamusic.addons.materialglass.morph.GlassMotion
import me.spica27.spicamusic.addons.materialglass.morph.MorphSurface

private val ButtonSide = 56.dp
private val WindowWidth = 250.dp
private val WindowHeight = 530.dp
private val WindowRadius = 34.dp
private val RowHeight = 42.dp
private val HeadingHeight = 30.dp
private val SeparatorBlock = 21.dp

// Space around the glass node: the window kicks downward while it opens.
private val Near = 40.dp
private val Far = 96.dp

// Half the side of the square the window grows from on a touch.
private val PressRadius = 22.dp

private enum class Trigger(val label: Int) {
    Button(R.string.window_menu_type_button),
    Icon(R.string.window_menu_type_icon),
    Touch(R.string.window_menu_type_touch),
}

// The original portal effect: cuts the rows to the glass and bends them at its rim.
private const val PortalShader = """
uniform shader content;
uniform float height;
uniform float amount;
""" + FieldSampling + """
half4 main(float2 coord) {
    float3 field = fieldAt(coord);
    float inside = -field.x;
    float aa = max(abs(field.y) + abs(field.z), 0.0001);
    float coverage = inside < -5.0 ? 0.0 : clamp(inside / aa + 0.5, 0.0, 1.0);
    if (coverage < 0.0039) return half4(0.0);
    float t = clamp(inside / max(height, 0.0001), 0.0, 1.0);
    float profile = sqrt(max(1.0 - (1.0 - t) * (1.0 - t), 0.0));
    float innerAA = clamp((height - inside) / aa + 0.5, 0.0, 1.0);
    return content.eval(coord + amount * field.yz * (1.0 - profile) * innerAA) * half(coverage);
}
"""

/** The three ways the original menu opens. The rows are still placeholders. */
@Composable
fun WindowMenuScreen() {
    val backdrop = rememberLayerBackdrop()
    DemoStage(backdrop) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Text(
                stringResource(R.string.material_glass_needs_13),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
            return@DemoStage
        }

        WindowMenu(backdrop)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun BoxScope.WindowMenu(backdrop: LayerBackdrop) {
        val density = LocalDensity.current
        var trigger by rememberSaveable { mutableStateOf(Trigger.Button) }
        var open by remember { mutableStateOf(false) }
        var frameCount by remember { mutableIntStateOf(0) }
        val hasSource = trigger != Trigger.Icon
        val sourceWidth = if (trigger == Trigger.Touch) WindowWidth else ButtonSide
        val surface = remember(density, trigger) { MorphSurface(density.density) }
        val motion = remember(density, trigger) { GlassMotion() }

        // Places the menu. [pressX] is where the finger is, from the trigger's left edge.
        fun prepare(pressX: Float?) = with(density) {
            val near = Near.toPx()
            val source = RectF(near, near, near + sourceWidth.toPx(), near + ButtonSide.toPx())
            val window = RectF(near, near, near + WindowWidth.toPx(), near + WindowHeight.toPx())
            val through = if (pressX == null) {
                source
            } else {
                val half = minOf(source.height() / 2f, PressRadius.toPx())
                val x = (near + pressX).coerceIn(source.left + half, source.right - half)
                RectF(x - half, source.centerY() - half, x + half, source.centerY() + half)
            }
            motion.initialize(
                source, window, WindowRadius.toPx(), this.density, through,
                pressX != null, GlassMorphTuning(null, null),
            )
            surface.update(motion.frame, hasSource)
            frameCount++
        }
        DisposableEffect(motion) {
            prepare(null)
            onDispose {}
        }

        LaunchedEffect(open, motion) {
            if (open == motion.expanded) return@LaunchedEffect
            motion.retarget(open)
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(1f / 30f)
                last = now
                val settled = motion.advanceBy(seconds)
                surface.update(motion.frame, hasSource)
                frameCount++
                if (settled) break
            }
        }
        BackHandler(enabled = open) { open = false }

        if (open) {
            Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { open = false })
        }
        val portal = remember { android.graphics.RuntimeShader(PortalShader) }
        val tint = MaterialTheme.colorScheme.onSurface
        Box(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 72.dp)
                .offset(16.dp - Near, -Near)
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(Near + WindowWidth + Far, Near + WindowHeight + Far)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Without a source there is no glass at rest: it fades in with the window.
                    .graphicsLayer {
                        frameCount
                        alpha = if (hasSource) 1f else motion.frame.contentProgress
                    }
                    .fieldGlass(backdrop, surface, motion.frame),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        frameCount
                        val frame = motion.frame
                        alpha = frame.rowsOpacity
                        compositingStrategy = CompositingStrategy.Offscreen
                        surface.texture.bind(portal)
                        portal.setFloatUniform("height", maxOf(frame.lensHeight, 0.001f))
                        portal.setFloatUniform("amount", frame.lensAmount)
                        val cut = RenderEffect.createRuntimeShaderEffect(portal, "content")
                        val blur = frame.contentBlur + frame.portalBlur
                        val effect = if (blur > 0.5f) {
                            RenderEffect.createChainEffect(
                                cut, RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.DECAL),
                            )
                        } else {
                            cut
                        }
                        renderEffect = effect.asComposeRenderEffect()
                    },
            ) {
                Column(
                    Modifier
                        .offset(Near, Near)
                        .size(WindowWidth, WindowHeight)
                        .graphicsLayer {
                            frameCount
                            scaleX = motion.frame.contentZoom
                            scaleY = motion.frame.contentZoom
                        }
                        .padding(horizontal = 28.dp, vertical = 10.dp),
                ) {
                    val groups = listOf(
                        R.string.window_menu_sort to R.array.window_menu_sort_rows,
                        R.string.window_menu_sort_by to R.array.window_menu_sort_by_rows,
                        R.string.window_menu_grid to R.array.window_menu_grid_rows,
                    )
                    groups.forEachIndexed { index, (heading, rows) ->
                        if (index > 0) Box(Modifier.height(SeparatorBlock))
                        Box(Modifier.height(HeadingHeight), contentAlignment = Alignment.CenterStart) {
                            Text(stringResource(heading), color = tint, fontWeight = FontWeight.Bold)
                        }
                        stringArrayResource(rows).forEach { row ->
                            Box(
                                Modifier
                                    .width(WindowWidth)
                                    .height(RowHeight)
                                    .clickable(enabled = open, interactionSource = null, indication = null) {
                                        open = false
                                    },
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(row, color = tint)
                            }
                        }
                    }
                }
            }
            Box(
                Modifier
                    .offset(Near, Near)
                    .size(sourceWidth, ButtonSide)
                    .graphicsLayer {
                        frameCount
                        alpha = motion.frame.sourceOpacity
                        val blur = motion.frame.sourceBlur
                        renderEffect = if (blur > 0.5f) {
                            RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.DECAL).asComposeRenderEffect()
                        } else {
                            null
                        }
                    }
                    .clip(CircleShape)
                    .then(
                        // Open, the trigger is gone and its spot belongs to the window.
                        if (open) {
                            Modifier
                        } else {
                            Modifier.pointerInput(motion) {
                                detectTapGestures { at ->
                                    // A tap while still closing just turns the motion around.
                                    val resting = motion.frame.contentProgress < 0.02f
                                    if (trigger == Trigger.Touch && resting) prepare(at.x)
                                    open = true
                                }
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (trigger == Trigger.Touch) {
                    Text(stringResource(R.string.window_menu_touch_hint), color = tint)
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(R.string.window_menu_title),
                        tint = tint,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Trigger.entries.forEach { kind ->
                val selected = kind == trigger
                Text(
                    stringResource(kind.label),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else tint,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        )
                        .clickable {
                            open = false
                            trigger = kind
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
}
