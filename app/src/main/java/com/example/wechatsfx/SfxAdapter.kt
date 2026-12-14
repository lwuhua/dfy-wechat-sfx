package com.example.wechatsfx

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.TextView

/**
 * 记录行：第一行编号 No.xxx + 计数（等宽），第二行名称。
 * 当前行编号黄底；多选选中红底。
 * 长按 0.5s 落黑条，再 0.75s 回调 onLongPress；弹窗关闭前不回弹。
 */
class SfxAdapter(private val context: Context) : BaseAdapter() {

    var items: List<String> = emptyList()
    var metas: List<String> = emptyList()
    var currentIndex: Int = -1
    var selectionMode: Boolean = false
    var checked: Set<Int> = emptySet()

    /** 长按弹窗回调（position） */
    var onLongPress: ((Int) -> Unit)? = null
    /** 弹窗是否打开（打开期间松手不回弹） */
    var dialogOpen: Boolean = false

    private val signal = Color.parseColor("#FFF900")
    private val onSignal = Color.parseColor("#161616")
    private val ink2 = Color.parseColor("#5C5C5C")
    private val danger = Color.parseColor("#B3261E")
    private val snap = PathInterpolator(0.16f, 1f, 0.3f, 1f)

    // 共享的 Handler：避免 getView 每次新建导致旧计时残留
    private val handler = Handler(Looper.getMainLooper())

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): Any = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_sfx, parent, false)

        val no = view.findViewById<TextView>(R.id.tvSfxNo)
        val cb = view.findViewById<CheckBox>(R.id.cbSfx)
        val meta = view.findViewById<TextView>(R.id.tvSfxMeta)
        val name = view.findViewById<TextView>(R.id.tvSfxName)
        val trace = view.findViewById<View>(R.id.traceBar)
        val content = view.findViewById<View>(R.id.rowContent)

        no.text = String.format("No.%03d", position + 1)
        val isChecked = checked.contains(position)
        val dark = Color.parseColor("#161616")
        val tagBg = when {
            selectionMode && isChecked -> danger
            position == currentIndex -> signal
            else -> dark
        }
        no.background = context.getDrawable(R.drawable.bg_tag_cut)
        no.backgroundTintList = android.content.res.ColorStateList.valueOf(tagBg)
        no.setTextColor(if (tagBg == dark || tagBg == danger) Color.WHITE else onSignal)

        meta.text = metas.getOrNull(position) ?: ""
        if (name.text.toString() != items[position]) {
            name.text = cjkSmaller(items[position])
        }
        if (!name.isSelected) name.isSelected = true
        cb.visibility = View.GONE

        // 绑定前清空旧计时，避免复用时误触发
        handler.removeCallbacksAndMessages(null)
        trace.scaleY = 0f
        content.translationX = 0f
        trace.animate().cancel()
        content.animate().cancel()

        val shift = 6 * context.resources.displayMetrics.density
        var longPressed = false
        var pressed = false
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    longPressed = false
                    pressed = true
                    handler.removeCallbacksAndMessages(null)
                    val press = Runnable {
                        longPressed = true
                        trace.animate().scaleY(1f).setDuration(200).setInterpolator(snap).start()
                        content.animate().translationX(shift).setDuration(200).setInterpolator(snap).start()
                        val dialog = Runnable {
                            if (!pressed) return@Runnable
                            dialogOpen = true
                            onLongPress?.invoke(position)
                        }
                        handler.postDelayed(dialog, 750L)
                    }
                    handler.postDelayed(press, 350L)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacksAndMessages(null)
                    pressed = false
                    if (!dialogOpen) {
                        trace.animate().scaleY(0f).setDuration(200).setInterpolator(snap).start()
                        content.animate().translationX(0f).setDuration(200).setInterpolator(snap).start()
                    }
                    if (longPressed) {
                        longPressed = false
                        return@setOnTouchListener true
                    }
                }
            }
            false
        }
        return view
    }

    /** 汉字单独缩小到 0.9 倍，拉丁字母/数字保持原号。 */
    private fun cjkSmaller(text: String): CharSequence {
        val sp = android.text.SpannableString(text)
        for (i in text.indices) {
            if (text[i] in '\u4e00'..'\u9fff') {
                sp.setSpan(
                    android.text.style.RelativeSizeSpan(0.9f),
                    i,
                    i + 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        return sp
    }
}
