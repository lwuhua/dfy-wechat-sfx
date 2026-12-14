package com.example.wechatsfx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** 45° 细斜线纹理（skill 的 hatch），叠加在纯色背景上用。 */
class HatchDrawable(
    private val lineColor: Int = Color.argb(56, 22, 22, 22),
    private val step: Float = 9f,
    private val lineWidth: Float = 1.5f
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = lineColor
        strokeWidth = lineWidth
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val top = b.top.toFloat()
        var x = -h
        while (x < w) {
            canvas.drawLine(b.left + x, top, b.left + x + h, top + h, paint)
            x += step
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
