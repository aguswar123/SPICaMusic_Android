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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import me.spica27.spicamusic.addons.liquidglass.utils.InteractiveHighlight
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassGroup
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.LocalGlassBackdrop
import me.spica27.spicamusic.addons.morph.liquid.LiquidSkin
import me.spica27.spicamusic.addons.morph.liquid.LocalLiquidMorphHost
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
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
 * Only for buttons whose resting glass is still drawn by the window overlay (no Compose glass:
 * no backdrop, Liquid glass v2 off, glass off). That glass is above the whole window, so such a
 * button has to hide itself while the player or another screen covers the Music page.
 * Buttons with Compose glass ignore this and are covered like any other layer.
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

private val MorphButtonOpts: List<GlassOpt> = GlassOpt.entries.filter { it.group == GlassGroup.ButtonGroup }

/**
 * The glass trigger button with the Morph menu. Used by the Music sort button, the top bar button
 * and the demo button.
 *
 * With a glass backdrop (the bars) the resting button is a normal Compose layer drawn like the
 * Liquid buttons, so the player, pages and bars cover it. The Android view on top of it is only
 * the anchor: it takes the touch and the menu morphs out of it, above the window, while it is open.
 */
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
    val scope = rememberCoroutineScope()
    // True from the tap until the menu is closed: the Compose button is hidden then.
    val menuOpen = remember { mutableStateOf(false) }
    // The resting glass is drawn by Compose when a glass backdrop is there (Liquid glass v2 on).
    val backdrop = LocalGlassBackdrop.current
    val liquidOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    val wantGlass = glass ?: s.glass
    val morphHost = LocalLiquidMorphHost.current
    val inCompose = wantGlass && liquidOn && backdrop != null && morphHost != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val skinColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val skinRadius = s.cornerRadius
    val skinShape: () -> Shape = remember(skinRadius) { { if (skinRadius >= 0f) RoundedCornerShape(skinRadius.dp) else Capsule() } }
    // Kyant glass look (Liquid glass v2 values). The Compose button always has it, so the morph starts from the same glass.
    val kyantOn = s.glassStyle == MorphGlassKyant || inCompose
    val kyantValues = if (kyantOn) rememberGlassValues(MorphKyantOpts) else null
    val kyantHighlight = if (kyantOn) rememberGlassHighlightStyle() else MorphGlassDefault
    val kyant = remember(kyantValues, kyantHighlight) { kyantValues?.let { kyantRecordOf(it, kyantHighlight) } }
    val menuConfig = remember(s, kyant) { s.toMenuConfig(kyant) }
    val triggerConfig = remember(s, kyant) { s.toTriggerConfig(kyant) }
    val menuStyle = remember(s) { s.toMenuStyle() }

    val anchor: @Composable (Modifier) -> Unit = { anchorModifier ->
        AndroidView(
            modifier = anchorModifier,
            factory = { ctx ->
                GlassMenuAndroidView(ctx).apply {
                    val view = this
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
                    onMenuOpenChange = { open ->
                        if (open) {
                            menuOpen.value = true
                            // The overlay captured the screen while the resting button was still there.
                            // Capture again once Compose has hidden it.
                            scope.launch {
                                withFrameNanos { }
                                withFrameNanos { }
                                view.refreshBackdrop()
                            }
                        }
                        // On close nothing changes here: the resting button comes back only when the
                        // closing menu has reached it, so there are never two buttons at once.
                    }
                    onNearlyClosed = { menuOpen.value = false }
                    onSessionEnd = { menuOpen.value = false }
                }
            },
            update = { v ->
                v.restingInCompose = inCompose
                v.liquidHost = if (inCompose) morphHost else null
                v.liquidSkin = if (inCompose && backdrop != null) LiquidSkin(backdrop, skinShape, skinColor) else null
                v.visibility = if (hidden && !inCompose) View.INVISIBLE else View.VISIBLE
                if (v.items !== items) v.items = items
                if (v.config !== menuConfig) v.config = menuConfig
                if (v.triggerConfig !== triggerConfig) v.triggerConfig = triggerConfig
                if (v.menuStyle !== menuStyle) v.menuStyle = menuStyle
                if (v.glass != wantGlass) v.glass = wantGlass
                v.cornerRadius = s.cornerRadius.takeIf { it >= 0f }
                if (v.colorScheme != s.colorScheme) v.colorScheme = s.colorScheme
                v.menuWidth = s.menuWidth.takeIf { it >= 0f }
                v.alignment = s.alignment
                v.pauseWhileAnimating = pause
                (v.getChildAt(0) as? ImageView)?.let { icon ->
                    if (inCompose) {
                        // Compose draws and animates the resting icon. This one only follows the
                        // current icon for the menu morph.
                        if (icon.alpha != 1f || icon.scaleX != 1f || icon.translationX != 0f) {
                            icon.animate().cancel()
                            icon.setSwapBlur(0f)
                            icon.alpha = 1f
                            icon.scaleX = 1f
                            icon.scaleY = 1f
                            icon.translationX = 0f
                        }
                        if (icon.tag != iconRes) {
                            icon.tag = iconRes
                            icon.setImageResource(iconRes)
                        }
                    } else {
                        icon.swapIcon(iconRes, iconSwap)
                    }
                    val pad = (iconPadding.value * icon.resources.displayMetrics.density).toInt()
                    if (icon.paddingLeft != pad) icon.setPadding(pad, pad, pad, pad)
                    icon.imageTintList = ColorStateList.valueOf(tint)
                }
            },
        )
    }

    val outer =
        modifier
            .size(buttonWidth ?: buttonSize, buttonSize)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
    if (inCompose && backdrop != null) {
        // Hidden while the menu is open (the overlay draws the glass then), back as soon as it has closed.
        val menuIsOpen = menuOpen.value
        MorphGlassSurface(
            backdrop = backdrop,
            shape = skinShape,
            surfaceColor = skinColor,
            pressEffect = !menuIsOpen,
            modifier = outer.graphicsLayer { alpha = if (menuIsOpen) 0f else 1f },
        ) {
            MorphTriggerIcon(
                iconRes = iconRes,
                tint = tint,
                iconSize = (buttonSize - iconPadding * 2f).coerceAtLeast(0.dp),
                travel = buttonWidth ?: buttonSize,
                swap = iconSwap,
            )
            anchor(Modifier.fillMaxSize())
        }
    } else {
        anchor(outer)
    }
}

