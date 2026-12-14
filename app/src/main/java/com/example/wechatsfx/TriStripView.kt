package com.example.wechatsfx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator

/**
 * skill 三色条：从左侧扫入（clip 揭示），前沿带一条白色亮边。
 * 进入设置页时播放 600ms ease。
 */
class TriStripView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val colors = intArrayOf(
        Color.parseColor("#FF00F0"),
        Color.parseColor("#FFF900"),
        Color.parseColor("#00FFA2")
    )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sweep = 0f

    init {
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 600L
            interpolator = PathInterpolator(0.2f, 0.7f, 0.1f, 1f)
            addUpdateListener {
                sweep = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val segW = w / 3f

        canvas.save()
        canvas.clipRect(0f, 0f, w * sweep, h)
        for (i in 0..2) {
            paint.color = colors[i]
            canvas.drawRect(i * segW, 0f, (i + 1) * segW, h, paint)
        }
        canvas.restore()

        if (sweep > 0f && sweep < 1f) {
            paint.color = Color.WHITE
            val x = w * sweep
            canvas.drawRect(x - 4f, 0f, x, h, paint)
        }
    }
}
