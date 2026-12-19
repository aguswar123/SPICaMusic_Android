package me.spica27.spicamusic.addons.morph.liquid

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import me.spica27.spicamusic.addons.morph.engine.content.GlassMenuContent
import me.spica27.spicamusic.addons.morph.engine.content.GlassRow
import me.spica27.spicamusic.addons.morph.engine.motion.GlassJelly
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMotion
import me.spica27.spicamusic.addons.morph.engine.motion.GlassSpring
import me.spica27.spicamusic.addons.morph.engine.motion.GlassSpringSpec
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One open Morph menu. This is the original GlassMenuSession without the window overlay and the
 * shader: the same layout, motion, scrolling, press plate and selection. The Compose layer reads
 * [shown], [lobe] and [frame] every frame and draws the glass with the Backdrop library.
 * All coordinates are pixels inside the host layer.
 */
internal class MorphSession(
    val request: MorphRequest,
    context: Context,
    private val density: Float,
    windowWidth: Float,
    windowHeight: Float,
    insetTop: Float,
    insetBottom: Float,
    anchor: RectF,
    through: RectF?,
    val dark: Boolean,
    private val anchorNow: () -> RectF?,
) {
    private val settings = request.settings
    private val motion = GlassMotion()
    private val content = GlassMenuContent(context, density)
    val target = RectF()
    private val source = RectF(anchor)
    private val throughRect = RectF()

    /** The menu shell, with the jelly stretch. */
    val shown = RectF()

    /** The part of the button that is still outside the menu. */
    val lobe = RectF()
    val anchorWidth = max(anchor.width(), 1f)
    val anchorHeight = max(anchor.height(), 1f)

    private val plateTop = GlassSpring(.25f, 8f)
    private val plateHeight = GlassSpring(.25f, 8f)
    private val plateAlpha = GlassSpring(.004f, .05f)
    private val jelly = GlassJelly()
    private val plateRect = RectF()
    private var plateVisible = false
    private var activeRow: GlassRow? = null

    private var scroll = 0f
    private var maximumScroll = 0f
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartScroll = 0f
    private var scrolling = false
    private var touchInside = false
    private var animating = true
    private var dismissOnUp = false
    private val availableWidth: Float
    private val maximumHeight: Float
    private val opensAbove: Boolean
    private val opensFromRight: Boolean

    /** Changes every frame. Read it in a layout, graphicsLayer or draw block to follow the motion. */
    var frameTick by mutableLongStateOf(0L)
        private set
    var expanded by mutableStateOf(true)
        private set

    /** Called when the highlighted row changes. */
    var haptic: (() -> Unit)? = null

    val frame get() = motion.frame
    val speed: Float get() = settings.speed

    init {
        val margin = 16f * density
        availableWidth = windowWidth - margin * 2f
        content.dark = dark
        content.setItems(request.items, request.menuWidth, availableWidth)
        throughRect.set(through ?: source)

        val top = insetTop
        val bottom = windowHeight - insetBottom
        maximumHeight = bottom - top - margin
        val height = min(content.height, maximumHeight)
        maximumScroll = max(content.height - height, 0f)
        val width = content.width
        val alignment = request.alignment
        opensFromRight = alignment == "end" || alignment == "auto" && throughRect.centerX() > windowWidth / 2f
        val left = when {
            alignment == "center" -> throughRect.centerX() - width / 2f
            opensFromRight -> source.right - width
            else -> source.left
        }.coerceIn(margin, max(windowWidth - width - margin, margin))
        val roomBelow = bottom - source.top
        val roomAbove = source.bottom - top
        opensAbove = roomBelow < height && roomAbove > roomBelow
        val menuTop = (if (opensAbove) source.bottom - height else source.top)
            .coerceIn(top, max(bottom - height, top))
        target.set(left, menuTop, left + width, menuTop + height)

        motion.initialize(
            source, target, CornerRadius * density, density, throughRect, settings.followsPress, settings.tuning,
        )
        motion.retarget(true)
        plateAlpha.reset(0f)
        plateTop.reset(0f)
        plateHeight.reset(0f)
        refresh()
    }

    /** Corner radius of the menu shell in pixels. */
    fun shellRadius(): Float = min(frame.radiusX, frame.radiusY)

    fun requestClose() {
        if (expanded) close()
    }

    private fun close() {
        expanded = false
        animating = true
        plateVisible = false
        plateAlpha.target(0f, PlateFade)
        jelly.release()
        anchorNow()?.let { source.set(it) }
        motion.updateSource(source, if (throughRect.isEmpty) source else throughRect)
        motion.retarget(false)
    }

    /** Advances everything. Returns true when the menu is closed and the animation is finished. */
    fun tick(seconds: Float): Boolean {
        val settled = if (animating) motion.advanceBy(seconds) else true
        if (settled) animating = false
        plateTop.advance(seconds)
        plateHeight.advance(seconds)
        plateAlpha.advance(seconds)
        jelly.advance(seconds)
        refresh()
        frameTick++
        return settled && !expanded
    }

    private fun refresh() {
        shown.set(motion.frame.bounds)
        jelly.deformMenu(
            shown, if (opensFromRight) -1f else 1f, if (opensAbove) -1f else 1f, density, settings.jelly,
        )
        lobe.set(motion.frame.sourceLobe)
    }

    /**
     * Draws the plate and the rows into [canvas], sized like [shown]. The content is laid out in
     * the size of the final menu and scaled to the shell, like the original.
     */
    fun drawMenu(canvas: Canvas) {
        val frame = motion.frame
        val width = shown.width()
        val height = shown.height()
        val scaleX = width / max(target.width(), 1f)
        val scaleY = height / max(target.height(), 1f)
        val zoom = frame.contentZoom
        canvas.save()
        canvas.translate(width * .5f * (1f - zoom), height * .5f * (1f - zoom))
        canvas.scale(scaleX * zoom, scaleY * zoom)
        if (plateAlpha.value > .001f) {
            updatePlateRect()
            content.drawPlate(
                canvas, plateRect, plateAlpha.value, jelly.lightPositionX - target.left, settings.plate, 1f,
            )
        }
        content.draw(canvas, scroll)
        canvas.restore()
    }

    private fun updatePlateRect() {
        val top = plateTop.value - scroll
        plateRect.set(PlateInset * density, top, target.width() - PlateInset * density, top + plateHeight.value)
    }

    fun onDown(x: Float, y: Float) {
        if (!expanded) return
        touchInside = target.contains(x, y)
        dismissOnUp = !touchInside
        touchStartX = x
        touchStartY = y
        touchStartScroll = scroll
        scrolling = false
        if (touchInside) {
            jelly.down(x, y)
            highlight(rowFor(x, y), immediate = true)
        }
    }

    fun onMove(x: Float, y: Float) {
        if (!expanded || !touchInside) return
        val dy = y - touchStartY
        if (maximumScroll > 0f && (scrolling || abs(dy) > 10f * density)) {
            if (!scrolling) {
                highlight(null, immediate = false)
                jelly.releaseDrag()
            }
            scrolling = true
            scroll = (touchStartScroll - dy).coerceIn(0f, maximumScroll)
            return
        }
        jelly.move(x, y)
        highlight(rowFor(x, y), immediate = false)
    }

    fun onUp(x: Float, y: Float) {
        if (!expanded) return
        jelly.release()
        val localX = x - target.left
        val localY = y - target.top + scroll
        val action = content.actionAt(localX, localY)
        val row = content.rowAt(localX, localY)
        when {
            dismissOnUp -> requestClose()
            action != null && !scrolling -> selectItem(action)
            row != null && !scrolling -> selectItem(row.item)
            else -> highlight(null, immediate = false)
        }
    }

    fun onCancel() {
        jelly.release()
        highlight(null, immediate = false)
    }

    private fun rowFor(x: Float, y: Float): GlassRow? =
        content.nearestRow(x - target.left, y - target.top + scroll, ScrubSlack * density)

    private fun highlight(row: GlassRow?, immediate: Boolean) {
        if (row === activeRow) return
        val hadRow = activeRow != null
        activeRow = row
        if (row == null) {
            plateVisible = false
            plateAlpha.target(0f, PlateFade)
        } else {
            if (!plateVisible && !hadRow) {
                plateTop.reset(row.rect.top)
                plateHeight.reset(row.rect.height())
            } else {
                plateTop.target(row.rect.top, PlateSlide)
                plateHeight.target(row.rect.height(), PlateSlide)
                haptic?.invoke()
            }
            plateVisible = true
            if (immediate) plateAlpha.reset(1f) else plateAlpha.target(1f, PlateFade)
        }
    }

    private fun selectItem(item: GlassMenuItemRecord) {
        request.onSelect(item)
        if (item.keepOpen) highlight(null, immediate = false) else requestClose()
    }

    private companion object {
        const val CornerRadius = 34f
        const val PlateInset = 8f
        const val ScrubSlack = 24f
        val PlateSlide = GlassSpringSpec(.85f, .13f)
        val PlateFade = GlassSpringSpec(1f, .14f)
    }
}
