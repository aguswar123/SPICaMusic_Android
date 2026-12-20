package me.spica27.spicamusic.addons.lgui.ios27

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.R
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Four-way listening mode selector (design reference: the LiquidGlassUI project).
 * It owns no headset service and no preference: the caller keeps the state.
 */

internal enum class ListeningMode(
    @StringRes val label: Int,
) {
    Off(R.string.lgui_lm_off),
    Transparency(R.string.lgui_lm_transparency),
    Adaptive(R.string.lgui_lm_adaptive),
    NoiseCancellation(R.string.lgui_lm_noise),
}

@Immutable
private data class ListeningModeColors(
    val track: Color,
    val selection: Color,
    val content: Color,
    val heading: Color,
    val separator: Color,
    val press: Color,
)

private val LightColors =
    ListeningModeColors(
        track = Color(0xFFE3E3E8),
        selection = Color.White,
        content = Color.Black,
        heading = Color(0xFF626264),
        separator = Color(0xFFAAAAB0),
        press = Color.Black.copy(alpha = 0.08f),
    )

private val DarkColors =
    ListeningModeColors(
        track = Color(0xFF1C1C1E),
        selection = Color(0xFF4B4B50),
        content = Color.White,
        heading = Color(0xFF929295),
        separator = Color(0xFF4B4B50),
        press = Color.White.copy(alpha = 0.10f),
    )

private val BarHeight = 68.dp
private val SelectionInset = 4.dp
private val IconBox = 40.dp
private val MinTouch = 48.dp

/** No separator next to the selected cell. */
private fun showSeparator(
    boundary: Int,
    selected: ListeningMode,
): Boolean = boundary != selected.ordinal && boundary + 1 != selected.ordinal

private fun separatorFraction(
    boundary: Int,
    direction: LayoutDirection,
): Float {
    val fraction = (boundary + 1) / 4f
    return if (direction == LayoutDirection.Ltr) fraction else 1f - fraction
}

