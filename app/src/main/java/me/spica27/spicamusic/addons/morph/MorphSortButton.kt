package me.spica27.spicamusic.addons.morph

import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.engine.GlassMenuAndroidView
import me.spica27.spicamusic.addons.player.LocalMochyPlayer
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

/** The Morph sort menu of the Music page. Built by addons/library/MusicSort.kt. */
class MorphSortSpec(
    val items: List<GlassMenuItemRecord>,
    val onSelect: (String) -> Unit,
)

/**
 * Hook for MusicPage: with a Morph menu ([spec]) it shows the glass sort button,
 * otherwise the original button ([fallback]).
 */
@Composable
fun MorphSortSlot(
    spec: MorphSortSpec?,
    active: Boolean,
    fallback: @Composable () -> Unit,
) {
    if (spec == null) {
        fallback()
        return
    }
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    MorphGlassButton(
        items = spec.items,
        tint = tint.toArgb(),
        label = stringResource(R.string.music_sort_cd),
        onSelect = spec.onSelect,
        hidden = isMorphSortCovered(),
    )
}

/**
 * The top bar's sort button. [button] (the original Liquid button) animates the tab change;
 * once that has finished, the pure Morph button takes its place. [button] stays composed but
 * is not drawn then, so it can animate again when you leave the Music tab.
 */
@Composable
internal fun TopMorphSortSlot(
    spec: MorphSortSpec?,
    size: Dp,
    iconSize: Dp,
    animationMillis: Int,
    button: @Composable () -> Unit,
) {
    var settled by remember { mutableStateOf(false) }
    var swapped by remember { mutableStateOf(false) }
    val wanted = spec != null
    LaunchedEffect(wanted) {
        settled = false
        if (wanted) {
            delay(maxOf(animationMillis, MinSwapDelay).toLong())
            settled = true
        }
    }
    // While the player or another screen covers the page, the original button is shown.
    val covered = isMorphSortCovered()
    val showMorph = wanted && settled && !covered
    LaunchedEffect(showMorph) {
        swapped = false
        if (showMorph) {
            // The Morph glass needs a moment to draw before the button below goes away.
            repeat(2) { withFrameNanos { } }
            swapped = true
        }
    }
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.alpha(if (showMorph && swapped) 0f else 1f)) { button() }
        if (spec != null && settled) {
            MorphGlassButton(
                items = spec.items,
                tint = MaterialTheme.colorScheme.onSurface.toArgb(),
                label = stringResource(R.string.music_sort_cd),
                onSelect = spec.onSelect,
                buttonSize = size,
                iconPadding = (size - iconSize) / 2f,
                hidden = !showMorph,
            )
        }
    }
}

private const val MinSwapDelay = 300

/**
 * Morph glass is drawn above the whole window, so the sort button has to hide itself while
 * the player or another screen covers the Music page.
 */
@Composable
private fun isMorphSortCovered(): Boolean =
    LocalMochyPlayer.current?.visible == true || LocalBackStack.current.lastOrNull() !is HomeRoute

/** The glass trigger button with the Morph menu. Used by the Music sort button and the demo button. */
@Composable
fun MorphGlassButton(
    items: List<GlassMenuItemRecord>,
    tint: Int,
    label: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 48.dp,
    buttonWidth: Dp? = null,
    @DrawableRes iconRes: Int = R.drawable.ic_morph_sort,
    iconPadding: Dp = 14.dp,
    glass: Boolean? = null,
    onClick: (() -> Unit)? = null,
    hidden: Boolean = false,
) {
    val store = rememberMorphSettingsStore()
    val click = rememberUpdatedState(onClick)
    val s by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())
    val select = rememberUpdatedState(onSelect)
    // Kyant glass look (Liquid glass v2 values). Only read when the Kyant style is on.
    val kyantOn = s.glassStyle == MorphGlassKyant
    val kyantValues = if (kyantOn) rememberGlassValues(MorphKyantOpts) else null
    val kyantHighlight = if (kyantOn) rememberGlassHighlightStyle() else MorphGlassDefault
    val kyant = remember(kyantValues, kyantHighlight) { kyantValues?.let { kyantRecordOf(it, kyantHighlight) } }
    val menuConfig = remember(s, kyant) { s.toMenuConfig(kyant) }
    val triggerConfig = remember(s, kyant) { s.toTriggerConfig(kyant) }
    val menuStyle = remember(s) { s.toMenuStyle() }

    AndroidView(
        modifier =
            modifier
                .size(buttonWidth ?: buttonSize, buttonSize)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                },
        factory = { ctx ->
            GlassMenuAndroidView(ctx).apply {
                val icon =
                    ImageView(ctx).apply {
                        setImageResource(iconRes)
                        tag = iconRes
                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                        val pad = (iconPadding.value * resources.displayMetrics.density).toInt()
                        setPadding(pad, pad, pad, pad)
                    }
                addView(icon)
                // The engine view does not lay out its children, so size the icon here.
                addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
                    val w = r - l
                    val h = b - t
                    icon.measure(
                        View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
                    )
                    icon.layout(0, 0, w, h)
                }
                setOnClickListener { click.value?.invoke() ?: open(null, null, null, null) }
                onItemSelect = { id, _, _ -> select.value(id) }
            }
        },
        update = { v ->
            v.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
            if (v.items !== items) v.items = items
            if (v.config !== menuConfig) v.config = menuConfig
            if (v.triggerConfig !== triggerConfig) v.triggerConfig = triggerConfig
            if (v.menuStyle !== menuStyle) v.menuStyle = menuStyle
            val wantGlass = glass ?: s.glass
            if (v.glass != wantGlass) v.glass = wantGlass
            v.cornerRadius = s.cornerRadius.takeIf { it >= 0f }
            if (v.colorScheme != s.colorScheme) v.colorScheme = s.colorScheme
            v.menuWidth = s.menuWidth.takeIf { it >= 0f }
            v.alignment = s.alignment
            (v.getChildAt(0) as? ImageView)?.let { icon ->
                if (icon.tag != iconRes) {
                    icon.setImageResource(iconRes)
                    icon.tag = iconRes
                }
                val pad = (iconPadding.value * icon.resources.displayMetrics.density).toInt()
                if (icon.paddingLeft != pad) icon.setPadding(pad, pad, pad, pad)
                icon.imageTintList = ColorStateList.valueOf(tint)
            }
        },
    )
}
