package me.spica27.spicamusic.addons.morph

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
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.engine.GlassMenuAndroidView
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.ui.dialog.SortMenuOption

/** What the Music page sort menu offers, so the Morph button can show the same options. */
class MorphSortSpec(
    val options: List<SortMenuOption>,
    val selectedId: String,
    val onSelect: (String) -> Unit,
)

/**
 * Hook for MusicPage: when the Morph add-on is active it shows the glass sort button,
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
    // Unbound for now: always the original button. MorphSortButton below is kept for later.
    fallback()
}

private fun iconFor(id: String): String? =
    when {
        id.startsWith("title") || id.startsWith("name") -> "sort"
        id.startsWith("duration") -> "clock"
        id.startsWith("count") -> "list"
        else -> null
    }

@Composable
private fun MorphSortButton(
    spec: MorphSortSpec,
    active: Boolean,
) {
    val select = rememberUpdatedState(spec.onSelect)
    val titles = spec.options.map { stringResource(it.labelRes) }
    val items =
        remember(spec.options, spec.selectedId, titles) {
            spec.options.mapIndexed { i, o ->
                GlassMenuItemRecord(id = o.id, title = titles[i], icon = iconFor(o.id), checked = o.id == spec.selectedId)
            }
        }
    val tint = (if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant).toArgb()
    MorphGlassButton(
        items = items,
        tint = tint,
        label = stringResource(R.string.music_sort_cd),
        onSelect = { select.value(it) },
    )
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
    /** Raise this number to open the menu from code (for example on long press). */
    openSignal: Int = 0,
) {
    val store = rememberMorphSettingsStore()
    val lastOpenSignal = remember { intArrayOf(openSignal) }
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
            if (v.items !== items) v.items = items
            if (v.config !== menuConfig) v.config = menuConfig
            if (v.triggerConfig !== triggerConfig) v.triggerConfig = triggerConfig
            if (v.menuStyle !== menuStyle) v.menuStyle = menuStyle
            val wantGlass = glass ?: s.glass
            if (v.glass != wantGlass) v.glass = wantGlass
            if (openSignal != lastOpenSignal[0]) {
                lastOpenSignal[0] = openSignal
                v.open(null, null, null, null)
            }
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
