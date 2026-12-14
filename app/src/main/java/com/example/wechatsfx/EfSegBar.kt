package com.example.wechatsfx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.roundToInt

/**
 * skill 的分段进度条：24 格，亮格是黄。
 * 点按 / 拖动都能改，回调 0–100。
 */
class EfSegBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var progress: Int = 100
        set(value) {
            field = value.coerceIn(0, 100)
            invalidate()
        }

    var onProgressChange: ((Int) -> Unit)? = null

    private val segments = 24
    private val gap = 2f * resources.displayMetrics.density
    private val signal = Color.parseColor("#FFF900")
    private val chip = Color.parseColor("#E4E4E0")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private var touchX = -1f

    init {
        isClickable = true
    }

    override fun onDraw(canvas: Canvas) {
        val totalGap = gap * (segments - 1)
        val segWidth = (width - totalGap) / segments
        val filled = (progress / 100f * segments).roundToInt()
        val h = height.toFloat()
        val cut = h * 0.5f
        for (i in 0 until segments) {
            val left = i * (segWidth + gap)
            val right = left + segWidth
            val centerX = left + segWidth / 2f
            paint.color = when {
                touchX >= 0f && kotlin.math.abs(centerX - touchX) <= segWidth * 1.2f -> Color.WHITE
                i < filled -> signal
                else -> chip
            }
            when (i) {
                0 -> {
                    path.reset()
                    path.moveTo(0f, cut)
                    path.lineTo(cut, 0f)
                    path.lineTo(right, 0f)
                    path.lineTo(right, h)
                    path.lineTo(0f, h)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                segments - 1 -> {
                    path.reset()
                    path.moveTo(left, 0f)
                    path.lineTo(right, 0f)
                    path.lineTo(right, h - cut)
                    path.lineTo(right - cut, h)
                    path.lineTo(left, h)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                else -> canvas.drawRect(left, 0f, right, h, paint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                touchX = event.x
                val value = (event.x / width * 100).roundToInt().coerceIn(0, 100)
                if (value != progress) {
                    progress = value
                    onProgressChange?.invoke(value)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchX = -1f
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
