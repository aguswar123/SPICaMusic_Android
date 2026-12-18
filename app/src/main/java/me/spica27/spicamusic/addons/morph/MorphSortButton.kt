package me.spica27.spicamusic.addons.morph

import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import android.os.Build
import android.graphics.Shader
import android.graphics.RenderEffect
import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.engine.GlassMenuAndroidView
import me.spica27.spicamusic.addons.player.LocalMochyPlayer
import me.spica27.spicamusic.addons.topbar.AnimFade
import me.spica27.spicamusic.addons.topbar.AnimPop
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

/** How the icon of a Morph button changes: the top bar's animation style, time and direction. */
class IconSwap(
    val style: String,
    val millis: Int,
    val direction: Int,
)

/**
 * The top bar's left button as one Morph button for every tab. It is never replaced; only its
 * icon animates. With a [spec] (Music tab) a tap opens the sort menu, otherwise [onClick] runs.
 */
@Composable
internal fun TopMorphLeftButton(
    spec: MorphSortSpec?,
    @DrawableRes iconRes: Int,
    label: String,
    size: Dp,
    iconSize: Dp,
    swap: IconSwap,
    onClick: () -> Unit,
) {
    MorphGlassButton(
        items = spec?.items ?: emptyList(),
        tint = MaterialTheme.colorScheme.onSurface.toArgb(),
        label = label,
        onSelect = spec?.onSelect ?: {},
        buttonSize = size,
        iconRes = iconRes,
        iconPadding = (size - iconSize) / 2f,
        onClick = if (spec == null) onClick else null,
        hidden = isMorphSortCovered(),
        iconSwap = swap,
    )
}

/** Changes the icon: the old one leaves, then the new one arrives. */
private fun ImageView.swapIcon(
    @DrawableRes res: Int,
    swap: IconSwap?,
) {
    if (tag == res) return
    tag = res
    animate().cancel()
    animate().setUpdateListener(null)
    setSwapBlur(0f)
    if (swap == null) {
        setImageResource(res)
        return
    }
    val half = swap.millis / 2L
    val shift = if (swap.style == AnimFade || swap.style == AnimPop) 0f else width * 0.45f * swap.direction
    val scale = if (swap.style == AnimPop) 0.4f else 1f
    // Pop also blurs the icon, like the other top bar buttons.
    val blur = if (swap.style == AnimPop) 10f * resources.displayMetrics.density else 0f
    animate()
        .setUpdateListener { setSwapBlur(blur * it.animatedFraction) }
        .alpha(0f)
        .translationX(-shift)
        .scaleX(scale)
        .scaleY(scale)
        .setDuration(half)
        .withEndAction {
            setImageResource(res)
            translationX = shift
            animate()
                .setUpdateListener { setSwapBlur(blur * (1f - it.animatedFraction)) }
                .alpha(1f)
                .translationX(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(half)
                .start()
        }.start()
}

/** Blur needs Android 12; older versions keep the animation without it. */
private fun ImageView.setSwapBlur(radius: Float) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    setRenderEffect(if (radius > 0.5f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL) else null)
}

/**
 * Morph glass is drawn above the whole window, so the sort button has to hide itself while
 * the player or another screen covers the Music page.
 */
@Composable
private fun isMorphSortCovered(): Boolean {
    val player = LocalMochyPlayer.current
    val density = LocalDensity.current
    // Where the button ends. The player only hides it once its top edge has reached the button,
    // so the button no longer vanishes while the player is still small.
    val buttonBottom = WindowInsets.statusBars.getTop(density) + with(density) { LocalTopBarHost.current.contentTop.toPx() }
    val coveredByPlayer by remember(player, buttonBottom) {
        derivedStateOf { player != null && player.sheetTop <= buttonBottom }
    }
    return coveredByPlayer || LocalBackStack.current.lastOrNull() !is HomeRoute
}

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
    iconSwap: IconSwap? = null,
) {
    val store = rememberMorphSettingsStore()
    val click = rememberUpdatedState(onClick)
    val s by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())
    val select = rememberUpdatedState(onSelect)
    val pause = rememberPauseCapture()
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
            v.pauseWhileAnimating = pause
            (v.getChildAt(0) as? ImageView)?.let { icon ->
                icon.swapIcon(iconRes, iconSwap)
                val pad = (iconPadding.value * icon.resources.displayMetrics.density).toInt()
                if (icon.paddingLeft != pad) icon.setPadding(pad, pad, pad, pad)
                icon.imageTintList = ColorStateList.valueOf(tint)
            }
        },
    )
}
