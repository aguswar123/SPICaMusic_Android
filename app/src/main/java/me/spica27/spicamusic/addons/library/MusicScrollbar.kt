package me.spica27.spicamusic.addons.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive

private val ThumbWidth = 3.dp
private val ThumbEdgeGap = 3.dp
private val ThumbMinLength = 32.dp
private const val ShowMillis = 120
private const val HideDelayMillis = 700L
private const val HideMillis = 350

/**
 * A bare scrollbar on the right edge of a lazy grid: a thin thumb that shows while the list
 * scrolls and fades out afterwards. It cannot be dragged. Only drawn when Main screen UI is
 * on, otherwise the grid stays as it was. [topInset] / [bottomInset] keep the thumb inside the
 * part of the list that is not covered by bars.
 *
 * The scroll position is read only while drawing, so scrolling does not recompose the page.
 */
@Composable
internal fun Modifier.addonScrollbar(
    state: LazyGridState,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
): Modifier {
    val active = rememberMainScreenUiActive() == true
    val alpha = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.onSurface
    LaunchedEffect(state, active) {
        if (!active) return@LaunchedEffect
        snapshotFlow { state.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) {
                alpha.animateTo(1f, tween(ShowMillis))
            } else {
                delay(HideDelayMillis)
                alpha.animateTo(0f, tween(HideMillis))
            }
        }
    }
    if (!active) return this
    return this.drawWithContent {
        drawContent()
        val a = alpha.value
        if (a <= 0f) return@drawWithContent
        val info = state.layoutInfo
        val total = info.totalItemsCount
        val visible = info.visibleItemsInfo
        if (total <= 0 || visible.isEmpty() || visible.size >= total) return@drawWithContent
        val first = visible.first()
        val firstHeight = first.size.height
        val partial = if (firstHeight > 0) (state.firstVisibleItemScrollOffset.toFloat() / firstHeight).coerceIn(0f, 1f) else 0f

        val top = topInset.toPx()
        val track = size.height - top - bottomInset.toPx()
        if (track <= 0f) return@drawWithContent
        val minLength = ThumbMinLength.toPx()
        val length = (track * visible.size / total).coerceIn(minLength, track)
        val position = (state.firstVisibleItemIndex + partial) / (total - visible.size).coerceAtLeast(1)
        val offset = top + (track - length) * position.coerceIn(0f, 1f)
        val width = ThumbWidth.toPx()
        drawRoundRect(
            color = color.copy(alpha = 0.45f * a),
            topLeft = Offset(size.width - width - ThumbEdgeGap.toPx(), offset),
            size = Size(width, length),
            cornerRadius = CornerRadius(width / 2f),
        )
    }
}
