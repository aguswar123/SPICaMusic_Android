/*
 * Kotlin port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/** The card: draws its smooth shape, the content, the colour cover and the copy of the item. */
@SuppressLint("ViewConstructor")
internal class MorphletCardView(
    context: Context,
    private val content: View,
) : ViewGroup(context) {
    var cornerRadius = 0f
        set(value) {
            field = value
            invalidatePath()
        }
    var cornerSmoothing = MorphletDefaults.CORNER_SMOOTHING
    var cardColor = Color.WHITE
        set(value) {
            field = value
            invalidate()
        }
    var coverColor = Color.TRANSPARENT
        set(value) {
            field = value
            invalidate()
        }
    var coverAlpha = 0f
        set(value) {
            field = value
            invalidate()
        }
    var snapshot: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }
    var snapshotAlpha = 0f
        set(value) {
            field = value
            invalidate()
        }

    var contentWidth = 0
    var maxContentHeight = 0
    var gestureHandler: MorphletDragHandler? = null

    private var path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val snapshotPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var pathWidth = -1
    private var pathHeight = -1

    init {
        isClickable = true
        clipChildren = false
        setWillNotDraw(false)
        addView(content)
    }

    /** The content keeps this size while the card's frame changes around it. */
    fun measureContent() {
        content.measure(
            View.MeasureSpec.makeMeasureSpec(contentWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(maxContentHeight, View.MeasureSpec.AT_MOST),
        )
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        measureContent()
        content.layout(0, 0, content.measuredWidth, content.measuredHeight)
    }

    override fun dispatchDraw(canvas: Canvas) {
        updatePath()

        paint.color = cardColor
        canvas.drawPath(path, paint)

        val saveCount = canvas.save()
        canvas.clipPath(path)
        super.dispatchDraw(canvas)

        if (coverAlpha > 0f) {
            paint.color = coverColor
            paint.alpha = (Color.alpha(coverColor) * coverAlpha.coerceIn(0f, 1f)).toInt()
            canvas.drawPath(path, paint)
        }

        val item = snapshot
        if (item != null && snapshotAlpha > 0f) {
            snapshotPaint.alpha = (snapshotAlpha.coerceIn(0f, 1f) * 255).toInt()
            canvas.drawBitmap(item, (width - item.width) / 2f, (height - item.height).toFloat(), snapshotPaint)
        }

        canvas.restoreToCount(saveCount)
    }

    // As in Morphlet: content cannot stop the card from taking over a swipe.
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = gestureHandler?.onInterceptTouchEvent(event) ?: false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureHandler?.onTouchEvent(event)
        return true
    }

    private fun invalidatePath() {
        pathWidth = -1
        invalidate()
    }

    private fun updatePath() {
        if (pathWidth == width && pathHeight == height) return
        pathWidth = width
        pathHeight = height
        path = morphletSquirclePath(width.toFloat(), height.toFloat(), cornerRadius, cornerSmoothing)
    }
}

/** Fills the dialog: the dimmed backdrop and the card above it. */
@SuppressLint("ViewConstructor")
internal class MorphletWindowView(
    context: Context,
    content: View,
) : FrameLayout(context) {
    val backdrop = View(context)
    val card = MorphletCardView(context, content)
    var onLayoutCard: (() -> Unit)? = null

    private val cardLayer =
        object : ViewGroup(context) {
            override fun onMeasure(
                widthMeasureSpec: Int,
                heightMeasureSpec: Int,
            ) {
                setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
            }

            override fun onLayout(
                changed: Boolean,
                left: Int,
                top: Int,
                right: Int,
                bottom: Int,
            ) {
                onLayoutCard?.invoke()
            }
        }

    init {
        clipChildren = false
        cardLayer.clipChildren = false
        backdrop.setBackgroundColor(Color.BLACK)
        addView(backdrop, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(cardLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        cardLayer.addView(card)
    }
}
