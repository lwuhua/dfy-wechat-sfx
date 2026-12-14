package com.example.wechatsfx

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView

/**
 * 设置页快捷列表：
 * - animateIndex：只对单行（新添加的）播放亮起动画；
 * - animateAll：整表逐行亮起（开关打开 / 进入设置页时）。
 */
class QuickListAdapter(context: Context, data: MutableList<String>) :
    ArrayAdapter<String>(context, R.layout.item_quick_list, data) {

    var animateIndex: Int = -1
    var animateAll: Boolean = false

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_quick_list, parent, false)
        view.findViewById<TextView>(R.id.quickItemName).text = getItem(position)

        if (animateAll) {
            view.alpha = 0f
            view.translationY = 12 * context.resources.displayMetrics.density
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(position * 90L)
                .setDuration(360L)
                .start()
        } else if (position == animateIndex) {
            animateIndex = -1
            view.alpha = 0f
            view.translationX = 16f
            view.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(320L)
                .start()
        }
        return view
    }
}
