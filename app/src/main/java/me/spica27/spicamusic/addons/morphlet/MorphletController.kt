/*
 * Kotlin port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import android.animation.ArgbEvaluator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.morphlet.MorphletSpring.Companion.lerp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class MorphletPresentationState { DISMISSED, PRESENTING, PRESENTED, DISMISSING }

private const val OFFSCREEN_SENTINEL = 100000f
private const val DISMISS_THRESHOLD = 120f
private const val FADE_DISTANCE = DISMISS_THRESHOLD * 2.5f
private const val DISMISS_VELOCITY = 1000f
private const val RETURN_VELOCITY = 300f
private const val UPWARD_RESISTANCE = 60f
private const val DOWNWARD_RESISTANCE = 180f

/**
 * One tray in its own window, as in Morphlet: only that window is redrawn while it animates.
 * Stacking and full screen are not ported yet.
 */
internal class MorphletController(
    private val activity: Activity,
    private val createContent: () -> View,
) {
    var animation: MorphletAnimation = MorphletPreset.Default.animation()
    var origin: MorphletOrigin? = null
    var originSnapshot: Bitmap? = null
    var cardColor = Color.WHITE
    var title = ""
    var dismissible = true
    var draggable = true
    var fadesOnDrag = true

    /** Called when the user closes the tray (tap outside, Back or swipe). */
    var onDismissRequest: () -> Unit = {}

    private var state = MorphletPresentationState.DISMISSED
    private var wantsOpen = false
    private var dialog: Dialog? = null
    private var window: MorphletWindowView? = null
    private var content: View? = null
    private var cardSpring: MorphletSpring? = null
    private var frameSpring: MorphletSpring? = null
    private val effectSprings = mutableListOf<MorphletSpring>()

    private val frame = RectF()
    private var radius = 0f
    private var contentOffsetX = 0f
    private var contentOffsetY = 0f
    private var isMorphing = false
    private var dragOffset = 0f
    private var keyboardHeight = 0f
    private var morphedOrigin: MorphletOrigin? = null
    private var originColor = Color.TRANSPARENT
    private var originRadius = 0f

    private fun Float.dp() = this * activity.resources.displayMetrics.density

    fun open() {
        wantsOpen = true
        present()
    }

    fun close() {
        wantsOpen = false
        dismiss(velocity = 0f)
    }

    private fun present() {
        if (state != MorphletPresentationState.DISMISSED || activity.isFinishing) return
        state = MorphletPresentationState.PRESENTING
        val windowView = createWindow()
        dragOffset = 0f
        keyboardHeight = 0f
        windowView.backdrop.alpha = 0f
        windowView.card.alpha = 1f
        windowView.card.translationY = OFFSCREEN_SENTINEL
        windowView.doOnPreDraw { beginPresentation() }
    }

    private fun userDismiss(velocity: Float) {
        if (state == MorphletPresentationState.DISMISSED || state == MorphletPresentationState.DISMISSING) return
        wantsOpen = false
        dismiss(velocity)
        onDismissRequest()
    }

    private fun dismiss(velocity: Float) {
        if (state == MorphletPresentationState.DISMISSED || state == MorphletPresentationState.DISMISSING) return
        state = MorphletPresentationState.DISMISSING
        cancelAnimations()
        isMorphing = false
        contentOffsetX = 0f
        contentOffsetY = 0f
        hideKeyboard()
        dialog?.window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)

        val card = window?.card
        val into = morphedOrigin
        val bounds = into?.let { boundsOf(it) }
        when {
            card == null -> finishDismissing()
            into != null && bounds != null && originSnapshot != null &&
                abs(card.translationY) < 1f -> morphOut(bounds)
            else -> slideOut(velocity)
        }
    }

    /** The screen that owns the tray went away: close at once. */
    fun drop() {
        wantsOpen = false
        if (state != MorphletPresentationState.DISMISSED) {
            state = MorphletPresentationState.DISMISSING
            finishDismissing()
        }
    }

    fun canDrag(): Boolean =
        draggable && !isMorphing &&
            (state == MorphletPresentationState.PRESENTED || state == MorphletPresentationState.PRESENTING)

    fun beginDrag() {
        cardSpring?.cancel()
        cardSpring = null
        finishPresentingIfNeeded()
        dragOffset = window?.card?.translationY ?: 0f
    }

    fun dragBy(delta: Float) {
        if (state != MorphletPresentationState.PRESENTED) return
        dragOffset += delta
        applyDragOffset()
    }

    fun endDrag(
        velocity: Float,
        completed: Boolean,
    ) {
        if (dragOffset == 0f || state != MorphletPresentationState.PRESENTED) return
        val offset = displayOffset()
        val shouldDismiss =
            dismissible && completed && offset > 0f &&
                (
                    (offset > DISMISS_THRESHOLD.dp() && velocity > -RETURN_VELOCITY.dp()) ||
                        velocity > DISMISS_VELOCITY.dp()
                )
        if (shouldDismiss) userDismiss(max(0f, velocity)) else snapBack(velocity)
    }

    @Suppress("DEPRECATION")
    private fun createWindow(): MorphletWindowView {
        val view = createContent()
        content = view
        val windowView = MorphletWindowView(activity, view)
        window = windowView
        windowView.card.cardColor = cardColor
        windowView.card.gestureHandler = MorphletDragHandler(this, windowView.card)
        windowView.onLayoutCard = { layoutCard() }
        windowView.backdrop.setOnClickListener { if (dismissible) userDismiss(0f) }
        ViewCompat.setOnApplyWindowInsetsListener(windowView) { _, insets ->
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom.toFloat()
            if (abs(keyboard - keyboardHeight) >= 0.5f) {
                keyboardHeight = keyboard
                applyCardGeometry(animation.present)
            }
            insets
        }

        val newDialog = Dialog(activity, R.style.Theme_Morphlet_Dialog)
        dialog = newDialog
        newDialog.setTitle(title)
        shareViewTreeOwners(newDialog)
        newDialog.setContentView(windowView)
        newDialog.setOnKeyListener { _, keyCode, event ->
            val isBack = keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE
            if (isBack && event.action == KeyEvent.ACTION_UP && dismissible) userDismiss(0f)
            isBack
        }
        configureWindow(newDialog)
        newDialog.show()
        return windowView
    }

    private fun shareViewTreeOwners(target: Dialog) {
        val decorView = target.window?.decorView ?: return
        val activityView = activity.window.decorView
        (activityView.findViewTreeLifecycleOwner() ?: activity as? LifecycleOwner)
            ?.let { decorView.setViewTreeLifecycleOwner(it) }
        (activityView.findViewTreeSavedStateRegistryOwner() ?: activity as? SavedStateRegistryOwner)
            ?.let { decorView.setViewTreeSavedStateRegistryOwner(it) }
        (activityView.findViewTreeViewModelStoreOwner() ?: activity as? ViewModelStoreOwner)
            ?.let { decorView.setViewTreeViewModelStoreOwner(it) }
    }

    @Suppress("DEPRECATION")
    private fun configureWindow(target: Dialog) {
        val dialogWindow = target.window ?: return
        dialogWindow.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialogWindow.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialogWindow.setWindowAnimations(0)
        dialogWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
        dialogWindow.statusBarColor = Color.TRANSPARENT
        dialogWindow.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dialogWindow.isNavigationBarContrastEnforced = false
            dialogWindow.isStatusBarContrastEnforced = false
        }
        dialogWindow.attributes.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES

        val activityBars = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        val dialogBars = WindowInsetsControllerCompat(dialogWindow, dialogWindow.decorView)
        dialogBars.isAppearanceLightStatusBars = activityBars.isAppearanceLightStatusBars
        dialogBars.isAppearanceLightNavigationBars = activityBars.isAppearanceLightNavigationBars
    }

    private fun beginPresentation() {
        if (state != MorphletPresentationState.PRESENTING) return
        val from = origin
        val bitmap = originSnapshot
        val bounds = from?.let { boundsOf(it) }
        if (from != null && bitmap != null && bounds != null) {
            prepareMorph(from, bitmap, bounds)
            morphIn()
        } else {
            slideIn()
        }
    }

    private fun slideIn() {
        val card = window?.card ?: return
        val backdrop = window?.backdrop ?: return
        val from = offscreenOffset()
        card.translationY = from
        cardSpring =
            MorphletSpring.start(
                animation.present,
                onUpdate = { progress ->
                    card.translationY = lerp(from, 0f, progress)
                    backdrop.alpha = lerp(0f, MorphletDefaults.BACKDROP_OPACITY, progress).coerceIn(0f, 1f)
                },
                onEnd = { finished -> if (finished) finishPresentingIfNeeded() },
            )
    }

    private fun prepareMorph(
        from: MorphletOrigin,
        bitmap: Bitmap,
        bounds: RectF,
    ) {
        val card = window?.card ?: return
        isMorphing = true
        morphedOrigin = from
        originColor = opaque(from.argb, cardColor)
        originRadius = min(from.cornerRadius.value.dp(), min(bounds.width(), bounds.height()) / 2)
        card.translationY = 0f
        card.snapshot = bitmap
        card.snapshotAlpha = 1f
        card.coverColor = originColor
        card.coverAlpha = 1f
        setGeometry(bounds, originRadius)
        from.alpha = 1f
        from.hidden = true
    }

    private fun morphIn() {
        val card = window?.card ?: return
        val backdrop = window?.backdrop ?: return
        val surface = cardColor
        val start = originColor
        val colors = ArgbEvaluator()

        animateGeometry(targetFrame(), targetRadius(), animation.morph) { finished ->
            if (finished) endMorphIn()
        }
        trackEffect(
            MorphletSpring.start(
                animation.morph,
                onUpdate = { progress ->
                    backdrop.alpha = lerp(0f, MorphletDefaults.BACKDROP_OPACITY, progress).coerceIn(0f, 1f)
                },
            ),
        )
        trackEffect(
            MorphletSpring.start(response(0.18f), onUpdate = { progress -> card.snapshotAlpha = 1f - progress }),
        )
        trackEffect(
            MorphletSpring.start(
                response(0.32f),
                delayMillis = 40,
                onUpdate = { progress ->
                    card.coverColor = colors.evaluate(progress.coerceIn(0f, 1f), start, surface) as Int
                    card.coverAlpha = 1f - progress
                },
            ),
        )
    }

    private fun endMorphIn() {
        if (!isMorphing || state != MorphletPresentationState.PRESENTING) return
        isMorphing = false
        window?.card?.snapshot = null
        settleAfterMorphIn()
        finishPresentingIfNeeded()
    }

    private fun settleAfterMorphIn() {
        val target = targetFrame()
        val isSettled =
            abs(frame.left - target.left) < 0.5f && abs(frame.top - target.top) < 0.5f &&
                abs(frame.right - target.right) < 0.5f && abs(frame.bottom - target.bottom) < 0.5f
        if (isSettled) {
            applyFrame()
            return
        }
        contentOffsetX = (frame.width() - (content?.width ?: 0)) / 2f
        contentOffsetY = frame.height() - (content?.height ?: 0)
        animateGeometry(target, targetRadius(), animation.morph.withoutBounce(), null)
    }

    private fun morphOut(bounds: RectF) {
        val card = window?.card ?: return
        val backdrop = window?.backdrop ?: return
        val surface = cardColor
        val into = morphedOrigin ?: return
        val end = opaque(into.argb, surface)
        val colors = ArgbEvaluator()
        val fromBackdrop = backdrop.alpha
        val morph = animation.morph.withoutBounce()

        isMorphing = true
        card.translationY = 0f
        card.alpha = 1f
        card.snapshot = originSnapshot
        card.snapshotAlpha = 0f
        card.coverColor = surface
        card.coverAlpha = 0f

        animateGeometry(bounds, originRadius, morph) { finished -> if (finished) handOffToOrigin() }
        trackEffect(
            MorphletSpring.start(
                morph,
                onUpdate = { progress -> backdrop.alpha = lerp(fromBackdrop, 0f, progress).coerceIn(0f, 1f) },
            ),
        )
        trackEffect(
            MorphletSpring.start(
                response(0.22f),
                onUpdate = { progress ->
                    card.coverColor = colors.evaluate(progress.coerceIn(0f, 1f), surface, end) as Int
                    card.coverAlpha = progress
                },
            ),
        )
        trackEffect(
            MorphletSpring.start(
                response(0.25f),
                delayMillis = 100,
                onUpdate = { progress -> card.snapshotAlpha = progress },
            ),
        )
    }

    private fun handOffToOrigin() {
        if (state != MorphletPresentationState.DISMISSING) return
        morphedOrigin?.show()
        val card = window?.card ?: return finishDismissing()
        cardSpring =
            MorphletSpring.start(
                response(0.2f),
                onUpdate = { progress -> card.alpha = 1f - progress.coerceIn(0f, 1f) },
                onEnd = { finished -> if (finished) finishDismissing() },
            )
    }

    private fun slideOut(velocity: Float) {
        val card = window?.card ?: return finishDismissing()
        val backdrop = window?.backdrop ?: return finishDismissing()
        val from = card.translationY
        if (from >= OFFSCREEN_SENTINEL) return finishDismissing()
        val to = offscreenOffset()
        val fromBackdrop = backdrop.alpha
        val hidden = morphedOrigin?.takeIf { it.hidden }
        hidden?.alpha = 0f
        hidden?.hidden = false

        cardSpring =
            MorphletSpring.start(
                animation.dismiss,
                velocity = velocity / max(1f, to - from),
                onUpdate = { progress ->
                    card.translationY = lerp(from, to, progress)
                    backdrop.alpha = lerp(fromBackdrop, 0f, progress).coerceIn(0f, 1f)
                    hidden?.alpha = progress.coerceIn(0f, 1f)
                },
                onEnd = { finished -> if (finished) finishDismissing() },
            )
    }

    private fun snapBack(velocity: Float) {
        val card = window?.card ?: return
        val backdrop = window?.backdrop ?: return
        val from = displayOffset()
        val fromAlpha = card.alpha
        val fromBackdrop = backdrop.alpha
        dragOffset = 0f
        val relativeVelocity = if (abs(from) > 1f) -velocity / from else 0f

        cardSpring?.cancel()
        cardSpring =
            MorphletSpring.start(
                animation.drag,
                velocity = relativeVelocity,
                onUpdate = { progress ->
                    card.translationY = lerp(from, 0f, progress)
                    card.alpha = lerp(fromAlpha, 1f, progress)
                    backdrop.alpha =
                        lerp(fromBackdrop, MorphletDefaults.BACKDROP_OPACITY, progress).coerceIn(0f, 1f)
                },
            )
    }

    private fun finishPresentingIfNeeded() {
        if (state == MorphletPresentationState.PRESENTING) state = MorphletPresentationState.PRESENTED
    }

    private fun finishDismissing() {
        if (state != MorphletPresentationState.DISMISSING) return
        cancelAnimations()
        val oldDialog = dialog
        dialog = null
        window = null
        content = null
        morphedOrigin?.show()
        morphedOrigin = null
        isMorphing = false
        dragOffset = 0f
        keyboardHeight = 0f
        contentOffsetX = 0f
        contentOffsetY = 0f
        state = MorphletPresentationState.DISMISSED
        if (oldDialog?.isShowing == true && !activity.isDestroyed) oldDialog.dismiss()
        if (wantsOpen) present()
    }

    private fun cancelAnimations() {
        frameSpring?.cancel()
        frameSpring = null
        cardSpring?.cancel()
        cardSpring = null
        effectSprings.forEach { it.cancel() }
        effectSprings.clear()
    }

    private fun trackEffect(spring: MorphletSpring) {
        effectSprings.removeAll { !it.isRunning }
        effectSprings.add(spring)
    }

    private fun layoutCard() {
        val card = window?.card ?: return
        updateContentLimits()
        card.measureContent()
        if (frameSpring?.isRunning == true || isMorphing || state == MorphletPresentationState.DISMISSING) {
            applyFrame()
        } else {
            setGeometry(targetFrame(), targetRadius())
        }
    }

    private fun applyCardGeometry(spring: MorphletSpringConfig) {
        if (window == null || state == MorphletPresentationState.DISMISSING) return
        if (isMorphing) {
            endMorphIn()
            return
        }
        updateContentLimits()
        window?.card?.measureContent()
        animateGeometry(targetFrame(), targetRadius(), spring, null)
    }

    private fun setGeometry(
        target: RectF,
        targetRadius: Float,
    ) {
        frameSpring?.cancel()
        frameSpring = null
        frame.set(target)
        radius = targetRadius
        contentOffsetX = 0f
        contentOffsetY = 0f
        applyFrame()
    }

    private fun animateGeometry(
        target: RectF,
        targetRadius: Float,
        spring: MorphletSpringConfig,
        onEnd: ((Boolean) -> Unit)?,
    ) {
        frameSpring?.cancel()
        val from = RectF(frame)
        val fromRadius = radius
        val fromOffsetX = contentOffsetX
        val fromOffsetY = contentOffsetY
        frameSpring =
            MorphletSpring.start(
                spring,
                onUpdate = { progress ->
                    frame.set(
                        lerp(from.left, target.left, progress),
                        lerp(from.top, target.top, progress),
                        lerp(from.right, target.right, progress),
                        lerp(from.bottom, target.bottom, progress),
                    )
                    radius = max(0f, lerp(fromRadius, targetRadius, progress))
                    contentOffsetX = lerp(fromOffsetX, 0f, progress)
                    contentOffsetY = lerp(fromOffsetY, 0f, progress)
                    applyFrame()
                },
                onEnd = onEnd,
            )
    }

    private fun applyFrame() {
        val card = window?.card ?: return
        val view = content ?: return
        card.cornerRadius = radius
        card.layout(
            frame.left.roundToInt(),
            frame.top.roundToInt(),
            frame.right.roundToInt(),
            frame.bottom.roundToInt(),
        )
        // While morphing the content keeps its size, anchored to the bottom centre of the frame.
        if (isMorphing) {
            view.translationX = (frame.width() - view.width) / 2f
            view.translationY = frame.height() - view.height
        } else {
            view.translationX = contentOffsetX
            view.translationY = contentOffsetY
        }
    }

    private fun applyDragOffset() {
        val card = window?.card ?: return
        val offset = displayOffset()
        val down = max(0f, offset)
        card.translationY = offset
        card.alpha = if (dismissible && fadesOnDrag) max(0f, 1f - down / FADE_DISTANCE.dp()) else 1f
        val progress = min(1f, down / max(1f, offscreenOffset()))
        window?.backdrop?.alpha = MorphletDefaults.BACKDROP_OPACITY * (1f - progress)
    }

    private fun displayOffset(): Float =
        when {
            dragOffset < 0f -> -rubberBand(-dragOffset, UPWARD_RESISTANCE.dp())
            !dismissible -> rubberBand(dragOffset, DOWNWARD_RESISTANCE.dp())
            else -> dragOffset
        }

    private fun rubberBand(
        offset: Float,
        dimension: Float,
    ): Float = (1f - (1f / ((offset * 0.55f / dimension) + 1f))) * dimension

    private fun bars(type: Int) =
        window?.let { ViewCompat.getRootWindowInsets(it)?.getInsets(type) }

    /** 16dp as in Morphlet, but never under the navigation bar. */
    private fun bottomGap(): Float {
        val offset = MorphletDefaults.BOTTOM_OFFSET.dp()
        if (keyboardHeight > 0f) return keyboardHeight + offset
        val navigation = bars(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        return max(offset, navigation.toFloat())
    }

    private fun updateContentLimits() {
        val windowView = window ?: return
        val width = windowView.width.toFloat()
        val statusTop = bars(WindowInsetsCompat.Type.statusBars())?.top ?: 0
        val maxWidth =
            min(width - MorphletDefaults.HORIZONTAL_INSET.dp() * 2, MorphletDefaults.MAX_WIDTH.dp())
        windowView.card.contentWidth = max(0f, maxWidth).roundToInt()
        windowView.card.maxContentHeight =
            max(0f, windowView.height - statusTop - MorphletDefaults.TOP_INSET.dp() - bottomGap()).roundToInt()
    }

    private fun targetFrame(): RectF {
        val windowView = window ?: return RectF()
        val contentWidth = content?.measuredWidth?.toFloat() ?: 0f
        val contentHeight = content?.measuredHeight?.toFloat() ?: 0f
        val bottom = windowView.height - bottomGap()
        val left = (windowView.width - contentWidth) / 2f
        return RectF(left, bottom - contentHeight, left + contentWidth, bottom)
    }

    private fun targetRadius(): Float = MorphletDefaults.CORNER_RADIUS.dp()

    private fun offscreenOffset(): Float {
        val height = window?.height?.toFloat() ?: return 0f
        return max(0f, height - frame.top) + 8f.dp()
    }

    /** The item's place inside this window, or null if it is gone. */
    private fun boundsOf(item: MorphletOrigin): RectF? {
        val windowView = window ?: return null
        val onScreen = item.boundsOnScreen() ?: return null
        val location = IntArray(2)
        windowView.getLocationOnScreen(location)
        onScreen.offset(-location[0].toFloat(), -location[1].toFloat())
        return onScreen
    }

    private fun opaque(
        color: Int,
        behind: Int,
    ): Int {
        val alpha = Color.alpha(color) / 255f

        fun mix(
            top: Int,
            bottom: Int,
        ) = (top * alpha + bottom * (1f - alpha)).roundToInt()

        return Color.rgb(
            mix(Color.red(color), Color.red(behind)),
            mix(Color.green(color), Color.green(behind)),
            mix(Color.blue(color), Color.blue(behind)),
        )
    }

    private fun response(seconds: Float) = MorphletSpringConfig.fromResponse(seconds, 1f)

    private fun hideKeyboard() {
        val windowView = window ?: return
        val focused = windowView.findFocus() ?: return
        val inputMethodManager =
            windowView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        inputMethodManager?.hideSoftInputFromWindow(focused.windowToken, 0)
        focused.clearFocus()
    }
}
