package com.example.wechatsfx

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

/** 悬浮窗弹出列表用：纸白底、黑字、当前项左侧黄条。 */
class QuickAdapter(
    private val context: Context,
    var items: List<String> = emptyList(),
    var selectedIndex: Int = -1
) : BaseAdapter() {

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): Any = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_quick, parent, false)

        view.findViewById<TextView>(R.id.quickName).text = items[position]
        view.findViewById<View>(R.id.quickDot).visibility =
            if (position == selectedIndex) View.VISIBLE else View.INVISIBLE
        return view
    }
}
