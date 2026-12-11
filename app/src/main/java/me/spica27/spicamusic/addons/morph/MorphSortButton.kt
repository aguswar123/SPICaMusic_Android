package me.spica27.spicamusic.addons.morph

import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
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
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(MorphAddon) }
    val on by flow.collectAsStateWithLifecycle(initialValue = false)
    if (on) MorphSortButton(spec, active) else fallback()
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
) {
    val store = rememberMorphSettingsStore()
    val s by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())
    val select = rememberUpdatedState(onSelect)
    val menuConfig = remember(s) { s.toMenuConfig() }
    val triggerConfig = remember(s) { s.toTriggerConfig() }

    AndroidView(
        modifier =
            modifier
                .size(48.dp)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                },
        factory = { ctx ->
            GlassMenuAndroidView(ctx).apply {
                val icon =
                    ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_morph_sort)
                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                        val pad = (14 * resources.displayMetrics.density).toInt()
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
                setOnClickListener { open(null, null, null, null) }
                onItemSelect = { id, _, _ -> select.value(id) }
            }
        },
        update = { v ->
            if (v.items !== items) v.items = items
            if (v.config !== menuConfig) v.config = menuConfig
            if (v.triggerConfig !== triggerConfig) v.triggerConfig = triggerConfig
            if (v.glass != s.glass) v.glass = s.glass
            v.cornerRadius = s.cornerRadius.takeIf { it >= 0f }
            if (v.colorScheme != s.colorScheme) v.colorScheme = s.colorScheme
            v.menuWidth = s.menuWidth.takeIf { it >= 0f }
            v.fontFamily = if (s.fontFamily == "system") "sans-serif" else null
            v.alignment = s.alignment
            (v.getChildAt(0) as? ImageView)?.imageTintList = ColorStateList.valueOf(tint)
        },
    )
}
