/*
 * Kotlin port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import kotlin.math.abs

/** Swipe handling of the card. Screen coordinates are used because the card moves with the finger. */
internal class MorphletDragHandler(
    private val controller: MorphletController,
    private val card: View,
) {
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var isDragging = false
    private var scrollable: View? = null
    private var velocityTracker: VelocityTracker? = null

    fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastY = event.rawY
                isDragging = false
                scrollable = findVerticalScrollable(card, event.x, event.y)
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
            }

            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                if (!isDragging && shouldBeginDrag(event)) {
                    isDragging = true
                    lastY = event.rawY
                    controller.beginDrag()
                } else if (!isDragging) {
                    lastY = event.rawY
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> reset()
        }
        return isDragging
    }

    @SuppressLint("Recycle")
    fun onTouchEvent(event: MotionEvent) {
        velocityTracker?.addMovement(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                // A touch on an empty part of the card never passes through the intercept again.
                if (!isDragging) {
                    if (!shouldBeginDrag(event)) {
                        lastY = event.rawY
                        return
                    }
                    isDragging = true
                    lastY = event.rawY
                    controller.beginDrag()
                }
                controller.dragBy(event.rawY - lastY)
                lastY = event.rawY
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    val velocity =
                        velocityTracker?.run {
                            computeCurrentVelocity(1000)
                            yVelocity
                        } ?: 0f
                    controller.endDrag(velocity, completed = event.actionMasked == MotionEvent.ACTION_UP)
                }
                reset()
            }
        }
    }

    private fun shouldBeginDrag(event: MotionEvent): Boolean {
        if (!controller.canDrag()) return false
        val dx = event.x - downX
        val dy = event.y - downY
        val touchSlop = ViewConfiguration.get(card.context).scaledTouchSlop
        if (abs(dy) < touchSlop || abs(dy) <= abs(dx)) return false

        val view = scrollable ?: return true
        val movingDown = event.rawY - lastY > 0f || dy > 0f
        return movingDown && !view.canScrollVertically(-1)
    }

    private fun findVerticalScrollable(
        root: View,
        x: Float,
        y: Float,
    ): View? {
        var current: View? = deepestViewAt(root, x, y) ?: return null
        while (current != null && current !== root) {
            if (current.canScrollVertically(1) || current.canScrollVertically(-1)) return current
            current = current.parent as? View
        }
        return null
    }

    private fun deepestViewAt(
        view: View,
        x: Float,
        y: Float,
    ): View? {
        if (x < 0 || y < 0 || x > view.width || y > view.height || view.visibility != View.VISIBLE) return null
        if (view is ViewGroup) {
            for (index in view.childCount - 1 downTo 0) {
                val child = view.getChildAt(index)
                val localX = x - child.left - child.translationX + view.scrollX
                val localY = y - child.top - child.translationY + view.scrollY
                deepestViewAt(child, localX, localY)?.let { return it }
            }
        }
        return view
    }

    private fun reset() {
        isDragging = false
        scrollable = null
        velocityTracker?.recycle()
        velocityTracker = null
    }
}