/** Colors follow the iOS 27 theme in use (light or dark). Put it on the page, not on a group. */
@Composable
internal fun ListeningModeSelector(
    selectedMode: ListeningMode,
    onModeSelected: (ListeningMode) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    enabled: Boolean = true,
) {
    val dark = LocalIos27Colors.current.isDark
    val colors = if (dark) DarkColors else LightColors
    val haptics = LocalHapticFeedback.current
    val direction = LocalLayoutDirection.current
    val rtl = direction == LayoutDirection.Rtl
    val position by animateFloatAsState(
        targetValue = selectedMode.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = 1f, stiffness = 500f),
        label = "lgui_listening_mode_selection",
    )
    val labelStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 18.sp)
    Column(modifier.alpha(if (enabled) 1f else 0.45f)) {
        if (title != null) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = 18.dp).semantics { heading() },
                color = colors.heading,
                style =
                    TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
            )
            Spacer(Modifier.height(16.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            val cellWidth = maxWidth / ListeningMode.entries.size
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .clip(CircleShape)
                    .background(colors.track),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    for (boundary in 0..2) {
                        if (showSeparator(boundary, selectedMode)) {
                            val x = size.width * separatorFraction(boundary, direction)
                            drawLine(
                                color = colors.separator,
                                start = Offset(x, 12.dp.toPx()),
                                end = Offset(x, size.height - 12.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    }
                }
            }
            val visualPosition = if (rtl) (ListeningMode.entries.size - 1) - position else position
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (cellWidth.toPx() * visualPosition + SelectionInset.toPx()).roundToInt(),
                            SelectionInset.roundToPx(),
                        )
                    }.width((cellWidth - SelectionInset * 2).coerceAtLeast(0.dp))
                    .height(BarHeight - SelectionInset * 2)
                    .background(colors.selection, CircleShape),
            )
            Row(Modifier.fillMaxWidth()) {
                ListeningMode.entries.forEach { mode ->
                    val label = stringResource(mode.label)
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val iconScale by animateFloatAsState(
                        targetValue = if (pressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 1f, stiffness = 700f),
                        label = "lgui_listening_mode_press",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .sizeIn(minWidth = MinTouch, minHeight = MinTouch)
                            .semantics { contentDescription = label }
                            .selectable(
                                selected = mode == selectedMode,
                                enabled = enabled,
                                role = Role.RadioButton,
                                interactionSource = interaction,
                                indication = null,
                                onClick = {
                                    if (mode != selectedMode) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onModeSelected(mode)
                                    }
                                },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(BarHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pressed) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(SelectionInset)
                                        .background(colors.press, CircleShape),
                                )
                            }
                            ListeningModeIcon(
                                mode = mode,
                                color = colors.content,
                                modifier =
                                    Modifier
                                        .size(IconBox)
                                        .clearAndSetSemantics { }
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = label,
                            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
                            color = colors.content,
                            style = labelStyle,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** Vector silhouettes drawn in a 40x40 box (no font glyphs or emoji). */
@Composable
internal fun ListeningModeIcon(
    mode: ListeningMode,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val factor = minOf(size.width, size.height) / 40f
        scale(factor, factor, pivot = Offset.Zero) {
            val adaptive = mode == ListeningMode.Adaptive
            val head = if (adaptive) Offset(16f, 17f) else Offset(20f, 15f)
            drawOval(color, head - Offset(6.4f, 7.2f), Size(12.8f, 14.4f))
            val bodyCenter = if (adaptive) 16f else 20f
            val body =
                Path().apply {
                    moveTo(bodyCenter - 13.5f, 37f)
                    cubicTo(bodyCenter - 14.8f, 31.5f, bodyCenter - 6.7f, 25f, bodyCenter, 25f)
                    cubicTo(bodyCenter + 6.7f, 25f, bodyCenter + 14.8f, 31.5f, bodyCenter + 13.5f, 37f)
                    cubicTo(bodyCenter + 13.3f, 38.4f, bodyCenter + 12.1f, 38.8f, bodyCenter + 10.5f, 38.8f)
                    lineTo(bodyCenter - 10.5f, 38.8f)
                    cubicTo(bodyCenter - 12.1f, 38.8f, bodyCenter - 13.3f, 38.4f, bodyCenter - 13.5f, 37f)
                    close()
                }
            drawPath(body, color)
            when (mode) {
                ListeningMode.Off, ListeningMode.NoiseCancellation -> {
                    val ring =
                        Path().apply {
                            moveTo(11.7f, 23.4f)
                            cubicTo(4.3f, 15.9f, 10.4f, 2.7f, 20f, 2.7f)
                            cubicTo(29.6f, 2.7f, 35.7f, 15.9f, 28.3f, 23.4f)
                        }
                    drawPath(ring, color, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
                }
                ListeningMode.Transparency -> {
                    repeat(11) { index ->
                        val angle = (145 + index * 25) * Math.PI / 180
                        drawCircle(
                            color,
                            1.9f,
                            Offset(20f + cos(angle).toFloat() * 12f, 15f + sin(angle).toFloat() * 13f),
                        )
                    }
                }
                ListeningMode.Adaptive -> {
                    fun sparkle(
                        x: Float,
                        y: Float,
                        radius: Float,
                    ) {
                        val k = radius * 0.2f
                        val path =
                            Path().apply {
                                moveTo(x, y - radius)
                                cubicTo(x + k, y - k, x + k, y - k, x + radius, y)
                                cubicTo(x + k, y + k, x + k, y + k, x, y + radius)
                                cubicTo(x - k, y + k, x - k, y + k, x - radius, y)
                                cubicTo(x - k, y - k, x - k, y - k, x, y - radius)
                                close()
                            }
                        drawPath(path, color)
                    }
                    sparkle(30f, 10f, 7f)
                    sparkle(24f, 3f, 3.5f)
                }
            }
        }
    }
}
