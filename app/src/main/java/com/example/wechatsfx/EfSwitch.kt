package com.example.wechatsfx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.OvershootInterpolator

/**
 * skill 开关：方形轨道 + 银色方块。
 * 关 = 浅灰轨道 + 银方块（左）；开 = 黄轨道 + 银方块（右）。
 * 切换时方块带一点回弹（OvershootInterpolator）。
 */
class EfSwitch @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val chip = Color.parseColor("#E4E4E0")
    private val signal = Color.parseColor("#FFF900")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var thumbPos = 0f

    var isChecked: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            animateThumb(if (value) 1f else 0f)
        }

    var onCheckedChange: ((Boolean) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
    }

    private fun animateThumb(target: Float) {
        android.animation.ValueAnimator.ofFloat(thumbPos, target).apply {
            duration = 260L
            interpolator = OvershootInterpolator(1.8f)
            addUpdateListener {
                thumbPos = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun performClick(): Boolean {
        isChecked = !isChecked
        onCheckedChange?.invoke(isChecked)
        return super.performClick()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val trackTop = h * 0.28f
        val trackBottom = h * 0.72f

        paint.color = if (isChecked) signal else chip
        canvas.drawRect(0f, trackTop, w, trackBottom, paint)

        val size = h * 0.56f
        paint.color = Color.parseColor("#C0C0C0")
        val x = (w - size) * thumbPos
        canvas.drawRect(x, (h - size) / 2f, x + size, (h + size) / 2f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = Color.parseColor("#161616")
        canvas.drawRect(x, (h - size) / 2f, x + size, (h + size) / 2f, paint)
        canvas.drawRect(0.5f, trackTop, w - 0.5f, trackBottom, paint)
        paint.style = Paint.Style.FILL
    }
}
