package com.example.wechatsfx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.animation.AccelerateInterpolator
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.view.animation.PathInterpolator
import androidx.appcompat.widget.AppCompatButton

/**
 * 悬浮窗开关按钮（三步状态机）：
 * 1. 按下「开启悬浮窗」：下沉 + 缩小，亮黄从左擦入（前沿纸白细边），底变黄、文字「关闭悬浮窗」。
 * 2. 按下「关闭悬浮窗」：白色从左擦入（前沿墨色细边），底变白、文字「开启悬浮窗」。
 * 3. 白底出现后，灰色从右侧挤入，把按钮拉回浅灰底「开启悬浮窗」。
 * 「我已启动」用 playInkFill：墨色从中间向两边铺满 + 文字乱码落定。
 */
class EfButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatButton(context, attrs, defStyleAttr) {

    var primary: Boolean = false
        set(value) {
            field = value
            bgColor = if (value) signal else chip
            invalidate()
        }

    private val chip = Color.parseColor("#E4E4E0")
    private val signal = Color.parseColor("#FFF900")
    private val paper = Color.parseColor("#F4F4F2")
    private val ink = Color.parseColor("#161616")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val cut = 8f * resources.displayMetrics.density

    private var bgColor = chip
    private var wipe = 0f
    private var wipeColor = signal
    private var greyWipe = 0f
    private var inkWipe = 0f
    private var opened = false
    var wipeOnPress: Boolean = true

    init {
        isAllCaps = false
        setTextColor(ink)
        textSize = 17f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = android.view.Gravity.CENTER
        setBackgroundColor(Color.TRANSPARENT)
        stateListAnimator = null
        setOnTouchListener { _, event ->
            if (inkWipe <= 0f) {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        animate().translationY(1f).scaleX(0.985f).scaleY(0.985f)
                            .setDuration(60L).start()
                        if (wipeOnPress) {
                            wipeColor = signal
                            wipe = 0f
                            animateWipe(1f, 120L, PathInterpolator(0.16f, 1f, 0.3f, 1f)) {}
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        animate().translationY(0f).scaleX(1f).scaleY(1f)
                            .setDuration(120L).start()
                        if (wipeOnPress) {
                            // 保持 1 秒后再收回
                            postDelayed({
                                if (wipe > 0f) {
                                    animateWipe(0f, 80L, PathInterpolator(0.16f, 1f, 0.3f, 1f)) {}
                                }
                            }, 1000L)
                        }
                    }
                }
            }
            false
        }
    }

    /** 开启：亮黄从左擦入，底变黄，文字变「关闭悬浮窗」 */
    fun playOpen() {
        opened = true
        greyWipe = 0f
        text = "关闭悬浮窗"
        wipeColor = signal
        wipe = 0f
        animateWipe(1f, 160L, PathInterpolator(0.16f, 1f, 0.3f, 1f)) {
            bgColor = signal
            primary = true
            wipe = 0f
            invalidate()
        }
    }

    /** 关闭：白色像一只手猛地从左抓住黄色窗帘，然后退回去，黄色被拉走露出灰底 */
    fun playClose() {
        opened = false
        greyWipe = 0f
        wipeColor = Color.WHITE
        wipe = 0f
        // 猛地抓住（白色冲进来盖住黄色）
        animateWipe(1f, 180L, PathInterpolator(0.6f, 0f, 1f, 1f)) {
            // 黄色被拉走：底色直接换成灰
            bgColor = chip
            invalidate()
            // 白色退回，露出灰色
            animateWipe(0f, 280L, PathInterpolator(0.6f, 0f, 1f, 1f)) {
                text = "开启悬浮窗"
                primary = false
                invalidate()
            }
        }
    }

    private fun animateGrey(duration: Long) {
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            interpolator = PathInterpolator(0.6f, 0f, 1f, 1f)
            addUpdateListener {
                greyWipe = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    bgColor = chip
                    greyWipe = 0f
                    primary = false
                    text = "开启悬浮窗"
                    invalidate()
                }
            })
            start()
        }
    }

    private fun animateWipe(
        target: Float,
        duration: Long,
        interpolator: android.view.animation.Interpolator,
        onEnd: () -> Unit
    ) {
        android.animation.ValueAnimator.ofFloat(wipe, target).apply {
            this.duration = duration
            this.interpolator = interpolator
            addUpdateListener {
                wipe = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    fun playInkFill(onDone: () -> Unit) {
        if (inkWipe > 0f) return
        wipe = 0f
        invalidate()
        val finalText = text.toString()
        val glyphs = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ#%&"
        val duration = 340L
        val startAt = System.currentTimeMillis()
        val handler = Handler(Looper.getMainLooper())
        setTextColor(Color.WHITE)
        val task = object : Runnable {
            override fun run() {
                val t = ((System.currentTimeMillis() - startAt).toFloat() / duration).coerceAtMost(1f)
                inkWipe = t
                val revealed = (finalText.length * t).toInt()
                val extra = ((1f - t) * 4f).toInt()
                val sb = StringBuilder()
                finalText.forEachIndexed { index, ch ->
                    sb.append(
                        when {
                            index < revealed -> ch
                            ch == ' ' -> ' '
                            else -> glyphs[(Math.random() * glyphs.length).toInt()]
                        }
                    )
                }
                repeat(extra) {
                    sb.append(glyphs[(Math.random() * glyphs.length).toInt()])
                }
                text = sb
                invalidate()
                if (t < 1f) {
                    handler.postDelayed(this, 24L)
                } else {
                    text = finalText
                    setTextColor(ink)
                    onDone()
                }
            }
        }
        handler.post(task)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        path.reset()
        path.moveTo(0f, 0f)
        path.lineTo(w, 0f)
        path.lineTo(w, h - cut)
        path.lineTo(w - cut, h)
        path.lineTo(0f, h)
        path.close()

        paint.color = bgColor
        canvas.drawPath(path, paint)

        canvas.save()
        canvas.clipPath(path)

        if (wipe > 0f) {
            paint.color = wipeColor
            canvas.drawRect(0f, 0f, w * wipe, h, paint)
            // 只有黄块前沿带纸白亮边
            if (wipeColor != Color.WHITE) {
                paint.color = paper
                val edge = w * wipe
                canvas.drawRect(edge - 2.5f, 0f, edge, h, paint)
            }
        }

        if (greyWipe > 0f) {
            paint.color = chip
            canvas.drawRect(w * (1f - greyWipe), 0f, w, h, paint)
        }

        paint.color = ink
        val half = w * inkWipe / 2f
        if (inkWipe > 0f) {
            canvas.drawRect(w / 2f - half, 0f, w / 2f + half, h, paint)
        }

        canvas.restore()

        super.onDraw(canvas)
    }
}
