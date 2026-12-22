package com.example.impulse.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

class SwipeDismissFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var onDismiss: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downY = 0f
    private var downX = 0f
    private var downTime = 0L
    private var dragging = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.rawY
                downX = ev.rawX
                downTime = ev.eventTime
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) {
                    val dy = ev.rawY - downY
                    val dx = ev.rawX - downX
                    if (dy > touchSlop && dy > abs(dx)) {
                        dragging = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = event.rawY
                downX = event.rawX
                downTime = event.eventTime
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                translationY = (event.rawY - downY).coerceAtLeast(0f)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dy = translationY
                val elapsed = (event.eventTime - downTime).coerceAtLeast(1L)
                val velocity = dy / (elapsed / 1000f)
                val threshold = maxOf(height * 0.25f, touchSlop * 3f)
                val shouldDismiss = dy > threshold || (dy > touchSlop * 2f && velocity > 1200f)
                dragging = false
                animate().cancel()
                if (shouldDismiss) {
                    animate()
                        .translationY(height.toFloat().coerceAtLeast(1f))
                        .setDuration(200)
                        .withEndAction {
                            visibility = View.GONE
                            translationY = 0f
                            onDismiss?.invoke()
                        }
                        .start()
                } else {
                    animate().translationY(0f).setDuration(200).start()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                animate().cancel()
                animate().translationY(0f).setDuration(200).start()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