/**
 * The glass of a Liquid glass button (same look and press effect as LiquidButton) without its
 * click handling: the Morph anchor on top takes the touch.
 */
@Composable
internal fun MorphGlassSurface(
    backdrop: Backdrop,
    shape: () -> Shape,
    surfaceColor: Color,
    pressEffect: Boolean,
    modifier: Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val animationScope = rememberCoroutineScope()
    val look = rememberGlassLook()
    val options = rememberGlassValues(MorphButtonOpts)
    // While the menu is open the button is hidden: its press animation must not keep the window
    // redrawing (and the menu glass re-capturing) behind the menu.
    val interactive = pressEffect && (options[GlassOpt.ButtonInteractive] ?: GlassOpt.ButtonInteractive.default) >= 0.5f
    val pressGrow = options[GlassOpt.ButtonPressGrow] ?: GlassOpt.ButtonPressGrow.default
    val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope = animationScope) }

    Box(
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = shape,
                effects = { look.applyEffects(this) },
                highlight = { look.highlight() },
                shadow = { look.shadow() },
                innerShadow = { look.innerShadow() },
                layerBlock =
                    if (interactive) {
                        {
                            val width = size.width
                            val height = size.height

                            val progress = interactiveHighlight.pressProgress
                            val scale = lerp(1f, 1f + pressGrow.dp.toPx() / size.height, progress)

                            val maxOffset = size.minDimension
                            val initialDerivative = 0.05f
                            val offset = interactiveHighlight.offset
                            translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                            translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                            val maxDragScale = pressGrow.dp.toPx() / size.height
                            val offsetAngle = atan2(offset.y, offset.x)
                            scaleX =
                                scale +
                                    maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                                    (width / height).fastCoerceAtMost(1f)
                            scaleY =
                                scale +
                                    maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                                    (height / width).fastCoerceAtMost(1f)
                        }
                    } else {
                        null
                    },
                onDrawSurface = {
                    if (look.surfaceAlpha > 0f) {
                        drawRect(surfaceColor.copy(alpha = surfaceColor.alpha * look.surfaceAlpha))
                    }
                },
            ).then(if (interactive) Modifier.then(interactiveHighlight.modifier).then(interactiveHighlight.gestureModifier) else Modifier),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * The icon of the Compose button. A new icon swaps like the top bar's other buttons: the old one
 * leaves, then the new one arrives (Pop also scales and blurs it).
 */
@Composable
private fun MorphTriggerIcon(
    @DrawableRes iconRes: Int,
    tint: Int,
    iconSize: Dp,
    travel: Dp,
    swap: IconSwap?,
) {
    val swapNow by rememberUpdatedState(swap)
    var shown by remember { mutableIntStateOf(iconRes) }
    // -1 = old icon gone, 0 = at rest, +1 = new icon about to arrive.
    val phase = remember { Animatable(0f) }
    LaunchedEffect(iconRes) {
        val s = swapNow
        val half = ((s?.millis ?: 0) / 2).coerceAtLeast(1)
        if (iconRes == shown) {
            if (phase.value != 0f) phase.animateTo(0f, tween(half, easing = EaseInOut))
            return@LaunchedEffect
        }
        if (s == null) {
            shown = iconRes
            phase.snapTo(0f)
            return@LaunchedEffect
        }
        phase.animateTo(-1f, tween(half, easing = EaseInOut))
        shown = iconRes
        phase.snapTo(1f)
        phase.animateTo(0f, tween(half, easing = EaseInOut))
    }
    Icon(
        painter = painterResource(shown),
        contentDescription = null,
        tint = Color(tint),
        modifier =
            Modifier.size(iconSize).graphicsLayer {
                val s = swapNow
                val p = phase.value
                val amount = abs(p)
                val slides = s != null && s.style != AnimFade && s.style != AnimPop
                translationX = if (slides) travel.toPx() * 0.45f * s!!.direction * p else 0f
                val pop = s?.style == AnimPop
                val scale = if (pop) 1f + (0.4f - 1f) * amount else 1f
                scaleX = scale
                scaleY = scale
                alpha = 1f - amount
                val blur = if (pop) 10.dp.toPx() * amount else 0f
                renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
            },
    )
}
