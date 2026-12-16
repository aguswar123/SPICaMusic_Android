package me.spica27.spicamusic.addons.morph

import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

/** The Morph sort menu of the Music page. Built by addons/library/MusicSort.kt. */
class MorphSortSpec(
    val items: List<GlassMenuItemRecord>,
    val onSelect: (String) -> Unit,
)

/**
 * Hook for the sort buttons (toolbar and top bar). The original button ([button]) is always what
 * you see, so it looks the same and stays under the player. With a Morph menu ([spec]) it gets
 * an `openMorph` action; an invisible Morph view behind it is where the menu grows from.
 */
@Composable
fun MorphSortSlot(
    spec: MorphSortSpec?,
    button: @Composable (openMorph: (() -> Unit)?) -> Unit,
) {
    var view by remember { mutableStateOf<GlassMenuAndroidView?>(null) }
    var open by remember { mutableStateOf(false) }
    Box(contentAlignment = Alignment.Center) {
        if (spec != null) {
            MorphGlassButton(
                items = spec.items,
                tint = MaterialTheme.colorScheme.onSurface.toArgb(),
                label = "",
                onSelect = spec.onSelect,
                modifier = Modifier.matchParentSize(),
                restVisible = false,
                onView = { view = it },
                onOpenChanged = { open = it },
            )
        }
        // Hidden while the menu is open, so it does not show behind the glass.
        Box(Modifier.alpha(if (spec != null && open) 0f else 1f)) {
            button(if (spec != null) ({ view?.open(null, null, null, null) }) else null)
        }
    }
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
    restVisible: Boolean = true,
    onView: ((GlassMenuAndroidView) -> Unit)? = null,
    onOpenChanged: ((Boolean) -> Unit)? = null,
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
                this.restVisible = restVisible
                onView?.invoke(this)
                // Shown again only when the closing animation is over.
                onMenuOpenChange = { isOpen -> if (isOpen) onOpenChanged?.invoke(true) }
                onMenuClosed = { onOpenChanged?.invoke(false) }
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
